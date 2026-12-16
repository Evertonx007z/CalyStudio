package com.caly.studio.desktop

import com.caly.studio.desktop.engine.DesktopHardwareDetector
import com.caly.studio.engine.nativecore.CalyNativeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
