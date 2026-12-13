package com.caly.studio.engine.media

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.HardwareTier
import com.caly.studio.core.model.PerformanceMode

object HardwareProfileDetector {
    fun detect(context: Context): HardwareProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        var hasH264HwEnc = false
        var hasHevcHwEnc = false
        var hasAv1HwDec = false
        var maxAvcInstances = 4

        for (info in codecList.codecInfos) {
            if (!info.isHardwareAccelerated) continue
            for (type in info.supportedTypes) {
                if (info.isEncoder && type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                    hasH264HwEnc = true
                }
                if (info.isEncoder && type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true)) {
                    hasHevcHwEnc = true
                }
                if (!info.isEncoder && type.equals(MediaFormat.MIMETYPE_VIDEO_AV1, ignoreCase = true)) {
                    hasAv1HwDec = true
                }
                if (!info.isEncoder && type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                    val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull()
                    if (caps != null && caps.maxSupportedInstances > 0) {
                        maxAvcInstances = maxAvcInstances.coerceAtLeast(caps.maxSupportedInstances)
                    }
                }
            }
        }

        val tier = when {
            totalRamMb >= 7200L && hasHevcHwEnc -> HardwareTier.FLAGSHIP
            totalRamMb >= 4500L && hasH264HwEnc -> HardwareTier.MID_RANGE
            else -> HardwareTier.ENTRY
        }

        val recommendedScale = when (tier) {
            HardwareTier.FLAGSHIP -> 1.0f
            HardwareTier.MID_RANGE -> 0.75f
            HardwareTier.ENTRY -> 0.5f
        }

        val proxyThreshold = when (tier) {
            HardwareTier.FLAGSHIP -> 3840
            HardwareTier.MID_RANGE -> 2560
            HardwareTier.ENTRY -> 1920
        }

        val socName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.ifBlank { Build.HARDWARE }
        } else {
            Build.HARDWARE
        }

        return HardwareProfile(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            socName = socName,
            totalRamMb = totalRamMb,
            supportsH264HwEncoder = hasH264HwEnc,
            supportsHevcHwEncoder = hasHevcHwEnc,
            supportsAv1HwDecoder = hasAv1HwDec,
            maxConcurrentDecoders = maxAvcInstances.coerceIn(2, 16),
            recommendedPreviewScale = recommendedScale,
            recommendedProxyThresholdWidth = proxyThreshold,
            tier = tier
        )
    }

    fun resolvePreviewShortEdge(
        performanceMode: PerformanceMode,
        profile: HardwareProfile
    ): Int = when (performanceMode) {
        PerformanceMode.QUALITY_FIRST -> 1080
        PerformanceMode.BATTERY_SAVER -> 540
        PerformanceMode.ADAPTIVE_AUTO -> when (profile.tier) {
            HardwareTier.FLAGSHIP -> 1080
            HardwareTier.MID_RANGE -> 720
            HardwareTier.ENTRY -> 540
        }
    }
}
