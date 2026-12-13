package com.caly.studio.core.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
enum class AspectRatio(
    val widthRatio: Int,
    val heightRatio: Int,
    val baseWidth: Int,
    val baseHeight: Int,
    val label: String
) {
    PORTRAIT_9_16(9, 16, 1080, 1920, "9:16"),
    LANDSCAPE_16_9(16, 9, 1920, 1080, "16:9"),
    SQUARE_1_1(1, 1, 1080, 1080, "1:1"),
    SOCIAL_4_5(4, 5, 1080, 1350, "4:5"),
    CINEMA_21_9(21, 9, 2520, 1080, "21:9");

    val ratio: Float get() = widthRatio.toFloat() / heightRatio.toFloat()

    fun resolveDimensions(shortEdgePx: Int): Pair<Int, Int> {
        val alignedShort = (shortEdgePx / 16) * 16
        return if (widthRatio <= heightRatio) {
            val w = alignedShort
            val h = ((alignedShort.toFloat() * heightRatio / widthRatio).toInt() / 16) * 16
            w to h
        } else {
            val h = alignedShort
            val w = ((alignedShort.toFloat() * widthRatio / heightRatio).toInt() / 16) * 16
            w to h
        }
    }

    companion object {
        fun fromDimensions(width: Int, height: Int): AspectRatio {
            if (width <= 0 || height <= 0) return PORTRAIT_9_16
            val r = width.toFloat() / height.toFloat()
            return entries.minByOrNull { abs(it.ratio - r) } ?: PORTRAIT_9_16
        }
    }
}

@Serializable
enum class TrackType {
    VIDEO,
    OVERLAY,
    AUDIO,
    ADJUSTMENT
}

@Serializable
enum class MediaKind {
    VIDEO,
    IMAGE,
    AUDIO
}

@Serializable
data class BezierEasing(
    val x1: Float = 0.2f,
    val y1: Float = 0.0f,
    val x2: Float = 0.0f,
    val y2: Float = 1.0f
) {
    fun evaluate(fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        var u = t
        repeat(8) {
            val x = sampleCurve(u, x1, x2) - t
            if (abs(x) < 1e-4f) return sampleCurve(u, y1, y2)
            val d = sampleDerivative(u, x1, x2)
            if (abs(d) < 1e-5f) return sampleCurve(u, y1, y2)
            u = (u - x / d).coerceIn(0f, 1f)
        }
        return sampleCurve(u, y1, y2)
    }

    private fun sampleCurve(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }

    private fun sampleDerivative(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * p1 + 6f * inv * u * (p2 - p1) + 3f * u * u * (1f - p2)
    }

    companion object {
        val LINEAR = BezierEasing(0f, 0f, 1f, 1f)
        val EXPRESSIVE = BezierEasing(0.38f, 1.21f, 0.22f, 1.0f)
        val EMPHASIZED = BezierEasing(0.2f, 0f, 0f, 1f)
    }
}

@Serializable
enum class AnimatableProperty {
    SCALE,
    POS_X,
    POS_Y,
    ROTATION,
    OPACITY,
    VOLUME,
    EXPOSURE,
    CONTRAST,
    SATURATION
}

@Serializable
data class Keyframe(
    val timeOffsetMs: Long,
    val value: Float,
    val easing: BezierEasing = BezierEasing.EMPHASIZED
)

@Serializable
data class KeyframeTrack(
    val property: AnimatableProperty,
    val keyframes: List<Keyframe> = emptyList()
) {
    fun evaluate(timeOffsetMs: Long, defaultValue: Float): Float {
        if (keyframes.isEmpty()) return defaultValue
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        if (timeOffsetMs <= sorted.first().timeOffsetMs) return sorted.first().value
        if (timeOffsetMs >= sorted.last().timeOffsetMs) return sorted.last().value
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (timeOffsetMs in a.timeOffsetMs..b.timeOffsetMs) {
                val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L)
                val fraction = (timeOffsetMs - a.timeOffsetMs).toFloat() / span.toFloat()
                val eased = a.easing.evaluate(fraction)
                return a.value + (b.value - a.value) * eased
            }
        }
        return defaultValue
    }
}

@Serializable
enum class VideoScaleMode {
    FIT,
    FILL
}

@Serializable
data class ClipTransform(
    val scale: Float = 1f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val scaleMode: VideoScaleMode = VideoScaleMode.FIT
) {
    val isIdentity: Boolean
        get() = scale == 1f && translationX == 0f && translationY == 0f && rotationDegrees == 0f && opacity == 1f
}

@Serializable
data class ClipColorGrade(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val temperature: Float = 0f,
    val vignette: Float = 0f
) {
    val isNeutral: Boolean
        get() = exposure == 0f && contrast == 0f && saturation == 0f && temperature == 0f && vignette == 0f
}

@Serializable
enum class FadeCurve {
    SMOOTH,
    LINEAR,
    EXPONENTIAL;

    fun evaluate(fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> t
            SMOOTH -> t * t * (3f - 2f * t)
            EXPONENTIAL -> t * t * t
        }
    }
}

@Serializable
enum class AudioEqPreset(
    val bassDb: Float,
    val midDb: Float,
    val trebleDb: Float
) {
    FLAT(0f, 0f, 0f),
    BASS_BOOST(8f, -1f, 2f),
    VOICE_CLARITY(-4f, 6f, 4f),
    LO_FI(3f, -2f, -9f),
    RADIO(-10f, 7f, -6f),
    CINEMA(5f, 1f, 4f)
}

@Serializable
data class ClipAudioConfig(
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val fadeCurve: FadeCurve = FadeCurve.SMOOTH,
    val pitchSemitones: Float = 0f,
    val bassDb: Float = 0f,
    val midDb: Float = 0f,
    val trebleDb: Float = 0f,
    val pan: Float = 0f,
    val eqPreset: AudioEqPreset = AudioEqPreset.FLAT,
    val beatMarkersMs: List<Long> = emptyList()
) {
    val pitchFactor: Float
        get() = Math.pow(2.0, (pitchSemitones.coerceIn(-12f, 12f) / 12.0)).toFloat()

    val hasDspActive: Boolean
        get() = kotlin.math.abs(bassDb) > 0.1f ||
            kotlin.math.abs(midDb) > 0.1f ||
            kotlin.math.abs(trebleDb) > 0.1f ||
            kotlin.math.abs(pan) > 0.01f

    fun evaluateFadeEnvelope(localTimelineMs: Long, clipTimelineDurationMs: Long): Float {
        if (clipTimelineDurationMs <= 0L) return 1f
        val safeFadeIn = fadeInMs.coerceIn(0L, clipTimelineDurationMs)
        val safeFadeOut = fadeOutMs.coerceIn(0L, clipTimelineDurationMs)
        var gain = 1f
        if (safeFadeIn > 0L && localTimelineMs < safeFadeIn) {
            val f = localTimelineMs.toFloat() / safeFadeIn.toFloat()
            gain *= fadeCurve.evaluate(f)
        }
        val remaining = clipTimelineDurationMs - localTimelineMs
        if (safeFadeOut > 0L && remaining < safeFadeOut) {
            val f = remaining.toFloat() / safeFadeOut.toFloat()
            gain *= fadeCurve.evaluate(f)
        }
        return gain.coerceIn(0f, 1f)
    }
}

@Serializable
data class Clip(
    val id: String,
    val mediaUri: String,
    val displayName: String,
    val kind: MediaKind,
    val startPositionMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long,
    val sourceDurationMs: Long,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val transform: ClipTransform = ClipTransform(),
    val colorGrade: ClipColorGrade = ClipColorGrade(),
    val audioConfig: ClipAudioConfig = ClipAudioConfig(),
    val keyframes: List<KeyframeTrack> = emptyList(),
    val width: Int = 1920,
    val height: Int = 1080
) {
    val sourceSpanMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val timelineDurationMs: Long
        get() = (sourceSpanMs / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(100L)

    val endPositionMs: Long
        get() = startPositionMs + timelineDurationMs
}

@Serializable
data class Track(
    val id: String,
    val name: String,
    val type: TrackType,
    val isMuted: Boolean = false,
    val isLocked: Boolean = false,
    val isVisible: Boolean = true,
    val accentColorArgb: Long = 0xFF6750A4,
    val clips: List<Clip> = emptyList()
)

@Serializable
enum class ExportCodec(val label: String, val mimeType: String) {
    H264("H.264 (AVC)", "video/avc"),
    HEVC("H.265 (HEVC)", "video/hevc")
}

@Serializable
enum class ExportResolution(val shortEdgePx: Int, val label: String) {
    HD_720P(720, "720p HD"),
    FHD_1080P(1080, "1080p Full HD"),
    UHD_4K(2160, "4K Ultra HD")
}

@Serializable
data class ExportSettings(
    val codec: ExportCodec = ExportCodec.H264,
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val frameRate: Int = 30,
    val bitrateMbps: Int = 16,
    val audioBitrateKbps: Int = 192,
    val preferHardware: Boolean = true
) {
    fun estimateSizeMb(durationMs: Long): Float {
        val seconds = (durationMs / 1000f).coerceAtLeast(1f)
        val totalBitsPerSec = bitrateMbps * 1_000_000f + audioBitrateKbps * 1_000f
        return (totalBitsPerSec * seconds) / (8f * 1024f * 1024f)
    }
}

@Serializable
data class CalyProject(
    val id: String,
    val name: String,
    val schemaVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val aspectRatio: AspectRatio = AspectRatio.PORTRAIT_9_16,
    val frameRate: Int = 30,
    val rippleModeEnabled: Boolean = false,
    val snappingEnabled: Boolean = true,
    val tracks: List<Track> = defaultTracks(),
    val exportSettings: ExportSettings = ExportSettings()
) {
    val totalDurationMs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.endPositionMs } ?: 0L

    val clipCount: Int
        get() = tracks.sumOf { it.clips.size }

    companion object {
        fun defaultTracks(): List<Track> = listOf(
            Track(
                id = "track_video_main",
                name = "Video 1",
                type = TrackType.VIDEO,
                accentColorArgb = 0xFF7C4DFF
            ),
            Track(
                id = "track_overlay_1",
                name = "Overlay 1",
                type = TrackType.OVERLAY,
                accentColorArgb = 0xFF00BFA5
            ),
            Track(
                id = "track_audio_1",
                name = "Audio 1",
                type = TrackType.AUDIO,
                accentColorArgb = 0xFFFF6D00
            )
        )
    }
}
