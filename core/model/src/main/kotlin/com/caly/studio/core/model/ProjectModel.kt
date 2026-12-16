package com.caly.studio.core.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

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
        val alignedShort = (shortEdgePx / 2) * 2
        return if (widthRatio <= heightRatio) {
            val w = alignedShort
            val h = ((alignedShort.toFloat() * heightRatio / widthRatio).toInt() / 2) * 2
            w to h
        } else {
            val h = alignedShort
            val w = ((alignedShort.toFloat() * widthRatio / heightRatio).toInt() / 2) * 2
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
    TEXT,
    AUDIO,
    ADJUSTMENT
}

@Serializable
enum class MediaKind {
    VIDEO,
    IMAGE,
    AUDIO,
    TEXT
}

@Serializable
data class BezierEasing(
    val x1: Float = 0.2f,
    val y1: Float = 0.0f,
    val x2: Float = 0.0f,
    val y2: Float = 1.0f
) {
    val isHold: Boolean
        get() = x1 < 0f

    fun evaluate(fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        if (isHold) return 0f
        val cx1 = x1.coerceIn(0f, 1f)
        val cx2 = x2.coerceIn(0f, 1f)
        var u = t
        repeat(8) {
            val x = sampleCurve(u, cx1, cx2) - t
            if (abs(x) < 1e-4f) return sampleCurve(u, y1, y2)
            val d = sampleDerivative(u, cx1, cx2)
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
        val EASE_OUT = BezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
        val EASE_IN = BezierEasing(0.70f, 0.0f, 0.84f, 0.0f)
        val EASE_IN_OUT = BezierEasing(0.45f, 0.0f, 0.55f, 1.0f)
        val SNAPPY = BezierEasing(0.20f, 0.0f, 0.0f, 1.0f)
        val OVERSHOOT = BezierEasing(0.34f, 1.45f, 0.44f, 1.0f)
        val HOLD = BezierEasing(-1f, 0f, 0f, 0f)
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
    SATURATION,
    TEMPERATURE,
    VIGNETTE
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
enum class VoiceEnhanceModel(
    val label: String,
    val sizeMb: Float,
    val minRecommendedRamMb: Long
) {
    STUDIO_FAST("Voz Clara", 1.43f, 2048L),
    ULTRA_48K("Voz de Estúdio", 94.3f, 6144L)
}

@Serializable
enum class VoiceEnhancePreset(val label: String) {
    PODCAST_STUDIO("Podcast"),
    NATURAL_VOICE("Natural"),
    EXTREME_CLEAN("Anti-Ruído"),
    GAMEPLAY_MIC("Gameplay")
}

@Serializable
enum class ImageEnhanceModel(
    val label: String,
    val sizeMb: Float,
    val minRecommendedRamMb: Long
) {
    FAST_V3("Nitidez Rápida", 4.6f, 2048L),
    ULTRA_PLKSR("Detalhe Real", 28.3f, 4096L),
    ANIME_ART_6B("Logos & Arte", 17.1f, 3072L)
}

@Serializable
enum class ImageEnhancePreset(val label: String) {
    NATURAL("Natural"),
    CRISP("Super Nítido"),
    PORTRAIT("Retrato"),
    GRAPHIC("Arte & Logo")
}

@Serializable
enum class ImageScaleFactor(val label: String, val multiplier: Int) {
    X2("2x", 2),
    X4("4x", 4)
}

@Serializable
data class ClipImageConfig(
    val enhanceEnabled: Boolean = false,
    val enhanceModel: ImageEnhanceModel = ImageEnhanceModel.FAST_V3,
    val enhancePreset: ImageEnhancePreset = ImageEnhancePreset.NATURAL,
    val scaleFactor: ImageScaleFactor = ImageScaleFactor.X2,
    val enhanceStrength: Float = 0.88f,
    val bypassCompare: Boolean = false,
    val enhancedImagePath: String? = null,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0
)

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
    val beatMarkersMs: List<Long> = emptyList(),
    val voiceEnhanceEnabled: Boolean = false,
    val voiceEnhanceModel: VoiceEnhanceModel = VoiceEnhanceModel.STUDIO_FAST,
    val voiceEnhancePreset: VoiceEnhancePreset = VoiceEnhancePreset.PODCAST_STUDIO,
    val voiceEnhanceStrength: Float = 0.88f,
    val voiceEnhanceBypassCompare: Boolean = false,
    val enhancedAudioPath: String? = null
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
    val imageConfig: ClipImageConfig = ClipImageConfig(),
    val textConfig: ClipTextConfig? = null,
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

    val hasAnyKeyframes: Boolean
        get() = keyframes.any { it.keyframes.isNotEmpty() }

    val hasTransformKeyframes: Boolean
        get() = keyframes.any {
            it.keyframes.isNotEmpty() && (
                it.property == AnimatableProperty.SCALE ||
                    it.property == AnimatableProperty.POS_X ||
                    it.property == AnimatableProperty.POS_Y ||
                    it.property == AnimatableProperty.ROTATION ||
                    it.property == AnimatableProperty.OPACITY
                )
        }

    val hasColorKeyframes: Boolean
        get() = keyframes.any {
            it.keyframes.isNotEmpty() && (
                it.property == AnimatableProperty.EXPOSURE ||
                    it.property == AnimatableProperty.CONTRAST ||
                    it.property == AnimatableProperty.SATURATION ||
                    it.property == AnimatableProperty.TEMPERATURE ||
                    it.property == AnimatableProperty.VIGNETTE
                )
        }

    val hasVolumeKeyframes: Boolean
        get() = keyframes.any { it.property == AnimatableProperty.VOLUME && it.keyframes.isNotEmpty() }

    fun basePropertyValue(property: AnimatableProperty): Float = when (property) {
        AnimatableProperty.SCALE -> transform.scale
        AnimatableProperty.POS_X -> transform.translationX
        AnimatableProperty.POS_Y -> transform.translationY
        AnimatableProperty.ROTATION -> transform.rotationDegrees
        AnimatableProperty.OPACITY -> transform.opacity
        AnimatableProperty.VOLUME -> volume
        AnimatableProperty.EXPOSURE -> colorGrade.exposure
        AnimatableProperty.CONTRAST -> colorGrade.contrast
        AnimatableProperty.SATURATION -> colorGrade.saturation
        AnimatableProperty.TEMPERATURE -> colorGrade.temperature
        AnimatableProperty.VIGNETTE -> colorGrade.vignette
    }

    fun evaluatePropertyAt(property: AnimatableProperty, localTimelineMs: Long): Float {
        val base = basePropertyValue(property)
        val track = keyframes.firstOrNull { it.property == property } ?: return base
        return track.evaluate(localTimelineMs, base)
    }

    fun evaluateTransformAt(localTimelineMs: Long): ClipTransform {
        if (!hasTransformKeyframes) return transform
        return transform.copy(
            scale = evaluatePropertyAt(AnimatableProperty.SCALE, localTimelineMs).coerceIn(0.15f, 4f),
            translationX = evaluatePropertyAt(AnimatableProperty.POS_X, localTimelineMs).coerceIn(-1.5f, 1.5f),
            translationY = evaluatePropertyAt(AnimatableProperty.POS_Y, localTimelineMs).coerceIn(-1.5f, 1.5f),
            rotationDegrees = evaluatePropertyAt(AnimatableProperty.ROTATION, localTimelineMs),
            opacity = evaluatePropertyAt(AnimatableProperty.OPACITY, localTimelineMs).coerceIn(0f, 1f)
        )
    }

    fun evaluateColorGradeAt(localTimelineMs: Long): ClipColorGrade {
        if (!hasColorKeyframes) return colorGrade
        return colorGrade.copy(
            exposure = evaluatePropertyAt(AnimatableProperty.EXPOSURE, localTimelineMs).coerceIn(-1f, 1f),
            contrast = evaluatePropertyAt(AnimatableProperty.CONTRAST, localTimelineMs).coerceIn(-1f, 1f),
            saturation = evaluatePropertyAt(AnimatableProperty.SATURATION, localTimelineMs).coerceIn(-1f, 1f),
            temperature = evaluatePropertyAt(AnimatableProperty.TEMPERATURE, localTimelineMs).coerceIn(-1f, 1f),
            vignette = evaluatePropertyAt(AnimatableProperty.VIGNETTE, localTimelineMs).coerceIn(0f, 1f)
        )
    }

    fun evaluateVolumeAt(localTimelineMs: Long): Float {
        if (!hasVolumeKeyframes) return volume
        return evaluatePropertyAt(AnimatableProperty.VOLUME, localTimelineMs).coerceIn(0f, 2f)
    }

    fun allKeyframeTimestampsMs(properties: Set<AnimatableProperty>? = null): List<Long> {
        val raw = keyframes
            .asSequence()
            .filter { properties == null || it.property in properties }
            .flatMap { it.keyframes.asSequence() }
            .map { it.timeOffsetMs }
            .sorted()
            .toList()
        if (raw.isEmpty()) return emptyList()
        val merged = mutableListOf(raw.first())
        for (i in 1 until raw.size) {
            if (raw[i] - merged.last() > 35L) {
                merged += raw[i]
            }
        }
        return merged
    }

    fun hasKeyframeAt(
        localTimelineMs: Long,
        toleranceMs: Long = 55L,
        properties: Set<AnimatableProperty>? = null
    ): Boolean = keyframes.any { track ->
        (properties == null || track.property in properties) &&
            track.keyframes.any { abs(it.timeOffsetMs - localTimelineMs) <= toleranceMs }
    }

    fun activeSegmentEasingAt(
        localTimelineMs: Long,
        properties: Set<AnimatableProperty>? = null
    ): BezierEasing {
        val matchingTracks = keyframes.filter {
            (properties == null || it.property in properties) && it.keyframes.isNotEmpty()
        }
        for (track in matchingTracks) {
            val sorted = track.keyframes.sortedBy { it.timeOffsetMs }
            val exact = sorted.firstOrNull { abs(it.timeOffsetMs - localTimelineMs) <= 55L }
            if (exact != null) return exact.easing
            val prev = sorted.lastOrNull { it.timeOffsetMs <= localTimelineMs }
            if (prev != null) return prev.easing
            return sorted.first().easing
        }
        return BezierEasing.EASE_IN_OUT
    }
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
    val bitrateMbps: Int = 12,
    val audioBitrateKbps: Int = 192,
    val preferHardware: Boolean = true
) {
    fun recommendedBitrateMbps(
        tierMultiplier: Float = 1.0f,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9
    ): Int {
        val (outW, outH) = aspectRatio.resolveDimensions(resolution.shortEdgePx)
        val pixels = outW.toDouble() * outH.toDouble()
        val ref1080Pixels = 1920.0 * 1080.0
        val pixelFactor = Math.pow((pixels / ref1080Pixels).coerceAtLeast(0.15), 0.72).toFloat()
        val fpsFactor = when {
            frameRate >= 55 -> 1.48f
            frameRate <= 25 -> 0.85f
            else -> 1.00f
        }
        val codecFactor = when (codec) {
            ExportCodec.H264 -> 1.00f
            ExportCodec.HEVC -> 0.72f
        }
        val raw = 12.0f * pixelFactor * fpsFactor * codecFactor * tierMultiplier
        return raw.roundToInt().coerceIn(2, 80)
    }

    fun tierBitrates(aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9): List<Int> = listOf(
        recommendedBitrateMbps(0.58f, aspectRatio),
        recommendedBitrateMbps(1.00f, aspectRatio),
        recommendedBitrateMbps(1.55f, aspectRatio),
        recommendedBitrateMbps(2.25f, aspectRatio)
    )

    fun sliderRange(aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9): ClosedFloatingPointRange<Float> {
        val minVal = recommendedBitrateMbps(0.32f, aspectRatio).coerceAtLeast(2).toFloat()
        val maxVal = recommendedBitrateMbps(2.75f, aspectRatio).coerceIn(16, 80).toFloat()
        return minVal..maxVal.coerceAtLeast(minVal + 6f)
    }

    fun withAdaptedBitrate(
        resolution: ExportResolution = this.resolution,
        frameRate: Int = this.frameRate,
        codec: ExportCodec = this.codec,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9
    ): ExportSettings {
        val prevStandard = recommendedBitrateMbps(1.0f, aspectRatio).coerceAtLeast(2).toFloat()
        val qualityRatio = (this.bitrateMbps / prevStandard).coerceIn(0.35f, 2.60f)
        val updated = copy(resolution = resolution, frameRate = frameRate, codec = codec)
        val nextBitrate = updated.recommendedBitrateMbps(qualityRatio, aspectRatio)
        return updated.copy(bitrateMbps = nextBitrate)
    }

    fun estimateSizeMb(
        durationMs: Long,
        hasAudio: Boolean = true,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9
    ): Float {
        val seconds = (durationMs / 1000.0).coerceAtLeast(0.5)
        val vbrEfficiency = when (codec) {
            ExportCodec.H264 -> 0.965
            ExportCodec.HEVC -> 0.945
        }
        val videoBps = bitrateMbps * 1_000_000.0 * vbrEfficiency
        val audioBps = if (hasAudio) audioBitrateKbps * 1_000.0 else 0.0
        val payloadBytes = ((videoBps + audioBps) * seconds) / 8.0
        val muxOverheadBytes = payloadBytes * 0.012 + 49_152.0
        return ((payloadBytes + muxOverheadBytes) / (1024.0 * 1024.0)).toFloat()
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
