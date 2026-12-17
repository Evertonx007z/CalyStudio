package com.caly.studio.engine.nativecore

import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object CalyNativeEngine {
    val isLoaded: Boolean = loadDesktopLibrary()

    val engineVersion: String
        get() = if (isLoaded) {
            runCatching { nativeVersion() }.getOrDefault("CalyNative Desktop")
        } else {
            "CalyNative JVM Fallback"
        }

    private fun loadDesktopLibrary(): Boolean {
        val osName = System.getProperty("os.name").lowercase()
        val libFileName = when {
            osName.contains("win") -> "caly_native.dll"
            osName.contains("mac") -> "libcaly_native.dylib"
            else -> "libcaly_native.so"
        }
        val resourceStream = CalyNativeEngine::class.java.classLoader.getResourceAsStream(libFileName)
        if (resourceStream != null) {
            val loaded = runCatching {
                val cacheDir = File(System.getProperty("user.home"), ".calystudio/native").apply { mkdirs() }
                val target = File(cacheDir, libFileName)
                val bytes = resourceStream.use { it.readBytes() }
                if (!target.exists() || target.length() != bytes.size.toLong()) {
                    FileOutputStream(target).use { it.write(bytes) }
                }
                System.load(target.absolutePath)
                true
            }.getOrDefault(false)
            if (loaded) return true
        }
        return runCatching {
            System.loadLibrary("caly_native")
            true
        }.getOrDefault(false)
    }

    fun computeWaveformPeaks(pcmSamples: ShortArray, bucketCount: Int): FloatArray {
        if (pcmSamples.isEmpty() || bucketCount <= 0) return FloatArray(0)
        if (isLoaded) {
            return runCatching { nativeComputeWaveformPeaks(pcmSamples, bucketCount) }
                .getOrElse { fallbackWaveformPeaks(pcmSamples, bucketCount) }
        }
        return fallbackWaveformPeaks(pcmSamples, bucketCount)
    }

    fun detectBeatsMs(peaks: FloatArray, bucketDurationMs: Float, sensitivity: Float = 1.35f): LongArray {
        if (peaks.size < 4 || bucketDurationMs <= 0f) return LongArray(0)
        if (isLoaded) {
            return runCatching { nativeDetectBeatsMs(peaks, bucketDurationMs, sensitivity) }
                .getOrDefault(LongArray(0))
        }
        return LongArray(0)
    }

    fun gtcrnExtractSpec(inFrame512: FloatArray, outSpec514: FloatArray) {
        if (isLoaded) nativeGtcrnExtractSpec(inFrame512, outSpec514)
    }

    fun gtcrnSynthesize(enhSpec514: FloatArray, outFrame512: FloatArray) {
        if (isLoaded) nativeGtcrnSynthesize(enhSpec514, outFrame512)
    }

    fun mossComputeChunk(
        chunkSamples: FloatArray,
        numFrames: Int,
        outFbanks: FloatArray,
        outStftReal: FloatArray,
        outStftImag: FloatArray
    ) {
        if (isLoaded) nativeMossComputeChunk(chunkSamples, numFrames, outFbanks, outStftReal, outStftImag)
    }

    fun mossSynthesizeChunk(
        stftReal: FloatArray,
        stftImag: FloatArray,
        mask: FloatArray,
        numFrames: Int,
        outSampleCount: Int
    ): FloatArray {
        if (isLoaded) return nativeMossSynthesizeChunk(stftReal, stftImag, mask, numFrames, outSampleCount)
        return FloatArray(outSampleCount)
    }

    fun applyBroadcastVoiceChain(
        dryPcm: FloatArray,
        wetPcm: FloatArray,
        sampleRate: Int,
        presetOrdinal: Int,
        strength: Float
    ): ShortArray {
        if (isLoaded) return nativeApplyBroadcastVoiceChain(dryPcm, wetPcm, sampleRate, presetOrdinal, strength)
        val n = min(dryPcm.size, wetPcm.size)
        return ShortArray(n) { i ->
            val v = (dryPcm[i] * (1f - strength) + wetPcm[i] * strength).coerceIn(-0.99f, 0.99f)
            (v * 32767f).toInt().toShort()
        }
    }

    fun extractRgbTileNchw(
        argbPixels: IntArray,
        imgW: Int,
        imgH: Int,
        tileX: Int,
        tileY: Int,
        tileW: Int,
        tileH: Int,
        outNchw: FloatArray
    ) {
        if (isLoaded) {
            nativeExtractRgbTileNchw(argbPixels, imgW, imgH, tileX, tileY, tileW, tileH, outNchw)
            return
        }
        val plane = tileW * tileH
        val inv255 = 1f / 255f
        for (ty in 0 until tileH) {
            val sy = (tileY + ty).coerceIn(0, imgH - 1)
            val sRow = sy * imgW
            val oRow = ty * tileW
            for (tx in 0 until tileW) {
                val sx = (tileX + tx).coerceIn(0, imgW - 1)
                val px = argbPixels[sRow + sx]
                val idx = oRow + tx
                outNchw[idx] = ((px ushr 16) and 0xFF) * inv255
                outNchw[plane + idx] = ((px ushr 8) and 0xFF) * inv255
                outNchw[plane * 2 + idx] = (px and 0xFF) * inv255
            }
        }
    }

    fun accumulateRgbTile(
        tileNchw: FloatArray,
        tileW: Int,
        tileH: Int,
        downsample2x: Boolean,
        dstX: Int,
        dstY: Int,
        outW: Int,
        outH: Int,
        featherLeft: Int,
        featherTop: Int,
        featherRight: Int,
        featherBottom: Int,
        accumRgb: FloatArray,
        accumWeight: FloatArray
    ) {
        if (isLoaded) {
            nativeAccumulateRgbTile(
                tileNchw, tileW, tileH, downsample2x, dstX, dstY, outW, outH,
                featherLeft, featherTop, featherRight, featherBottom,
                accumRgb, accumWeight
            )
            return
        }
        val plane = tileW * tileH
        val ds = downsample2x && tileW >= 2 && tileH >= 2
        val effW = if (ds) tileW / 2 else tileW
        val effH = if (ds) tileH / 2 else tileH
        for (ty in 0 until effH) {
            val oy = dstY + ty
            if (oy < 0 || oy >= outH) continue
            val oRow = oy * outW
            for (tx in 0 until effW) {
                val ox = dstX + tx
                if (ox < 0 || ox >= outW) continue
                val sx = if (ds) tx * 2 else tx
                val sy = if (ds) ty * 2 else ty
                val tIdx = sy * tileW + sx
                val oIdx = oRow + ox
                accumRgb[oIdx * 3] += tileNchw[tIdx].coerceIn(0f, 1f)
                accumRgb[oIdx * 3 + 1] += tileNchw[plane + tIdx].coerceIn(0f, 1f)
                accumRgb[oIdx * 3 + 2] += tileNchw[plane * 2 + tIdx].coerceIn(0f, 1f)
                accumWeight[oIdx] += 1f
            }
        }
    }

    fun finalizeAccumRgbToArgb(
        accumRgb: FloatArray,
        accumWeight: FloatArray,
        width: Int,
        height: Int
    ): IntArray {
        if (isLoaded) return nativeFinalizeAccumRgbToArgb(accumRgb, accumWeight, width, height)
        val total = width * height
        return IntArray(total) { i ->
            val w = if (accumWeight[i] > 1e-6f) 1f / accumWeight[i] else 1f
            val r = (accumRgb[i * 3] * w * 255f).toInt().coerceIn(0, 255)
            val g = (accumRgb[i * 3 + 1] * w * 255f).toInt().coerceIn(0, 255)
            val b = (accumRgb[i * 3 + 2] * w * 255f).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    fun resizeArgbLanczos3(
        srcArgb: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int
    ): IntArray {
        if (isLoaded) return nativeResizeArgbLanczos3(srcArgb, srcW, srcH, dstW, dstH)
        val out = IntArray(dstW * dstH)
        val sxRatio = srcW.toFloat() / dstW.toFloat()
        val syRatio = srcH.toFloat() / dstH.toFloat()
        for (y in 0 until dstH) {
            val sy = (y * syRatio).toInt().coerceIn(0, srcH - 1)
            for (x in 0 until dstW) {
                val sx = (x * sxRatio).toInt().coerceIn(0, srcW - 1)
                out[y * dstW + x] = srcArgb[sy * srcW + sx]
            }
        }
        return out
    }

    fun finishEnhancedImage(
        origScaledArgb: IntArray,
        aiScaledArgb: IntArray,
        width: Int,
        height: Int,
        presetOrdinal: Int,
        strength: Float
    ): IntArray {
        if (isLoaded) {
            return nativeFinishEnhancedImage(origScaledArgb, aiScaledArgb, width, height, presetOrdinal, strength)
        }
        val mix = strength.coerceIn(0f, 1f)
        val total = min(origScaledArgb.size, aiScaledArgb.size)
        return IntArray(total) { i ->
            val op = origScaledArgb[i]
            val ap = aiScaledArgb[i]
            val a = (op ushr 24) and 0xFF
            val r = (((op ushr 16) and 0xFF) * (1f - mix) + ((ap ushr 16) and 0xFF) * mix).toInt().coerceIn(0, 255)
            val g = (((op ushr 8) and 0xFF) * (1f - mix) + ((ap ushr 8) and 0xFF) * mix).toInt().coerceIn(0, 255)
            val b = ((op and 0xFF) * (1f - mix) + (ap and 0xFF) * mix).toInt().coerceIn(0, 255)
            (a shl 24) or (r shl 16) or (g shl 8) or b
        }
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

    fun winOpenFiles(
        title: String,
        filterLabel: String,
        filterSpec: String,
        multiSelect: Boolean
    ): List<String>? {
        if (!isLoaded) return null
        return runCatching {
            nativeWinOpenFiles(title, filterLabel, filterSpec, multiSelect).toList()
        }.getOrNull()
    }

    fun winSaveFile(
        title: String,
        defaultDir: String,
        defaultFileName: String,
        filterLabel: String,
        filterSpec: String,
        defaultExt: String
    ): String? {
        if (!isLoaded) return null
        return runCatching {
            nativeWinSaveFile(title, defaultDir, defaultFileName, filterLabel, filterSpec, defaultExt)
        }.getOrNull()
    }

    private external fun nativeVersion(): String
    private external fun nativeComputeWaveformPeaks(pcmSamples: ShortArray, bucketCount: Int): FloatArray
    private external fun nativeDetectBeatsMs(peaks: FloatArray, bucketDurationMs: Float, sensitivity: Float): LongArray
    private external fun nativeGtcrnExtractSpec(inFrame512: FloatArray, outSpec514: FloatArray)
    private external fun nativeGtcrnSynthesize(enhSpec514: FloatArray, outFrame512: FloatArray)
    private external fun nativeMossComputeChunk(
        chunkSamples: FloatArray,
        numFrames: Int,
        outFbanks: FloatArray,
        outStftReal: FloatArray,
        outStftImag: FloatArray
    )
    private external fun nativeMossSynthesizeChunk(
        stftReal: FloatArray,
        stftImag: FloatArray,
        mask: FloatArray,
        numFrames: Int,
        outSampleCount: Int
    ): FloatArray
    private external fun nativeApplyBroadcastVoiceChain(
        dryPcm: FloatArray,
        wetPcm: FloatArray,
        sampleRate: Int,
        presetOrdinal: Int,
        strength: Float
    ): ShortArray
    private external fun nativeExtractRgbTileNchw(
        argbPixels: IntArray,
        imgW: Int,
        imgH: Int,
        tileX: Int,
        tileY: Int,
        tileW: Int,
        tileH: Int,
        outNchw: FloatArray
    )
    private external fun nativeAccumulateRgbTile(
        tileNchw: FloatArray,
        tileW: Int,
        tileH: Int,
        downsample2x: Boolean,
        dstX: Int,
        dstY: Int,
        outW: Int,
        outH: Int,
        featherLeft: Int,
        featherTop: Int,
        featherRight: Int,
        featherBottom: Int,
        accumRgb: FloatArray,
        accumWeight: FloatArray
    )
    private external fun nativeFinalizeAccumRgbToArgb(
        accumRgb: FloatArray,
        accumWeight: FloatArray,
        width: Int,
        height: Int
    ): IntArray
    private external fun nativeResizeArgbLanczos3(
        srcArgb: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int
    ): IntArray
    private external fun nativeFinishEnhancedImage(
        origScaledArgb: IntArray,
        aiScaledArgb: IntArray,
        width: Int,
        height: Int,
        presetOrdinal: Int,
        strength: Float
    ): IntArray
    private external fun nativeWinOpenFiles(
        title: String,
        filterLabel: String,
        filterSpec: String,
        multiSelect: Boolean
    ): Array<String>
    private external fun nativeWinSaveFile(
        title: String,
        defaultDir: String,
        defaultFileName: String,
        filterLabel: String,
        filterSpec: String,
        defaultExt: String
    ): String?
}
