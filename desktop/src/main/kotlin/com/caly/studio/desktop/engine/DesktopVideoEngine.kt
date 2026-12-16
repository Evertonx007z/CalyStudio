package com.caly.studio.desktop.engine

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayDeque
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class DesktopVideoEngine {
    private val scrubMaxEdge = 960
    private val streamMaxEdge = 720
    private val frameBucketMs = 33L

    private val frameCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(48, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
                size > 64
        }
    )

    private val skiaImageCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, SkiaImage>(48, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SkiaImage>?): Boolean =
                size > 72
        }
    )

    private val audioPcmCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ShortArray>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ShortArray>?): Boolean =
                size > 24
        }
    )

    private val activeStreams = ConcurrentHashMap<String, AsyncVideoStreamDecoder>()
    private val streamLock = Any()

    @Volatile
    private var audioPlaying = false
    @Volatile
    private var audioThread: Thread? = null

    fun resolveEffectiveImagePath(clip: Clip): String {
        val cfg = clip.imageConfig
        val useEnhanced = cfg.enhanceEnabled && !cfg.bypassCompare && !cfg.enhancedImagePath.isNullOrBlank()
        if (useEnhanced) {
            val f = File(cfg.enhancedImagePath!!)
            if (f.exists()) return f.absolutePath
        }
        return DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath
    }

    fun resolveEffectiveAudioPath(clip: Clip): String {
        val cfg = clip.audioConfig
        val useEnhanced = cfg.voiceEnhanceEnabled && !cfg.voiceEnhanceBypassCompare && !cfg.enhancedAudioPath.isNullOrBlank()
        if (useEnhanced) {
            val f = File(cfg.enhancedAudioPath!!)
            if (f.exists()) return f.absolutePath
        }
        return DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath
    }

    fun getCachedImageBitmap(path: String): ImageBitmap? {
        val key = "img:$path"
        frameCache[key]?.let { return it }
        val file = DesktopMediaProbe.resolveLocalFile(path)
        if (!file.exists()) return null
        val loaded = DesktopMediaProbe.loadSkiaImageBitmap(file) ?: return null
        frameCache[key] = loaded
        return loaded
    }

    fun getCachedSkiaImage(path: String): SkiaImage? {
        skiaImageCache[path]?.let { return it }
        val file = DesktopMediaProbe.resolveLocalFile(path)
        if (!file.exists()) return null
        val loaded = runCatching { SkiaImage.makeFromEncoded(file.readBytes()) }.getOrNull() ?: return null
        skiaImageCache[path] = loaded
        return loaded
    }

    fun invalidatePath(path: String) {
        frameCache.remove("img:$path")
        skiaImageCache.remove(path)
        audioPcmCache.remove(path)
    }

    fun prepareStreamForPlayback(clip: Clip, timelineMs: Long, fps: Int = 30) {
        if (clip.kind != MediaKind.VIDEO) return
        val localMs = (timelineMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val sourceMs = (clip.trimStartMs + (localMs * clip.speed).toLong())
            .coerceIn(0L, (clip.sourceDurationMs - 30L).coerceAtLeast(0L))
        val path = DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath
        val (targetW, targetH) = computePreviewSize(clip.width, clip.height, streamMaxEdge)
        val streamFps = fps.coerceIn(24, 30)
        val speed = clip.speed.coerceIn(0.25f, 4f)
        val decoder = getOrStartStreamDecoder(clip.id, path, sourceMs, targetW, targetH, streamFps, speed)
        decoder?.waitForFirstFrame(350L)
    }

    suspend fun decodeClipFrame(
        clip: Clip,
        timelineMs: Long,
        streamingPlayback: Boolean,
        fps: Int = 30
    ): ImageBitmap? {
        if (clip.kind == MediaKind.IMAGE) {
            return withContext(Dispatchers.IO) { getCachedImageBitmap(resolveEffectiveImagePath(clip)) }
        }
        val skia = decodeClipSkiaImage(clip, timelineMs, streamingPlayback, fps) ?: return null
        return runCatching { skia.toComposeImageBitmap() }.getOrNull()
    }

    suspend fun decodeClipSkiaImage(
        clip: Clip,
        timelineMs: Long,
        streamingPlayback: Boolean,
        fps: Int = 30
    ): SkiaImage? {
        if (clip.kind == MediaKind.IMAGE) {
            return withContext(Dispatchers.IO) { getCachedSkiaImage(resolveEffectiveImagePath(clip)) }
        }
        if (clip.kind != MediaKind.VIDEO) return null

        val localMs = (timelineMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val sourceMs = (clip.trimStartMs + (localMs * clip.speed).toLong())
            .coerceIn(0L, (clip.sourceDurationMs - 30L).coerceAtLeast(0L))
        val path = DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath

        if (streamingPlayback) {
            val (targetW, targetH) = computePreviewSize(clip.width, clip.height, streamMaxEdge)
            val streamFps = fps.coerceIn(24, 30)
            val speed = clip.speed.coerceIn(0.25f, 4f)
            val decoder = getOrStartStreamDecoder(clip.id, path, sourceMs, targetW, targetH, streamFps, speed)
            val streamed = decoder?.pollFrameFor(sourceMs)
            if (streamed != null) return streamed
            return skiaImageCache["vid:$path:${(sourceMs / frameBucketMs) * frameBucketMs}"]
        }

        val bucketMs = (sourceMs / frameBucketMs) * frameBucketMs
        val cacheKey = "vid:$path:$bucketMs"
        skiaImageCache[cacheKey]?.let { return it }

        return withContext(Dispatchers.IO) {
            skiaImageCache[cacheKey]?.let { return@withContext it }
            val (targetW, targetH) = computePreviewSize(clip.width, clip.height, scrubMaxEdge)
            val decoded = decodeSingleFrameSkia(path, sourceMs, targetW, targetH)
                ?: if (sourceMs > 0L) decodeSingleFrameSkia(path, 0L, targetW, targetH) else null
            if (decoded != null) {
                skiaImageCache[cacheKey] = decoded
            }
            decoded
        }
    }

    private fun computePreviewSize(rawW: Int, rawH: Int, maxEdge: Int): Pair<Int, Int> {
        val srcW = rawW.coerceAtLeast(160)
        val srcH = rawH.coerceAtLeast(160)
        val longest = max(srcW, srcH)
        val scale = min(1f, maxEdge.toFloat() / longest.toFloat())
        val targetW = ((srcW * scale).roundToInt().coerceAtLeast(128) / 2) * 2
        val targetH = ((srcH * scale).roundToInt().coerceAtLeast(128) / 2) * 2
        return targetW to targetH
    }

    private fun getOrStartStreamDecoder(
        clipId: String,
        path: String,
        sourceMs: Long,
        w: Int,
        h: Int,
        fps: Int,
        speed: Float
    ): AsyncVideoStreamDecoder? {
        val existing = activeStreams[clipId]
        if (existing != null && existing.matches(path, w, h, fps, speed, sourceMs)) {
            return existing
        }
        return synchronized(streamLock) {
            val again = activeStreams[clipId]
            if (again != null && again.matches(path, w, h, fps, speed, sourceMs)) {
                return@synchronized again
            }
            again?.close()
            val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return@synchronized null
            val created = AsyncVideoStreamDecoder(
                ffmpeg = ffmpeg,
                path = path,
                startSourceMs = sourceMs,
                width = w,
                height = h,
                fps = fps,
                speed = speed
            )
            activeStreams[clipId] = created
            created
        }
    }

    fun retainActiveStreams(activeClipIds: Set<String>) {
        if (activeStreams.isEmpty()) return
        val toRemove = activeStreams.keys.filter { it !in activeClipIds }
        if (toRemove.isEmpty()) return
        synchronized(streamLock) {
            toRemove.forEach { id ->
                activeStreams.remove(id)?.close()
            }
        }
    }

    private fun decodeSingleFrameSkia(path: String, sourceMs: Long, w: Int, h: Int): SkiaImage? {
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return null
        val secStr = String.format(Locale.US, "%.3f", sourceMs / 1000.0)
        return runCatching {
            val proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-ss", secStr,
                "-i", path,
                "-frames:v", "1",
                "-vf", "scale=$w:$h:flags=fast_bilinear",
                "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val frameBytes = w * h * 4
            val buf = ByteArray(frameBytes)
            val ok = readFully(BufferedInputStream(proc.inputStream, 256 * 1024), buf)
            proc.destroyForcibly()
            if (ok) bgraToSkiaImage(buf, w, h) else null
        }.onFailure {
            DesktopMediaProbe.logDiag("decodeSingleFrameSkia failed ($path): ${it.message}")
        }.getOrNull()
    }

    fun stopVideoStream() {
        synchronized(streamLock) {
            activeStreams.values.forEach { it.close() }
            activeStreams.clear()
        }
    }

    fun startAudioPlayback(
        projectProvider: () -> CalyProject,
        playheadMsProvider: () -> Long,
        onFinished: () -> Unit = {}
    ) {
        stopAudioPlayback()
        audioPlaying = true
        audioThread = thread(isDaemon = true, name = "CalyDesktopAudio") {
            val sampleRate = 48_000
            val format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
            val line = runCatching {
                val info = DataLine.Info(SourceDataLine::class.java, format)
                (AudioSystem.getLine(info) as SourceDataLine).apply {
                    open(format, sampleRate * 4 / 5)
                    start()
                }
            }.getOrNull() ?: return@thread

            try {
                val chunkFrames = sampleRate / 25
                val mixL = FloatArray(chunkFrames)
                val mixR = FloatArray(chunkFrames)
                val outBytes = ByteArray(chunkFrames * 4)
                val eqChains = HashMap<String, DesktopAudioDsp.ClipEqChain>()
                var cursorFrame = (playheadMsProvider().coerceAtLeast(0L) * sampleRate.toLong()) / 1000L

                while (audioPlaying) {
                    val project = projectProvider()
                    val playheadMs = playheadMsProvider()
                    val totalMs = project.totalDurationMs
                    if (totalMs <= 0L || playheadMs >= totalMs) {
                        Thread.sleep(25)
                        continue
                    }

                    val expectedFrame = (playheadMs.coerceAtLeast(0L) * sampleRate.toLong()) / 1000L
                    val driftFrames = kotlin.math.abs(cursorFrame - expectedFrame)
                    if (driftFrames > sampleRate / 5) {
                        cursorFrame = expectedFrame
                        eqChains.values.forEach { it.reset() }
                    }

                    val chunkStartMs = (cursorFrame * 1000L) / sampleRate
                    val chunkEndMs = ((cursorFrame + chunkFrames) * 1000L) / sampleRate
                    mixL.fill(0f)
                    mixR.fill(0f)

                    val activeAudioClips = buildList {
                        project.tracks.forEach { track ->
                            if (track.isMuted) return@forEach
                            if (track.type == TrackType.TEXT || track.type == TrackType.ADJUSTMENT) return@forEach
                            track.clips.forEach { clip ->
                                if (clip.isMuted || (clip.kind != MediaKind.VIDEO && clip.kind != MediaKind.AUDIO)) return@forEach
                                if (clip.startPositionMs < chunkEndMs && clip.endPositionMs > chunkStartMs) {
                                    add(clip)
                                }
                            }
                        }
                    }

                    for (clip in activeAudioClips) {
                        val path = resolveEffectiveAudioPath(clip)
                        val pcm = getOrDecodeAudioPcm48kMono(path) ?: continue
                        val eq = eqChains.getOrPut(clip.id) { DesktopAudioDsp.ClipEqChain() }
                        DesktopAudioDsp.mixClipRange(
                            clip = clip,
                            pcm = pcm,
                            timelineStartFrame = cursorFrame,
                            frameCount = chunkFrames,
                            mixL = mixL,
                            mixR = mixR,
                            eqChain = eq,
                            sampleRate = sampleRate
                        )
                    }

                    for (f in 0 until chunkFrames) {
                        val sl = DesktopAudioDsp.softLimit(mixL[f]).coerceIn(-1f, 1f)
                        val sr = DesktopAudioDsp.softLimit(mixR[f]).coerceIn(-1f, 1f)
                        val l = (sl * 32767f).toInt().toShort()
                        val r = (sr * 32767f).toInt().toShort()
                        val off = f * 4
                        outBytes[off] = (l.toInt() and 0xFF).toByte()
                        outBytes[off + 1] = ((l.toInt() ushr 8) and 0xFF).toByte()
                        outBytes[off + 2] = (r.toInt() and 0xFF).toByte()
                        outBytes[off + 3] = ((r.toInt() ushr 8) and 0xFF).toByte()
                    }
                    line.write(outBytes, 0, outBytes.size)
                    cursorFrame += chunkFrames
                }
            } catch (_: Throwable) {
            } finally {
                runCatching {
                    line.stop()
                    line.flush()
                    line.close()
                }
                onFinished()
            }
        }
    }

    fun stopAudioPlayback() {
        audioPlaying = false
        runCatching { audioThread?.interrupt() }
        audioThread = null
    }

    fun getOrDecodeAudioPcm48kMono(path: String): ShortArray? {
        audioPcmCache[path]?.let { return it }
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return null
        val file = DesktopMediaProbe.resolveLocalFile(path)
        if (!file.exists()) return null
        val decoded = runCatching {
            val proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-i", file.absolutePath,
                "-vn", "-ac", "1", "-ar", "48000",
                "-f", "s16le", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(32 * 1024)
            proc.inputStream.use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
            }
            proc.waitFor()
            val raw = out.toByteArray()
            val count = raw.size / 2
            if (count <= 0) return@runCatching null
            val shorts = ShortArray(count)
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
            shorts
        }.getOrNull()
        if (decoded != null) {
            audioPcmCache[path] = decoded
        }
        return decoded
    }

    fun release() {
        stopAudioPlayback()
        stopVideoStream()
        frameCache.clear()
        skiaImageCache.clear()
        audioPcmCache.clear()
    }

    private fun readFully(input: java.io.InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val read = input.read(buf, off, buf.size - off)
            if (read <= 0) return false
            off += read
        }
        return true
    }

    private fun bgraToSkiaImage(bgra: ByteArray, w: Int, h: Int): SkiaImage {
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        val bmp = Bitmap()
        bmp.installPixels(info, bgra, w * 4)
        bmp.setImmutable()
        return SkiaImage.makeFromBitmap(bmp)
    }

    private class AsyncVideoStreamDecoder(
        ffmpeg: String,
        private val path: String,
        private val startSourceMs: Long,
        private val width: Int,
        private val height: Int,
        private val fps: Int,
        private val speed: Float
    ) {
        private data class QueuedFrame(val sourceMs: Long, val image: SkiaImage)

        private val lock = Object()
        private val queue = ArrayDeque<QueuedFrame>()
        private val maxBufferFrames = 14
        private val stepMs = (1000.0 / fps.coerceAtLeast(15)).coerceAtLeast(16.0)
        private val sourceStepMs = stepMs * speed.toDouble()

        @Volatile
        private var closed = false
        @Volatile
        private var reachedEof = false
        @Volatile
        private var lastProducedMs = startSourceMs
        @Volatile
        private var lastPolledFrame: SkiaImage? = null

        private var proc: Process? = null
        private val readerThread: Thread

        init {
            val secStr = String.format(Locale.US, "%.3f", startSourceMs / 1000.0)
            val vf = if (speed in 0.98f..1.02f) {
                "scale=$width:$height:flags=fast_bilinear,fps=$fps"
            } else {
                val ptsFactor = String.format(Locale.US, "%.4f", 1.0 / speed.coerceIn(0.25f, 4f))
                "setpts=$ptsFactor*PTS,scale=$width:$height:flags=fast_bilinear,fps=$fps"
            }
            val startedProc = runCatching {
                ProcessBuilder(
                    ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                    "-threads", "4",
                    "-ss", secStr,
                    "-i", path,
                    "-vf", vf,
                    "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1"
                ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            }.getOrNull()
            proc = startedProc

            readerThread = thread(isDaemon = true, name = "CalyVideoDecoder") {
                val p = startedProc ?: return@thread
                val frameBytes = width * height * 4
                val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
                val input = BufferedInputStream(p.inputStream, 512 * 1024)
                val buf = ByteArray(frameBytes)
                var frameIdx = 0L
                try {
                    while (!closed) {
                        synchronized(lock) {
                            while (!closed && queue.size >= maxBufferFrames) {
                                lock.wait(25L)
                            }
                        }
                        if (closed) break
                        var off = 0
                        while (off < frameBytes) {
                            val r = input.read(buf, off, frameBytes - off)
                            if (r <= 0) {
                                reachedEof = true
                                break
                            }
                            off += r
                        }
                        if (closed || reachedEof || off < frameBytes) break
                        val bmp = Bitmap()
                        bmp.installPixels(info, buf.copyOf(), width * 4)
                        bmp.setImmutable()
                        val img = SkiaImage.makeFromBitmap(bmp)
                        val ptsMs = startSourceMs + (frameIdx * sourceStepMs).toLong()
                        frameIdx++
                        synchronized(lock) {
                            if (closed) {
                                runCatching { img.close() }
                            } else {
                                queue.addLast(QueuedFrame(ptsMs, img))
                                lastProducedMs = ptsMs
                                lock.notifyAll()
                            }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    reachedEof = true
                    runCatching { p.destroyForcibly() }
                    synchronized(lock) { lock.notifyAll() }
                }
            }
        }

        fun matches(p: String, w: Int, h: Int, f: Int, sp: Float, requestedMs: Long): Boolean {
            if (closed) return false
            if (path != p || width != w || height != h || fps != f) return false
            if (kotlin.math.abs(speed - sp) > 0.02f) return false
            if (requestedMs < startSourceMs - 120L) return false
            if (!reachedEof && requestedMs > lastProducedMs + 5000L) return false
            return true
        }

        fun waitForFirstFrame(timeoutMs: Long) {
            val deadline = System.currentTimeMillis() + timeoutMs
            synchronized(lock) {
                while (!closed && !reachedEof && queue.isEmpty() && lastPolledFrame == null) {
                    val rem = deadline - System.currentTimeMillis()
                    if (rem <= 0L) break
                    lock.wait(rem)
                }
            }
        }

        fun pollFrameFor(requestedSourceMs: Long): SkiaImage? {
            synchronized(lock) {
                var picked: QueuedFrame? = null
                while (queue.isNotEmpty()) {
                    val head = queue.peekFirst()
                    if (head.sourceMs <= requestedSourceMs + (sourceStepMs * 0.6).toLong()) {
                        picked = queue.removeFirst()
                    } else {
                        break
                    }
                }
                if (picked != null) {
                    lastPolledFrame = picked.image
                    lock.notifyAll()
                    return picked.image
                }
                if (lastPolledFrame == null && queue.isNotEmpty()) {
                    val first = queue.removeFirst()
                    lastPolledFrame = first.image
                    lock.notifyAll()
                    return first.image
                }
                return lastPolledFrame
            }
        }

        fun close() {
            closed = true
            runCatching { proc?.destroyForcibly() }
            synchronized(lock) {
                queue.clear()
                lock.notifyAll()
            }
            runCatching { readerThread.interrupt() }
        }
    }
}
