package com.caly.studio.desktop

import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipAudioConfig
import com.caly.studio.core.model.ClipColorGrade
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import com.caly.studio.desktop.engine.DesktopAudioDsp
import com.caly.studio.desktop.engine.DesktopExportEngine
import com.caly.studio.desktop.engine.DesktopHardwareDetector
import com.caly.studio.desktop.engine.DesktopMediaProbe
import com.caly.studio.desktop.engine.DesktopVideoEngine
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DesktopNativeSmokeTest {
    @Test
    fun nativeDllLoadsAndExecutesDspAndImageOps() {
        assertTrue("Expected caly_native.dll to load", CalyNativeEngine.isLoaded)
        assertTrue(CalyNativeEngine.engineVersion.contains("CalyNative"))

        val pcm = ShortArray(2048) { i -> ((i * 19) % 24000 - 12000).toShort() }
        val peaks = CalyNativeEngine.computeWaveformPeaks(pcm, 32)
        assertEquals(32, peaks.size)
        assertTrue(peaks.any { it > 0.1f })

        val src = IntArray(16 * 16) { 0xFF336699.toInt() }
        val resized = CalyNativeEngine.resizeArgbLanczos3(src, 16, 16, 32, 32)
        assertEquals(32 * 32, resized.size)

        val finished = CalyNativeEngine.finishEnhancedImage(resized, resized, 32, 32, 0, 0.85f)
        assertEquals(32 * 32, finished.size)
    }

    @Test
    fun hardwareDetectorResolvesSystemProfile() {
        val caps = DesktopHardwareDetector.detect()
        assertTrue(caps.cpuCores >= 2)
        assertTrue(caps.profile.totalRamMb >= 1024L)
    }

    @Test
    fun videoProbeDecodeThumbnailAndExportRoundTrip() = runBlocking {
        val caps = DesktopHardwareDetector.detect()
        val ffmpeg = caps.ffmpegPath
        assertNotNull("Expected ffmpeg binary to be detected", ffmpeg)
        val tempDir = Files.createTempDirectory("caly_video_smoke_").toFile()
        val inputMp4 = File(tempDir, "sample_portrait.mp4")
        val outputMp4 = File(tempDir, "exported_out.mp4")
        val videoEngine = DesktopVideoEngine()
        try {
            val genExit = ProcessBuilder(
                ffmpeg!!, "-nostdin", "-hide_banner", "-y", "-v", "error",
                "-f", "lavfi", "-i", "testsrc2=size=360x640:rate=30:duration=1.2",
                "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000:duration=1.2",
                "-c:v", "libx264", "-pix_fmt", "yuv420p",
                "-c:a", "aac", "-shortest",
                inputMp4.absolutePath
            ).redirectErrorStream(true).start().waitFor()
            assertEquals("Synthetic MP4 generation failed", 0, genExit)
            assertTrue(inputMp4.exists() && inputMp4.length() > 2048L)

            val probe = DesktopMediaProbe.probe(inputMp4)
            assertEquals(MediaKind.VIDEO, probe.kind)
            assertTrue("Expected duration near 1200ms, got ${probe.durationMs}", probe.durationMs in 900L..1600L)
            assertEquals(360, probe.width)
            assertEquals(640, probe.height)

            val thumbs = DesktopMediaProbe.extractThumbnailStrip(
                path = inputMp4.absolutePath,
                trimStartMs = 0L,
                trimEndMs = probe.durationMs,
                count = 3
            )
            assertTrue("Expected thumbnails to be extracted", thumbs.isNotEmpty())

            val clip = Clip(
                id = "clip_smoke_1",
                kind = MediaKind.VIDEO,
                mediaUri = inputMp4.absolutePath,
                displayName = inputMp4.name,
                startPositionMs = 0L,
                sourceDurationMs = probe.durationMs,
                trimStartMs = 0L,
                trimEndMs = probe.durationMs,
                width = probe.width,
                height = probe.height
            )
            val decoded = videoEngine.decodeClipFrame(clip, 300L, streamingPlayback = false)
            assertNotNull("Expected decoded video frame", decoded)
            assertTrue(decoded!!.width > 0 && decoded.height > 0)

            videoEngine.prepareStreamForPlayback(clip, 0L, fps = 30)
            var streamedHits = 0
            val streamStartNs = System.nanoTime()
            for (step in 0 until 20) {
                val img = videoEngine.decodeClipSkiaImage(clip, step * 33L, streamingPlayback = true, fps = 30)
                if (img != null) streamedHits++
            }
            val streamElapsedMs = (System.nanoTime() - streamStartNs) / 1_000_000L
            assertTrue("Expected at least 18 streamed frames, got $streamedHits", streamedHits >= 18)
            assertTrue("Expected non-blocking streamed polling (< 500ms for 20 frames), took ${streamElapsedMs}ms", streamElapsedMs < 500L)
            videoEngine.stopVideoStream()

            val now = System.currentTimeMillis()
            val project = CalyProject(
                id = "proj_smoke",
                name = "Smoke Export",
                aspectRatio = AspectRatio.PORTRAIT_9_16,
                frameRate = 30,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                tracks = listOf(
                    Track(
                        id = "track_v1",
                        name = "Video 1",
                        type = TrackType.VIDEO,
                        clips = listOf(clip)
                    )
                )
            )
            val settings = ExportSettings(
                resolution = ExportResolution.HD_720P,
                frameRate = 30,
                codec = ExportCodec.H264,
                bitrateMbps = 4,
                audioBitrateKbps = 128,
                preferHardware = true
            )
            val exported = DesktopExportEngine.exportProject(
                project = project,
                settings = settings,
                outputFile = outputMp4,
                videoEngine = videoEngine,
                onProgress = {}
            )
            assertTrue("Expected exported MP4 to exist and be non-empty", exported.exists() && exported.length() > 4096L)

            val outProbe = DesktopMediaProbe.probe(exported)
            assertEquals(MediaKind.VIDEO, outProbe.kind)
            assertTrue("Expected exported duration >= 900ms, got ${outProbe.durationMs}", outProbe.durationMs >= 900L)
            assertTrue(outProbe.width > 0 && outProbe.height > 0)
        } finally {
            videoEngine.release()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun audioDspProcessesEqAndPitchCleanly() {
        val sr = DesktopAudioDsp.SAMPLE_RATE
        val pcm = ShortArray(sr / 2) { i ->
            (sin(2.0 * PI * 100.0 * i / sr) * 12000.0).toInt().toShort()
        }
        val flatClip = Clip(
            id = "c_flat",
            kind = MediaKind.AUDIO,
            mediaUri = "",
            displayName = "sine",
            startPositionMs = 0L,
            sourceDurationMs = 500L,
            trimStartMs = 0L,
            trimEndMs = 500L
        )
        val bassClip = flatClip.copy(
            id = "c_bass",
            audioConfig = ClipAudioConfig(bassDb = 9f, pitchSemitones = 3f)
        )
        val n = sr / 4
        val flatL = FloatArray(n)
        val flatR = FloatArray(n)
        val bassL = FloatArray(n)
        val bassR = FloatArray(n)

        DesktopAudioDsp.mixClipRange(flatClip, pcm, 0L, n, flatL, flatR, DesktopAudioDsp.ClipEqChain(), sr)
        DesktopAudioDsp.mixClipRange(bassClip, pcm, 0L, n, bassL, bassR, DesktopAudioDsp.ClipEqChain(), sr)

        val flatEnergy = flatL.sumOf { (it * it).toDouble() }
        val bassEnergy = bassL.sumOf { (it * it).toDouble() }
        assertTrue("Expected finite audio samples", bassL.all { it.isFinite() })
        assertTrue("Expected bass boost to increase low-frequency energy ($bassEnergy vs $flatEnergy)", bassEnergy > flatEnergy * 1.2)
    }

    @Test
    fun vignetteDarkensCornersWhilePreservingCenter() {
        val w = 128
        val h = 128
        val bmp = Bitmap()
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        bmp.allocPixels(info)
        val canvas = Canvas(bmp)
        val white = Paint().apply { color = 0xFFFFFFFF.toInt() }
        val rect = Rect.makeWH(w.toFloat(), h.toFloat())
        canvas.drawRect(rect, white)
        DesktopExportEngine.drawClipVignette(canvas, rect, vignette = 0.85f, opacity = 1f)
        val pixels = bmp.readPixels(info, w * 4, 0, 0)!!
        val centerOffset = ((h / 2) * w + (w / 2)) * 4
        val cornerOffset = 0
        val centerB = pixels[centerOffset].toInt() and 0xFF
        val cornerB = pixels[cornerOffset].toInt() and 0xFF
        assertTrue("Center should remain bright ($centerB)", centerB > 220)
        assertTrue("Corner should be visibly darkened ($cornerB vs $centerB)", cornerB < centerB - 80)
        white.close()
        bmp.close()
    }
}
