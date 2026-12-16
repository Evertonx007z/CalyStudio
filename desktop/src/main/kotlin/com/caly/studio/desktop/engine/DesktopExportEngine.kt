package com.caly.studio.desktop.engine

import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipColorGrade
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.model.VideoScaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class DesktopExportProgress(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val stageLabel: String = "",
    val encoderLabel: String = "",
    val outputFile: File? = null,
    val error: String? = null
)

object DesktopExportEngine {

    fun buildColorGradeFilter(grade: ClipColorGrade): ColorFilter? {
        if (grade.isNeutral) return null
        val expGain = 2f.pow(grade.exposure.coerceIn(-1f, 1f) * 1.15f)
        val c = 1f + grade.contrast.coerceIn(-1f, 1f) * 0.65f
        val cOff = (0.5f * (1f - c))
        val s = 1f + grade.saturation.coerceIn(-1f, 1f)
        val lumR = 0.2126f
        val lumG = 0.7152f
        val lumB = 0.0722f
        val sr = (1f - s) * lumR
        val sg = (1f - s) * lumG
        val sb = (1f - s) * lumB

        val temp = grade.temperature.coerceIn(-1f, 1f)
        val rWarm = 1f + temp * 0.16f
        val bWarm = 1f - temp * 0.16f

        val r0 = (sr + s) * expGain * c * rWarm
        val r1 = sg * expGain * c * rWarm
        val r2 = sb * expGain * c * rWarm
        val g0 = sr * expGain * c
        val g1 = (sg + s) * expGain * c
        val g2 = sb * expGain * c
        val b0 = sr * expGain * c * bWarm
        val b1 = sg * expGain * c * bWarm
        val b2 = (sb + s) * expGain * c * bWarm

        val matrix = floatArrayOf(
            r0, r1, r2, 0f, cOff,
            g0, g1, g2, 0f, cOff,
            b0, b1, b2, 0f, cOff,
            0f, 0f, 0f, 1f, 0f
        )
        return ColorFilter.makeMatrix(ColorMatrix(matrix))
    }

    fun drawClipVignette(canvas: Canvas, dst: Rect, vignette: Float, opacity: Float = 1f) {
        val v = vignette.coerceIn(0f, 1f)
        if (v <= 0.005f) return
        val w = dst.width
        val h = dst.height
        if (w <= 1f || h <= 1f) return
        val cx = (dst.left + dst.right) * 0.5f
        val cy = (dst.top + dst.bottom) * 0.5f
        val radius = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat() * 0.58f
        val edgeAlpha = (v * 0.85f * opacity.coerceIn(0f, 1f)).coerceIn(0f, 0.92f)
        val midAlpha = (edgeAlpha * 0.24f).coerceIn(0f, 0.5f)
        val shader = Shader.makeRadialGradient(
            x = cx,
            y = cy,
            radius = radius.coerceAtLeast(1f),
            gradient = Gradient(
                Gradient.Colors(
                    colors = arrayOf(
                        Color4f(0f, 0f, 0f, 0f),
                        Color4f(0f, 0f, 0f, midAlpha),
                        Color4f(0f, 0f, 0f, edgeAlpha)
                    ),
                    positions = floatArrayOf(0f, 0.52f, 1f),
                    tileMode = FilterTileMode.CLAMP
                )
            )
        )
        val vigPaint = Paint().apply {
            isAntiAlias = true
            this.shader = shader
        }
        canvas.drawRect(dst, vigPaint)
        vigPaint.close()
    }

    suspend fun exportProject(
        project: CalyProject,
        settings: ExportSettings,
        outputFile: File,
        videoEngine: DesktopVideoEngine,
        onProgress: (DesktopExportProgress) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val hw = DesktopHardwareDetector.detect()
        val ffmpeg = hw.ffmpegPath ?: throw IllegalStateException("FFmpeg não encontrado no PC")

        val totalMs = project.totalDurationMs.coerceAtLeast(500L)
        val fps = settings.frameRate.coerceIn(24, 60)
        val (outW, outH) = project.aspectRatio.resolveDimensions(settings.resolution.shortEdgePx)
        val totalFrames = ((totalMs / 1000.0) * fps).roundToInt().coerceAtLeast(1)

        val primaryEncoder = when (settings.codec) {
            ExportCodec.H264 -> if (settings.preferHardware && hw.h264HwEncoder != null) hw.h264HwEncoder else "libx264"
            ExportCodec.HEVC -> if (settings.preferHardware && hw.hevcHwEncoder != null) hw.hevcHwEncoder else "libx265"
        }
        val softwareFallback = if (settings.codec == ExportCodec.HEVC) "libx265" else "libx264"
        val encodersToTry = if (primaryEncoder != softwareFallback) {
            listOf(primaryEncoder, softwareFallback)
        } else {
            listOf(primaryEncoder)
        }

        val tempAudioWav = File.createTempFile("caly_export_audio_", ".wav")
        try {
            onProgress(
                DesktopExportProgress(
                    isRunning = true,
                    progress = 0.02f,
                    currentFrame = 0,
                    totalFrames = totalFrames,
                    stageLabel = "Mixando trilhas de áudio...",
                    encoderLabel = encoderDisplayName(primaryEncoder, settings.codec)
                )
            )
            val hasAudio = mixProjectAudioToWav(project, totalMs, tempAudioWav, videoEngine)
            outputFile.parentFile?.mkdirs()

            var lastError: Throwable? = null
            for (videoEncoder in encodersToTry) {
                val encoderLabel = encoderDisplayName(videoEncoder, settings.codec)
                val attemptResult = runCatching {
                    runEncodePass(
                        ffmpeg = ffmpeg,
                        project = project,
                        settings = settings,
                        outputFile = outputFile,
                        videoEngine = videoEngine,
                        tempAudioWav = tempAudioWav,
                        hasAudio = hasAudio,
                        outW = outW,
                        outH = outH,
                        fps = fps,
                        totalFrames = totalFrames,
                        videoEncoder = videoEncoder,
                        encoderLabel = encoderLabel,
                        onProgress = onProgress
                    )
                }
                if (attemptResult.isSuccess && outputFile.exists() && outputFile.length() > 1024L) {
                    onProgress(
                        DesktopExportProgress(
                            isRunning = false,
                            progress = 1f,
                            currentFrame = totalFrames,
                            totalFrames = totalFrames,
                            stageLabel = "Exportação concluída!",
                            encoderLabel = encoderLabel,
                            outputFile = outputFile
                        )
                    )
                    return@withContext outputFile
                }
                lastError = attemptResult.exceptionOrNull()
                    ?: IllegalStateException("Arquivo exportado vazio com $encoderLabel")
                if (videoEncoder != encodersToTry.last()) {
                    onProgress(
                        DesktopExportProgress(
                            isRunning = true,
                            progress = 0.04f,
                            currentFrame = 0,
                            totalFrames = totalFrames,
                            stageLabel = "Alternando para codificador de compatibilidade...",
                            encoderLabel = encoderDisplayName(softwareFallback, settings.codec)
                        )
                    )
                }
            }
            throw lastError ?: IllegalStateException("Falha ao exportar vídeo")
        } finally {
            runCatching { tempAudioWav.delete() }
        }
    }

    private fun encoderDisplayName(videoEncoder: String, codec: ExportCodec): String {
        return when (videoEncoder) {
            "h264_nvenc", "hevc_nvenc" -> "NVIDIA NVENC"
            "h264_amf", "hevc_amf" -> "AMD AMF"
            "h264_qsv", "hevc_qsv" -> "Intel QuickSync"
            "h264_videotoolbox", "hevc_videotoolbox" -> "Apple VideoToolbox"
            else -> if (codec == ExportCodec.HEVC) "CPU x265" else "CPU x264"
        }
    }

    private suspend fun runEncodePass(
        ffmpeg: String,
        project: CalyProject,
        settings: ExportSettings,
        outputFile: File,
        videoEngine: DesktopVideoEngine,
        tempAudioWav: File,
        hasAudio: Boolean,
        outW: Int,
        outH: Int,
        fps: Int,
        totalFrames: Int,
        videoEncoder: String,
        encoderLabel: String,
        onProgress: (DesktopExportProgress) -> Unit
    ) {
        val cmd = buildList {
            add(ffmpeg)
            add("-nostdin")
            add("-hide_banner")
            add("-y")
            add("-v"); add("error")
            add("-f"); add("rawvideo")
            add("-pix_fmt"); add("bgra")
            add("-s"); add("${outW}x${outH}")
            add("-r"); add(fps.toString())
            add("-i"); add("pipe:0")
            if (hasAudio) {
                add("-i"); add(tempAudioWav.absolutePath)
            }
            add("-c:v"); add(videoEncoder)
            if (videoEncoder == "libx264" || videoEncoder == "libx265") {
                add("-preset"); add("medium")
            }
            add("-b:v"); add("${settings.bitrateMbps}M")
            add("-pix_fmt"); add("yuv420p")
            if (hasAudio) {
                add("-c:a"); add("aac")
                add("-b:a"); add("${settings.audioBitrateKbps}k")
                add("-shortest")
            }
            add("-movflags"); add("+faststart")
            add(outputFile.absolutePath)
        }

        val encoderProc = ProcessBuilder(cmd)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectErrorStream(false)
            .start()
        val stderrCollector = StringBuilder()
        val stderrReader = Thread {
            runCatching {
                encoderProc.errorStream.bufferedReader().forEachLine { stderrCollector.appendLine(it) }
            }
        }.apply { isDaemon = true; start() }

        val imageCache = HashMap<String, SkiaImage>()
        val activeReaders = HashMap<String, VideoFrameReader>()

        val bitmap = Bitmap()
        val info = ImageInfo(outW, outH, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        bitmap.allocPixels(info)
        val canvas = Canvas(bitmap)

        try {
            val encoderOut = BufferedOutputStream(encoderProc.outputStream, outW * outH * 4)
            val paint = Paint().apply { isAntiAlias = true }
            val blackPaint = Paint().apply { color = 0xFF000000.toInt() }

            for (frameIdx in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val timeMs = ((frameIdx * 1000.0) / fps).toLong()

                canvas.drawRect(Rect.makeWH(outW.toFloat(), outH.toFloat()), blackPaint)

                val visualTracks = project.tracks
                    .filter { it.isVisible && (it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY || it.type == TrackType.TEXT) }
                    .sortedBy {
                        when (it.type) {
                            TrackType.VIDEO -> 0
                            TrackType.OVERLAY -> 1
                            TrackType.TEXT -> 2
                            else -> 3
                        }
                    }

                val activeIdsThisFrame = HashSet<String>()
                for (track in visualTracks) {
                    val clip = track.clips.firstOrNull { timeMs in it.startPositionMs until it.endPositionMs } ?: continue
                    val localMs = (timeMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)

                    if (clip.kind == MediaKind.TEXT) {
                        DesktopTextRenderer.drawTextClip(
                            canvas = canvas,
                            clip = clip,
                            localMs = localMs,
                            canvasWidth = outW.toFloat(),
                            canvasHeight = outH.toFloat()
                        )
                    } else if (clip.kind == MediaKind.IMAGE) {
                        val path = videoEngine.resolveEffectiveImagePath(clip)
                        val img = imageCache.getOrPut(path) {
                            val f = DesktopMediaProbe.resolveLocalFile(path)
                            SkiaImage.makeFromEncoded(f.readBytes())
                        }
                        drawVisualLayer(canvas, img, clip, localMs, outW, outH, paint)
                    } else if (clip.kind == MediaKind.VIDEO) {
                        activeIdsThisFrame.add(clip.id)
                        val sourceMs = (clip.trimStartMs + (localMs * clip.speed).toLong())
                            .coerceIn(0L, clip.sourceDurationMs.coerceAtLeast(100L))
                        val reader = activeReaders.getOrPut(clip.id) {
                            val srcW = if (clip.width > 0) clip.width else outW
                            val srcH = if (clip.height > 0) clip.height else outH
                            val fitR = min(outW.toFloat() / srcW.toFloat(), outH.toFloat() / srcH.toFloat()).coerceAtMost(1f)
                            val decW = ((srcW * fitR).roundToInt().coerceAtLeast(64) / 2) * 2
                            val decH = ((srcH * fitR).roundToInt().coerceAtLeast(64) / 2) * 2
                            VideoFrameReader(
                                ffmpeg = ffmpeg,
                                path = DesktopMediaProbe.resolveLocalFile(clip.mediaUri).absolutePath,
                                startSourceMs = clip.trimStartMs,
                                width = decW,
                                height = decH,
                                fps = fps,
                                speed = clip.speed
                            )
                        }
                        val img = reader.readFrameAt(sourceMs)
                        if (img != null) {
                            drawVisualLayer(canvas, img, clip, localMs, outW, outH, paint)
                            img.close()
                        }
                    }
                }
                if (activeReaders.size > activeIdsThisFrame.size) {
                    val toClose = activeReaders.keys.filter { it !in activeIdsThisFrame }
                    toClose.forEach { cid ->
                        activeReaders.remove(cid)?.close()
                    }
                }

                val rawPixels = bitmap.readPixels(info, outW * 4, 0, 0)
                if (rawPixels != null) {
                    encoderOut.write(rawPixels)
                }

                if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                    val frac = 0.05f + 0.93f * ((frameIdx + 1).toFloat() / totalFrames.toFloat())
                    onProgress(
                        DesktopExportProgress(
                            isRunning = true,
                            progress = frac.coerceIn(0f, 0.99f),
                            currentFrame = frameIdx + 1,
                            totalFrames = totalFrames,
                            stageLabel = "Renderizando quadro ${frameIdx + 1} de $totalFrames",
                            encoderLabel = encoderLabel
                        )
                    )
                }
            }

            encoderOut.flush()
            encoderOut.close()
            val exitCode = encoderProc.waitFor()
            stderrReader.join(1500)
            if (exitCode != 0) {
                throw IllegalStateException("FFmpeg encerrou com código $exitCode: ${stderrCollector.toString().take(320)}")
            }
        } finally {
            activeReaders.values.forEach { it.close() }
            imageCache.values.forEach { runCatching { it.close() } }
            runCatching { bitmap.close() }
            runCatching { encoderProc.destroyForcibly() }
        }
    }

    private fun drawVisualLayer(
        canvas: Canvas,
        img: SkiaImage,
        clip: Clip,
        localMs: Long,
        outW: Int,
        outH: Int,
        paint: Paint
    ) {
        val transform = clip.evaluateTransformAt(localMs)
        if (transform.opacity <= 0.005f) return
        val grade = clip.evaluateColorGradeAt(localMs)
        val colorFilter = buildColorGradeFilter(grade)

        val imgW = img.width.toFloat().coerceAtLeast(1f)
        val imgH = img.height.toFloat().coerceAtLeast(1f)
        val fitScale = if (transform.scaleMode == VideoScaleMode.FILL) {
            max(outW / imgW, outH / imgH)
        } else {
            min(outW / imgW, outH / imgH)
        }
        val drawW = imgW * fitScale
        val drawH = imgH * fitScale

        val cx = outW * (0.5f + transform.translationX)
        val cy = outH * (0.5f + transform.translationY)

        paint.alpha = (transform.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        paint.colorFilter = colorFilter

        val dstRect = Rect.makeLTRB(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(transform.rotationDegrees)
        canvas.scale(transform.scale, transform.scale)
        canvas.drawImageRect(
            image = img,
            src = Rect.makeWH(imgW, imgH),
            dst = dstRect,
            paint = paint
        )
        drawClipVignette(canvas, dstRect, grade.vignette, transform.opacity)
        canvas.restore()
        paint.colorFilter = null
        colorFilter?.close()
    }

    private fun mixProjectAudioToWav(
        project: CalyProject,
        totalMs: Long,
        destWav: File,
        videoEngine: DesktopVideoEngine
    ): Boolean {
        val sampleRate = 48_000
        val audioClips = buildList {
            project.tracks.forEach { track ->
                if (track.isMuted) return@forEach
                if (track.type == TrackType.TEXT || track.type == TrackType.ADJUSTMENT) return@forEach
                track.clips.forEach { clip ->
                    if (!clip.isMuted && (clip.kind == MediaKind.VIDEO || clip.kind == MediaKind.AUDIO)) {
                        add(clip)
                    }
                }
            }
        }
        if (audioClips.isEmpty()) return false

        val totalFrames = ((totalMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1)
        val mixL = FloatArray(totalFrames)
        val mixR = FloatArray(totalFrames)
        var anySamples = false

        for (clip in audioClips) {
            val path = videoEngine.resolveEffectiveAudioPath(clip)
            val pcm = videoEngine.getOrDecodeAudioPcm48kMono(path) ?: continue
            anySamples = true
            val eqChain = DesktopAudioDsp.ClipEqChain()
            DesktopAudioDsp.mixClipRange(
                clip = clip,
                pcm = pcm,
                timelineStartFrame = 0L,
                frameCount = totalFrames,
                mixL = mixL,
                mixR = mixR,
                eqChain = eqChain,
                sampleRate = sampleRate
            )
        }

        if (!anySamples) return false

        val dataSize = totalFrames * 4
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(2)
            putInt(sampleRate)
            putInt(sampleRate * 4)
            putShort(4)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }
        BufferedOutputStream(FileOutputStream(destWav), 64 * 1024).use { out ->
            out.write(header.array())
            val buf = ByteArray(16 * 1024)
            var pos = 0
            for (i in 0 until totalFrames) {
                val sl = DesktopAudioDsp.softLimit(mixL[i]).coerceIn(-1f, 1f)
                val sr = DesktopAudioDsp.softLimit(mixR[i]).coerceIn(-1f, 1f)
                val l = (sl * 32767f).toInt().toShort()
                val r = (sr * 32767f).toInt().toShort()
                buf[pos++] = (l.toInt() and 0xFF).toByte()
                buf[pos++] = ((l.toInt() ushr 8) and 0xFF).toByte()
                buf[pos++] = (r.toInt() and 0xFF).toByte()
                buf[pos++] = ((r.toInt() ushr 8) and 0xFF).toByte()
                if (pos == buf.size) {
                    out.write(buf, 0, pos)
                    pos = 0
                }
            }
            if (pos > 0) out.write(buf, 0, pos)
        }
        return true
    }

    private class VideoFrameReader(
        ffmpeg: String,
        path: String,
        startSourceMs: Long,
        private val width: Int,
        private val height: Int,
        fps: Int,
        speed: Float
    ) {
        private val proc: Process
        private val input: InputStream
        private val frameBuf = ByteArray(width * height * 4)
        private val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
        private var lastFrameBytes: ByteArray? = null
        private var ended = false

        init {
            val secStr = String.format(Locale.US, "%.3f", startSourceMs / 1000.0)
            val vf = if (speed in 0.99f..1.01f) {
                "scale=$width:$height,fps=$fps"
            } else {
                val ptsFactor = String.format(Locale.US, "%.4f", 1.0 / speed.coerceIn(0.25f, 4f))
                "setpts=$ptsFactor*PTS,scale=$width:$height,fps=$fps"
            }
            proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-ss", secStr,
                "-i", path,
                "-vf", vf,
                "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            input = proc.inputStream
        }

        fun readFrameAt(sourceMs: Long): SkiaImage? {
            if (ended) {
                return lastFrameBytes?.let { SkiaImage.makeRaster(info, it, width * 4) }
            }
            var off = 0
            while (off < frameBuf.size) {
                val read = input.read(frameBuf, off, frameBuf.size - off)
                if (read <= 0) {
                    ended = true
                    return lastFrameBytes?.let { SkiaImage.makeRaster(info, it, width * 4) }
                }
                off += read
            }
            val copy = frameBuf.copyOf()
            lastFrameBytes = copy
            return SkiaImage.makeRaster(info, copy, width * 4)
        }

        fun close() {
            runCatching { proc.destroyForcibly() }
        }
    }
}
