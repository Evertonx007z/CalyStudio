package com.caly.studio.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class HardwareTier {
    FLAGSHIP,
    MID_RANGE,
    ENTRY
}

@Serializable
data class HardwareProfile(
    val deviceModel: String,
    val socName: String,
    val totalRamMb: Long,
    val supportsH264HwEncoder: Boolean,
    val supportsHevcHwEncoder: Boolean,
    val supportsAv1HwDecoder: Boolean,
    val maxConcurrentDecoders: Int,
    val recommendedPreviewScale: Float,
    val recommendedProxyThresholdWidth: Int,
    val tier: HardwareTier
)
