package com.caly.studio.desktop

import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import com.caly.studio.desktop.engine.DesktopExportEngine
import com.caly.studio.desktop.engine.DesktopHardwareDetector
import com.caly.studio.desktop.engine.DesktopMediaProbe
import com.caly.studio.desktop.engine.DesktopVideoEngine
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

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
}
