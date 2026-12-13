package com.caly.studio.engine.nativecore

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object CalyNativeEngine {
    val isLoaded: Boolean = runCatching {
        System.loadLibrary("caly_native")
        true
    }.getOrDefault(false)

    val engineVersion: String
        get() = if (isLoaded) {
            runCatching { nativeVersion() }.getOrDefault("CalyNative Fallback")
        } else {
            "CalyNative JVM Fallback"
        }

    fun computeWaveformPeaks(pcmSamples: ShortArray, bucketCount: Int): FloatArray {
        if (pcmSamples.isEmpty() || bucketCount <= 0) return FloatArray(0)
        if (isLoaded) {
            return runCatching {
                nativeComputeWaveformPeaks(pcmSamples, bucketCount)
            }.getOrElse {
                fallbackWaveformPeaks(pcmSamples, bucketCount)
            }
        }
        return fallbackWaveformPeaks(pcmSamples, bucketCount)
    }

    fun detectBeatsMs(peaks: FloatArray, bucketDurationMs: Float, sensitivity: Float = 1.35f): LongArray {
        if (peaks.size < 4 || bucketDurationMs <= 0f) return LongArray(0)
        if (isLoaded) {
            return runCatching {
                nativeDetectBeatsMs(peaks, bucketDurationMs, sensitivity)
            }.getOrDefault(LongArray(0))
        }
        return LongArray(0)
    }

    private fun fallbackWaveformPeaks(pcmSamples: ShortArray, bucketCount: Int): FloatArray {
        val out = FloatArray(bucketCount)
        val step = pcmSamples.size.toDouble() / bucketCount.toDouble()
        var maxPeak = 1e-5f
        for (b in 0 until bucketCount) {
            val start = (b * step).toInt()
            val end = min(pcmSamples.size, max(start + 1, ((b + 1) * step).toInt()))
            var sumSq = 0.0
            var peak = 0f
            for (i in start until end) {
                val n = pcmSamples[i] / 32768f
                peak = max(peak, abs(n))
                sumSq += n * n
            }
            val rms = sqrt(sumSq / max(1, end - start))
            val blended = (0.65 * peak + 0.35 * rms).toFloat()
            out[b] = blended
            if (blended > maxPeak) maxPeak = blended
        }
        val inv = 1f / maxPeak
        for (i in out.indices) {
            out[i] = (out[i] * inv).coerceIn(0.04f, 1f)
        }
        return out
    }

    private external fun nativeVersion(): String
    private external fun nativeComputeWaveformPeaks(pcmSamples: ShortArray, bucketCount: Int): FloatArray
    private external fun nativeDetectBeatsMs(peaks: FloatArray, bucketDurationMs: Float, sensitivity: Float): LongArray
}
