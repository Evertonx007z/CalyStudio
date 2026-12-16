package com.caly.studio.desktop.engine

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class DesktopVideoEngine {
    private val previewMaxEdge = 960
    private val frameBucketMs = 33L

    private val frameCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(120, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
                size > 160
        }
    )

    private val skiaImageCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, SkiaImage>(48, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SkiaImage>?): Boolean =
                size > 64
        }
    )

    private val audioPcmCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ShortArray>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ShortArray>?): Boolean =
                size > 24
        }
    )

    @Volatile
    private var activeStreamPath: String? = null
    @Volatile
    private var activeStreamW: Int = 0
    @Volatile
    private var activeStreamH: Int = 0
    @Volatile
    private var activeStreamFps: Int = 30
    @Volatile
    private var activeStreamNextMs: Long = -1L
    private var activeStreamProc: Process? = null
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

    suspend fun decodeClipFrame(
        clip: Clip,
        timelineMs: Long,
        streamingPlayback: Boolean,
        fps: Int = 30
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (clip.kind == MediaKind.IMAGE) {
            return@withContext getCachedImageBitmap(resolveEffectiveImagePath(clip))
        }
        if (clip.kind != MediaKind.VIDEO) return@withContext null

        val localMs = (timelineMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val sourceMs = (clip.trimStartMs + (localMs * clip.speed).toLong())
            .coerceIn(0L, (clip.sourceDurationMs - 30L).coerceAtLeast(0L))
        val bucketMs = (sourceMs / frameBucketMs) * frameBucketMs
        val path = DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath
        val cacheKey = "vid:$path:$bucketMs"
        frameCache[cacheKey]?.let { return@withContext it }

        val srcW = clip.width.coerceAtLeast(160)
        val srcH = clip.height.coerceAtLeast(160)
        val longest = max(srcW, srcH)
        val scale = min(1f, previewMaxEdge.toFloat() / longest.toFloat())
        val targetW = ((srcW * scale).roundToInt().coerceAtLeast(128) / 2) * 2
        val targetH = ((srcH * scale).roundToInt().coerceAtLeast(128) / 2) * 2

        val frame = if (streamingPlayback && clip.speed in 0.95f..1.05f) {
            readStreamedFrame(path, sourceMs, targetW, targetH, fps.coerceIn(15, 60))
        } else {
            stopVideoStream()
            decodeSingleFrameBgra(path, sourceMs, targetW, targetH)
                ?: if (sourceMs > 0L) decodeSingleFrameBgra(path, 0L, targetW, targetH) else null
        }
        if (frame != null) {
            frameCache[cacheKey] = frame
        }
        frame
    }

    private fun readStreamedFrame(
        path: String,
        sourceMs: Long,
        w: Int,
        h: Int,
        fps: Int
    ): ImageBitmap? = synchronized(streamLock) {
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return null
        val stepMs = (1000L / fps.coerceAtLeast(15)).coerceAtLeast(16L)
        val needsRestart = activeStreamProc == null ||
            activeStreamPath != path ||
            activeStreamW != w ||
            activeStreamH != h ||
            activeStreamFps != fps ||
            sourceMs < activeStreamNextMs - stepMs ||
            sourceMs > activeStreamNextMs + stepMs * 8

        if (needsRestart) {
            stopVideoStreamLocked()
            val secStr = String.format(Locale.US, "%.3f", sourceMs / 1000.0)
            val proc = runCatching {
                ProcessBuilder(
                    ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                    "-ss", secStr,
                    "-i", path,
                    "-vf", "scale=$w:$h,fps=$fps",
                    "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1"
                ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            }.getOrNull() ?: return null
            activeStreamProc = proc
            activeStreamPath = path
            activeStreamW = w
            activeStreamH = h
            activeStreamFps = fps
            activeStreamNextMs = sourceMs
        }

        val proc = activeStreamProc ?: return null
        val frameBytes = w * h * 4
        val buf = ByteArray(frameBytes)
        val input = proc.inputStream
        var latestValid = false
        val framesToRead = (((sourceMs - activeStreamNextMs) / stepMs).toInt() + 1).coerceIn(1, 6)
        repeat(framesToRead) {
            if (!readFully(input, buf)) {
                stopVideoStreamLocked()
                return if (latestValid) bgraToComposeBitmap(buf, w, h) else null
            }
            latestValid = true
            activeStreamNextMs += stepMs
        }
        if (latestValid) bgraToComposeBitmap(buf, w, h) else null
    }

    private fun decodeSingleFrameBgra(path: String, sourceMs: Long, w: Int, h: Int): ImageBitmap? {
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return null
        val secStr = String.format(Locale.US, "%.3f", sourceMs / 1000.0)
        return runCatching {
            val proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-ss", secStr,
                "-i", path,
                "-frames:v", "1",
                "-vf", "scale=$w:$h",
                "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val frameBytes = w * h * 4
            val buf = ByteArray(frameBytes)
            val ok = readFully(proc.inputStream, buf)
            proc.destroyForcibly()
            if (ok) bgraToComposeBitmap(buf, w, h) else null
        }.onFailure {
            DesktopMediaProbe.logDiag("decodeSingleFrameBgra failed ($path): ${it.message}")
        }.getOrNull()
    }

    fun stopVideoStream() {
        synchronized(streamLock) {
            stopVideoStreamLocked()
        }
    }

    private fun stopVideoStreamLocked() {
        runCatching { activeStreamProc?.destroyForcibly() }
        activeStreamProc = null
        activeStreamPath = null
        activeStreamNextMs = -1L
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

    private fun bgraToComposeBitmap(bgra: ByteArray, w: Int, h: Int): ImageBitmap {
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
        return SkiaImage.makeRaster(info, bgra, w * 4).toComposeImageBitmap()
    }
}
