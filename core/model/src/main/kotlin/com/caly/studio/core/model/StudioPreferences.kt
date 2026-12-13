package com.caly.studio.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SurfaceThemeMode {
    AMOLED_BLACK,
    DARK,
    LIGHT,
    SYSTEM
}

@Serializable
enum class MotionPreference {
    EXPRESSIVE,
    STANDARD,
    REDUCED
}

@Serializable
enum class ControlDensity {
    COMPACT,
    COMFORTABLE
}

@Serializable
enum class PerformanceMode {
    ADAPTIVE_AUTO,
    QUALITY_FIRST,
    BATTERY_SAVER
}

@Serializable
data class StudioPreferences(
    val useDynamicColor: Boolean = true,
    val seedColorArgb: Long = 0xFF7C4DFF,
    val surfaceMode: SurfaceThemeMode = SurfaceThemeMode.AMOLED_BLACK,
    val motionPreference: MotionPreference = MotionPreference.EXPRESSIVE,
    val timelineTrackHeightDp: Int = 60,
    val leftHandedMode: Boolean = false,
    val controlDensity: ControlDensity = ControlDensity.COMFORTABLE,
    val performanceMode: PerformanceMode = PerformanceMode.ADAPTIVE_AUTO,
    val showSafeGuides: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true
)
