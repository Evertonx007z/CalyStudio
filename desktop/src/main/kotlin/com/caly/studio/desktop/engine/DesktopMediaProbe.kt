package com.caly.studio.desktop.engine

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.HardwareTier
import com.caly.studio.core.model.MediaKind
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.math.abs

data class DesktopHardwareCapabilities(
    val profile: HardwareProfile,
    val cpuCores: Int,
    val ffmpegPath: String?,
    val ffprobePath: String?,
    val h264HwEncoder: String?,
    val hevcHwEncoder: String?
) {
    val hasFfmpeg: Boolean get() = ffmpegPath != null
    val h264EncoderLabel: String
        get() = when (h264HwEncoder) {
            "h264_nvenc" -> "NVIDIA NVENC"
            "h264_amf" -> "AMD AMF"
            "h264_qsv" -> "Intel QuickSync"
            "h264_videotoolbox" -> "Apple VideoToolbox"
            else -> "CPU x264"
        }
    val hevcEncoderLabel: String
        get() = when (hevcHwEncoder) {
            "hevc_nvenc" -> "NVIDIA NVENC"
            "hevc_amf" -> "AMD AMF"
            "hevc_qsv" -> "Intel QuickSync"
            "hevc_videotoolbox" -> "Apple VideoToolbox"
            else -> "CPU x265"
        }
}

object DesktopHardwareDetector {
    @Volatile
    private var cached: DesktopHardwareCapabilities? = null

    fun detect(): DesktopHardwareCapabilities {
        cached?.let { return it }
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val totalRamMb = detectTotalRamMb()
        val ffmpeg = findExecutable("ffmpeg")
        val ffprobe = findSiblingExecutable(ffmpeg, "ffprobe") ?: findExecutable("ffprobe")
        val encodersOutput = if (ffmpeg != null) {
            runCatching {
                val p = ProcessBuilder(ffmpeg, "-nostdin", "-hide_banner", "-encoders")
                    .redirectErrorStream(true)
                    .start()
                p.inputStream.bufferedReader().readText().also { p.waitFor() }
            }.getOrDefault("")
        } else {
            ""
        }

        val h264Hw = listOf("h264_nvenc", "h264_amf", "h264_qsv", "h264_videotoolbox")
            .firstOrNull { encodersOutput.contains(it) && probeEncoderWorks(ffmpeg, it) }
        val hevcHw = listOf("hevc_nvenc", "hevc_amf", "hevc_qsv", "hevc_videotoolbox")
            .firstOrNull { encodersOutput.contains(it) && probeEncoderWorks(ffmpeg, it) }

        val tier = when {
            totalRamMb >= 12_000L || h264Hw != null -> HardwareTier.FLAGSHIP
            totalRamMb >= 6_000L -> HardwareTier.MID_RANGE
            else -> HardwareTier.ENTRY
        }

        val osLabel = "${System.getProperty("os.name")} (${System.getProperty("os.arch")})"
        val profile = HardwareProfile(
            deviceModel = osLabel,
            socName = "$cores threads CPU",
            totalRamMb = totalRamMb,
            supportsH264HwEncoder = h264Hw != null,
            supportsHevcHwEncoder = hevcHw != null,
            supportsAv1HwDecoder = false,
            maxConcurrentDecoders = cores.coerceIn(4, 16),
            recommendedPreviewScale = 1.0f,
            recommendedProxyThresholdWidth = 3840,
            tier = tier
        )
        return DesktopHardwareCapabilities(
            profile = profile,
            cpuCores = cores,
            ffmpegPath = ffmpeg,
            ffprobePath = ffprobe,
            h264HwEncoder = h264Hw,
            hevcHwEncoder = hevcHw
        ).also { cached = it }
    }

    private fun probeEncoderWorks(ffmpeg: String?, encoder: String): Boolean {
        if (ffmpeg == null) return false
        return runCatching {
            val p = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-loglevel", "error",
                "-f", "lavfi", "-i", "color=c=black:s=256x256:d=0.1",
                "-frames:v", "1", "-c:v", encoder, "-f", "null", "-"
            ).redirectErrorStream(true).start()
            p.inputStream.readBytes()
            p.waitFor() == 0
        }.getOrDefault(false)
    }

    private fun detectTotalRamMb(): Long {
        return runCatching {
            val osBean = java.lang.management.ManagementFactory.getOperatingSystemMXBean()
            val method = osBean.javaClass.getMethod("getTotalMemorySize")
            method.isAccessible = true
            (method.invoke(osBean) as Long) / (1024L * 1024L)
        }.getOrElse {
            (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).coerceAtLeast(4096L)
        }
    }

    private fun resolveRealPath(file: File): String = runCatching {
        file.toPath().toRealPath().toFile().absolutePath
    }.getOrElse { file.absolutePath }

    private fun findSiblingExecutable(siblingPath: String?, name: String): String? {
        if (siblingPath == null) return null
        val isWin = System.getProperty("os.name").lowercase().contains("win")
        val exeName = if (isWin && !name.endsWith(".exe")) "$name.exe" else name
        val parent = File(siblingPath).parentFile ?: return null
        val candidate = File(parent, exeName)
        return if (candidate.exists()) resolveRealPath(candidate) else null
    }

    fun findExecutable(name: String): String? {
        val isWin = System.getProperty("os.name").lowercase().contains("win")
        val exeName = if (isWin && !name.endsWith(".exe")) "$name.exe" else name

        val localBin = File(DesktopPaths.rootDir, "bin/$exeName")
        if (localBin.exists()) return resolveRealPath(localBin)

        if (isWin) {
            val userHome = System.getProperty("user.home")
            val wingetPkgs = File(userHome, "AppData/Local/Microsoft/WinGet/Packages")
            if (wingetPkgs.isDirectory) {
                val foundInPkg = wingetPkgs.listFiles()
                    ?.filter { it.isDirectory && it.name.contains("ffmpeg", ignoreCase = true) }
                    ?.asSequence()
                    ?.flatMap { it.walkTopDown().maxDepth(4) }
                    ?.firstOrNull { it.isFile && it.name.equals(exeName, ignoreCase = true) }
                if (foundInPkg != null) return resolveRealPath(foundInPkg)
            }
            val winGetLink = File(userHome, "AppData/Local/Microsoft/WinGet/Links/$exeName")
            if (winGetLink.exists()) return resolveRealPath(winGetLink)
        }

        val pathDirs = System.getenv("PATH")?.split(File.pathSeparator).orEmpty()
        for (rawDir in pathDirs) {
            val dir = rawDir.trim().trim('"')
            if (dir.isEmpty()) continue
            val candidate = File(dir, exeName)
            if (candidate.exists()) return resolveRealPath(candidate)
        }

        if (isWin) {
            val common = listOf(
                File("C:/ffmpeg/bin/$exeName"),
                File("C:/Program Files/ffmpeg/bin/$exeName"),
                File(System.getProperty("user.home"), "scoop/shims/$exeName")
            )
            common.firstOrNull { it.exists() }?.let { return resolveRealPath(it) }
        }
        return null
    }
}

data class DesktopProbedMedia(
    val path: String,
    val displayName: String,
    val kind: MediaKind,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

object DesktopMediaProbe {
    private val imageExts = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
    private val audioExts = setOf("mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma")

    fun resolveLocalFile(mediaUri: String): File {
        if (mediaUri.startsWith("file://")) {
            return runCatching { File(java.net.URI(mediaUri)) }.getOrElse { File(mediaUri.removePrefix("file://")) }
        }
        return File(mediaUri)
    }

    suspend fun probe(file: File, forcedKind: MediaKind? = null): DesktopProbedMedia = withContext(Dispatchers.IO) {
        val ext = file.extension.lowercase()
        val kind = forcedKind ?: when {
            ext in imageExts -> MediaKind.IMAGE
            ext in audioExts -> MediaKind.AUDIO
            else -> MediaKind.VIDEO
        }
        if (kind == MediaKind.IMAGE) {
            var w = 1920
            var h = 1080
            runCatching {
                val img = ImageIO.read(file)
                if (img != null && img.width > 0 && img.height > 0) {
                    w = img.width
                    h = img.height
                }
            }
            return@withContext DesktopProbedMedia(
                path = file.absolutePath,
                displayName = file.name,
                kind = MediaKind.IMAGE,
                durationMs = 4_000L,
                width = w,
                height = h
            )
        }

        val hw = DesktopHardwareDetector.detect()
        val ffprobe = hw.ffprobePath
        val ffmpeg = hw.ffmpegPath
        var durationMs = 0L
        var width = 0
        var height = 0
        var rotation = 0

        if (ffprobe != null && file.exists()) {
            runCatching {
                val proc = ProcessBuilder(
                    ffprobe, "-v", "error",
                    "-show_entries", "format=duration:stream=codec_type,width,height:stream_side_data=rotation",
                    "-of", "default=noprint_wrappers=1",
                    file.absolutePath
                ).redirectErrorStream(true).start()
                val text = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                var inVideoStream = false
                for (rawLine in text.lines()) {
                    val line = rawLine.trim()
                    when {
                        line.startsWith("codec_type=") -> {
                            inVideoStream = line.substringAfter('=') == "video"
                        }
                        line.startsWith("duration=") -> {
                            val sec = line.substringAfter('=').trim().toDoubleOrNull()
                            if (sec != null && sec > 0.05) {
                                durationMs = (sec * 1000.0).toLong().coerceAtLeast(300L)
                            }
                        }
                        inVideoStream && line.startsWith("width=") -> {
                            val v = line.substringAfter('=').trim().toIntOrNull()
                            if (v != null && v > 0) width = v
                        }
                        inVideoStream && line.startsWith("height=") -> {
                            val v = line.substringAfter('=').trim().toIntOrNull()
                            if (v != null && v > 0) height = v
                        }
                        inVideoStream && line.startsWith("rotation=") -> {
                            val r = line.substringAfter('=').trim().toIntOrNull()
                            if (r != null) rotation = r
                        }
                    }
                }
            }.onFailure { logDiag("ffprobe failed for ${file.name}: ${it.message}") }
        }

        if ((durationMs <= 0L || width <= 0 || height <= 0) && ffmpeg != null && file.exists()) {
            runCatching {
                val proc = ProcessBuilder(ffmpeg, "-nostdin", "-hide_banner", "-i", file.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val text = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                val durMatch = Regex("""Duration:\s*(\d+):(\d+):(\d+)\.(\d+)""").find(text)
                if (durMatch != null && durationMs <= 0L) {
                    val hh = durMatch.groupValues[1].toLong()
                    val mm = durMatch.groupValues[2].toLong()
                    val ss = durMatch.groupValues[3].toLong()
                    val frac = durMatch.groupValues[4].padEnd(3, '0').take(3).toLong()
                    durationMs = ((hh * 3600L + mm * 60L + ss) * 1000L + frac).coerceAtLeast(300L)
                }
                val dimMatch = Regex("""Video:.*?,\s*(\d{2,5})x(\d{2,5})""").find(text)
                if (dimMatch != null && (width <= 0 || height <= 0)) {
                    width = dimMatch.groupValues[1].toIntOrNull() ?: 1920
                    height = dimMatch.groupValues[2].toIntOrNull() ?: 1080
                }
            }.onFailure { logDiag("ffmpeg fallback probe failed for ${file.name}: ${it.message}") }
        }

        if (abs(rotation) == 90 || abs(rotation) == 270) {
            val tmp = width
            width = height
            height = tmp
        }

        DesktopProbedMedia(
            path = file.absolutePath,
            displayName = file.name,
            kind = kind,
            durationMs = if (durationMs > 0L) durationMs else 4_000L,
            width = if (width > 0) width else 1920,
            height = if (height > 0) height else 1080
        )
    }

    fun toClip(probed: DesktopProbedMedia, startPositionMs: Long = -1L): Clip = Clip(
        id = "clip_${UUID.randomUUID().toString().take(8)}",
        mediaUri = probed.path,
        displayName = probed.displayName,
        kind = probed.kind,
        startPositionMs = startPositionMs,
        trimStartMs = 0L,
        trimEndMs = probed.durationMs,
        sourceDurationMs = probed.durationMs,
        width = probed.width,
        height = probed.height
    )

    suspend fun extractWaveformPeaks(path: String, bucketCount: Int = 120): FloatArray = withContext(Dispatchers.IO) {
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return@withContext FloatArray(0)
        val file = resolveLocalFile(path)
        if (!file.exists()) return@withContext FloatArray(0)
        runCatching {
            val proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-i", file.absolutePath,
                "-vn", "-ac", "1", "-ar", "8000",
                "-f", "s16le", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var totalBytes = 0
            val maxBytes = 9_600_000
            proc.inputStream.use { input ->
                while (totalBytes < maxBytes) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    val toWrite = minOf(read, maxBytes - totalBytes)
                    out.write(buf, 0, toWrite)
                    totalBytes += toWrite
                }
            }
            proc.destroyForcibly()
            val bytes = out.toByteArray()
            val shortCount = bytes.size / 2
            if (shortCount < 16) return@runCatching FloatArray(0)
            val pcm = ShortArray(shortCount)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
            CalyNativeEngine.computeWaveformPeaks(pcm, bucketCount)
        }.getOrDefault(FloatArray(0))
    }

    suspend fun extractThumbnailStrip(
        path: String,
        trimStartMs: Long,
        trimEndMs: Long,
        count: Int
    ): List<ImageBitmap> = withContext(Dispatchers.IO) {
        val file = resolveLocalFile(path)
        if (!file.exists() || count <= 0) return@withContext emptyList()
        val ext = file.extension.lowercase()
        if (ext in imageExts) {
            val img = loadSkiaImageBitmap(file) ?: return@withContext emptyList()
            return@withContext listOf(img)
        }
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath ?: return@withContext emptyList()
        val spanMs = (trimEndMs - trimStartMs).coerceAtLeast(200L)
        val stepMs = spanMs / count.coerceAtLeast(1)
        val thumbs = mutableListOf<ImageBitmap>()
        for (i in 0 until count) {
            val sampleSec = (trimStartMs + stepMs * i + stepMs / 3) / 1000.0
            var bytes = extractSingleThumbPng(ffmpeg, file.absolutePath, sampleSec)
            if ((bytes == null || bytes.isEmpty()) && i == 0 && sampleSec > 0.05) {
                bytes = extractSingleThumbPng(ffmpeg, file.absolutePath, 0.0)
            }
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching { SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() }
                    .getOrNull()?.let { thumbs += it }
            }
        }
        thumbs
    }

    private fun extractSingleThumbPng(ffmpeg: String, path: String, sampleSec: Double): ByteArray? {
        return runCatching {
            val proc = ProcessBuilder(
                ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
                "-ss", String.format(Locale.US, "%.3f", sampleSec),
                "-i", path,
                "-frames:v", "1",
                "-vf", "scale=180:-2",
                "-f", "image2pipe", "-vcodec", "png", "pipe:1"
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val raw = proc.inputStream.readBytes()
            proc.waitFor()
            raw
        }.getOrNull()
    }

    fun loadSkiaImageBitmap(file: File): ImageBitmap? = runCatching {
        if (!file.exists()) return null
        SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
    }.getOrNull()

    fun logDiag(msg: String) {
        runCatching {
            val f = File(DesktopPaths.rootDir, "media_diag.log")
            f.appendText("[${System.currentTimeMillis()}] $msg\n")
        }
    }
}
