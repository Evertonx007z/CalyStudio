package com.caly.studio.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TextFontStyle(val label: String) {
    MODERN_SANS("Modern"),
    BOLD_DISPLAY("Impacto"),
    CONDENSED_IMPACT("Condensada"),
    CINEMA_SERIF("Cinema"),
    MONO_TECH("Tech Mono"),
    ROUNDED_CLEAN("Clean"),
    EDITORIAL_ITALIC("Editorial"),
    HAND_MARKER("Studio")
}

@Serializable
enum class TextAlignment {
    LEFT,
    CENTER,
    RIGHT
}

@Serializable
enum class TextAnimationType(val label: String) {
    NONE("Nenhuma"),
    FADE_BLUR("Cinema Blur"),
    MASK_SLIDE_UP("Máscara Sobe"),
    MASK_SLIDE_DOWN("Máscara Desce"),
    KINETIC_CHAR_UP("Cascata Letras"),
    KINETIC_WORD_POP("Pop Palavras"),
    TRACKING_EXPAND("Cinema Tracking"),
    ELASTIC_POP("Pop Elástico"),
    GLITCH_RGB("Glitch RGB"),
    TYPEWRITER("Digitação"),
    ROTATE_3D_FLIP("Flip 3D"),
    WHIP_ZOOM("Zoom Impacto"),
    SLIDE_LEFT("Deslize Rápido"),
    DECODE_SCRAMBLE("Decodificar")
}

@Serializable
enum class TextLoopAnimation(val label: String) {
    NONE("Nenhum"),
    FLOAT("Flutuar"),
    PULSE("Pulsar"),
    WAVE_CHARS("Onda Letras"),
    NEON_FLICKER("Neon Elétrico"),
    GLITCH_PULSE("Glitch Pulso"),
    WIGGLE("Wiggle AE"),
    RAINBOW_SHIFT("Prisma RGB")
}

@Serializable
enum class TextStylePreset(val label: String) {
    CINEMA("Cinema"),
    NEON_CYBER("Neon Cyber"),
    VIRAL_BOLD("Viral Bold"),
    EDITORIAL("Editorial"),
    FIRE_GRADIENT("Fogo"),
    CLEAN_CAPTION("Legenda"),
    GLITCH_TECH("Glitch Tech"),
    LUXURY_SERIF("Luxo Serif"),
    IMPACT_3D("Impacto 3D"),
    WAVE_ARC("Onda Arco")
}

@Serializable
data class ClipTextConfig(
    val text: String = "Seu texto",
    val fontStyle: TextFontStyle = TextFontStyle.BOLD_DISPLAY,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val fontSizeSp: Float = 54f,
    val fontWeight: Int = 800,
    val italic: Boolean = false,
    val allCaps: Boolean = false,
    val letterSpacingEm: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.15f,
    val alignment: TextAlignment = TextAlignment.CENTER,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val useGradient: Boolean = false,
    val gradientEndColorArgb: Long = 0xFF00E5FFL,
    val gradientAngleDeg: Float = 25f,
    val strokeWidthDp: Float = 0f,
    val strokeColorArgb: Long = 0xFF000000L,
    val shadowEnabled: Boolean = true,
    val shadowColorArgb: Long = 0xCC000000L,
    val shadowBlurDp: Float = 10f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 4f,
    val glowEnabled: Boolean = false,
    val glowColorArgb: Long = 0xFF00E5FFL,
    val glowRadiusDp: Float = 18f,
    val glowIntensity: Float = 1.0f,
    val bgEnabled: Boolean = false,
    val bgColorArgb: Long = 0xFF0E1117L,
    val bgAlpha: Float = 0.72f,
    val bgCornerRadiusDp: Float = 14f,
    val bgPaddingH: Float = 18f,
    val bgPaddingV: Float = 10f,
    val curveDegrees: Float = 0f,
    val inAnimation: TextAnimationType = TextAnimationType.MASK_SLIDE_UP,
    val inDurationMs: Long = 650L,
    val outAnimation: TextAnimationType = TextAnimationType.FADE_BLUR,
    val outDurationMs: Long = 450L,
    val loopAnimation: TextLoopAnimation = TextLoopAnimation.NONE,
    val loopSpeed: Float = 1.0f,
    val loopIntensity: Float = 1.0f
) {
    val resolvedDisplayText: String
        get() = if (allCaps) text.uppercase() else text

    fun withPreset(preset: TextStylePreset): ClipTextConfig {
        val base = copy(
            useGradient = false,
            strokeWidthDp = 0f,
            shadowEnabled = false,
            glowEnabled = false,
            bgEnabled = false,
            curveDegrees = 0f,
            italic = false,
            allCaps = false,
            letterSpacingEm = 0.02f,
            lineHeightMultiplier = 1.15f,
            loopAnimation = TextLoopAnimation.NONE,
            loopSpeed = 1.0f,
            loopIntensity = 1.0f
        )
        return when (preset) {
            TextStylePreset.CINEMA -> base.copy(
                fontStyle = TextFontStyle.MODERN_SANS,
                fontWeight = 500,
                allCaps = true,
                letterSpacingEm = 0.28f,
                fontSizeSp = 44f,
                textColorArgb = 0xFFF5F7FAL,
                shadowEnabled = true,
                shadowColorArgb = 0xB8000000L,
                shadowBlurDp = 16f,
                shadowOffsetY = 4f,
                inAnimation = TextAnimationType.TRACKING_EXPAND,
                inDurationMs = 900L,
                outAnimation = TextAnimationType.FADE_BLUR,
                outDurationMs = 600L
            )
            TextStylePreset.NEON_CYBER -> base.copy(
                fontStyle = TextFontStyle.BOLD_DISPLAY,
                fontWeight = 800,
                allCaps = true,
                letterSpacingEm = 0.08f,
                fontSizeSp = 56f,
                textColorArgb = 0xFF00F0FFL,
                useGradient = true,
                gradientEndColorArgb = 0xFFFF2EE6L,
                gradientAngleDeg = 18f,
                strokeWidthDp = 1.5f,
                strokeColorArgb = 0xFFFFFFFFL,
                glowEnabled = true,
                glowColorArgb = 0xFF00E5FFL,
                glowRadiusDp = 24f,
                glowIntensity = 1.35f,
                inAnimation = TextAnimationType.GLITCH_RGB,
                inDurationMs = 550L,
                outAnimation = TextAnimationType.GLITCH_RGB,
                outDurationMs = 420L,
                loopAnimation = TextLoopAnimation.NEON_FLICKER,
                loopSpeed = 1.1f
            )
            TextStylePreset.VIRAL_BOLD -> base.copy(
                fontStyle = TextFontStyle.CONDENSED_IMPACT,
                fontWeight = 900,
                allCaps = true,
                letterSpacingEm = 0.03f,
                fontSizeSp = 64f,
                textColorArgb = 0xFFFFFFFFL,
                strokeWidthDp = 4.5f,
                strokeColorArgb = 0xFF080A0FL,
                shadowEnabled = true,
                shadowColorArgb = 0xEE000000L,
                shadowBlurDp = 4f,
                shadowOffsetX = 0f,
                shadowOffsetY = 6f,
                inAnimation = TextAnimationType.KINETIC_WORD_POP,
                inDurationMs = 700L,
                outAnimation = TextAnimationType.ELASTIC_POP,
                outDurationMs = 360L
            )
            TextStylePreset.EDITORIAL -> base.copy(
                fontStyle = TextFontStyle.EDITORIAL_ITALIC,
                fontWeight = 700,
                italic = true,
                letterSpacingEm = 0.01f,
                fontSizeSp = 54f,
                textColorArgb = 0xFFFFFFFFL,
                shadowEnabled = true,
                shadowColorArgb = 0x99000000L,
                shadowBlurDp = 14f,
                shadowOffsetY = 4f,
                inAnimation = TextAnimationType.MASK_SLIDE_UP,
                inDurationMs = 720L,
                outAnimation = TextAnimationType.MASK_SLIDE_DOWN,
                outDurationMs = 520L
            )
            TextStylePreset.FIRE_GRADIENT -> base.copy(
                fontStyle = TextFontStyle.BOLD_DISPLAY,
                fontWeight = 900,
                allCaps = true,
                letterSpacingEm = 0.04f,
                fontSizeSp = 58f,
                textColorArgb = 0xFFFFD600L,
                useGradient = true,
                gradientEndColorArgb = 0xFFFF3D5AL,
                gradientAngleDeg = 90f,
                strokeWidthDp = 2.0f,
                strokeColorArgb = 0xFF2B070BL,
                glowEnabled = true,
                glowColorArgb = 0xFFFF6D00L,
                glowRadiusDp = 20f,
                glowIntensity = 1.15f,
                inAnimation = TextAnimationType.ELASTIC_POP,
                inDurationMs = 620L,
                outAnimation = TextAnimationType.FADE_BLUR,
                outDurationMs = 420L,
                loopAnimation = TextLoopAnimation.PULSE,
                loopSpeed = 1.0f,
                loopIntensity = 0.8f
            )
            TextStylePreset.CLEAN_CAPTION -> base.copy(
                fontStyle = TextFontStyle.ROUNDED_CLEAN,
                fontWeight = 700,
                fontSizeSp = 38f,
                textColorArgb = 0xFFFFFFFFL,
                bgEnabled = true,
                bgColorArgb = 0xFF0D1017L,
                bgAlpha = 0.78f,
                bgCornerRadiusDp = 14f,
                bgPaddingH = 20f,
                bgPaddingV = 10f,
                inAnimation = TextAnimationType.FADE_BLUR,
                inDurationMs = 380L,
                outAnimation = TextAnimationType.FADE_BLUR,
                outDurationMs = 320L
            )
            TextStylePreset.GLITCH_TECH -> base.copy(
                fontStyle = TextFontStyle.MONO_TECH,
                fontWeight = 700,
                allCaps = true,
                letterSpacingEm = 0.12f,
                fontSizeSp = 46f,
                textColorArgb = 0xFF69F0AEL,
                glowEnabled = true,
                glowColorArgb = 0xFF00E676L,
                glowRadiusDp = 16f,
                glowIntensity = 1.0f,
                bgEnabled = true,
                bgColorArgb = 0xFF07130EL,
                bgAlpha = 0.72f,
                bgCornerRadiusDp = 8f,
                bgPaddingH = 18f,
                bgPaddingV = 9f,
                inAnimation = TextAnimationType.DECODE_SCRAMBLE,
                inDurationMs = 950L,
                outAnimation = TextAnimationType.GLITCH_RGB,
                outDurationMs = 380L,
                loopAnimation = TextLoopAnimation.GLITCH_PULSE,
                loopSpeed = 1.0f
            )
            TextStylePreset.LUXURY_SERIF -> base.copy(
                fontStyle = TextFontStyle.CINEMA_SERIF,
                fontWeight = 400,
                letterSpacingEm = 0.14f,
                fontSizeSp = 50f,
                textColorArgb = 0xFFF7E7CEL,
                shadowEnabled = true,
                shadowColorArgb = 0xAA000000L,
                shadowBlurDp = 14f,
                shadowOffsetY = 3f,
                inAnimation = TextAnimationType.FADE_BLUR,
                inDurationMs = 850L,
                outAnimation = TextAnimationType.FADE_BLUR,
                outDurationMs = 600L,
                loopAnimation = TextLoopAnimation.FLOAT,
                loopSpeed = 0.8f,
                loopIntensity = 0.65f
            )
            TextStylePreset.IMPACT_3D -> base.copy(
                fontStyle = TextFontStyle.CONDENSED_IMPACT,
                fontWeight = 900,
                allCaps = true,
                letterSpacingEm = 0.05f,
                fontSizeSp = 66f,
                textColorArgb = 0xFFFFEA00L,
                strokeWidthDp = 3.5f,
                strokeColorArgb = 0xFF141008L,
                shadowEnabled = true,
                shadowColorArgb = 0xFF000000L,
                shadowBlurDp = 2f,
                shadowOffsetX = 6f,
                shadowOffsetY = 8f,
                inAnimation = TextAnimationType.WHIP_ZOOM,
                inDurationMs = 520L,
                outAnimation = TextAnimationType.SLIDE_LEFT,
                outDurationMs = 380L
            )
            TextStylePreset.WAVE_ARC -> base.copy(
                fontStyle = TextFontStyle.ROUNDED_CLEAN,
                fontWeight = 800,
                fontSizeSp = 52f,
                textColorArgb = 0xFF7C4DFFL,
                useGradient = true,
                gradientEndColorArgb = 0xFF00E5FFL,
                gradientAngleDeg = 0f,
                strokeWidthDp = 2.5f,
                strokeColorArgb = 0xFFFFFFFFL,
                curveDegrees = 42f,
                inAnimation = TextAnimationType.KINETIC_CHAR_UP,
                inDurationMs = 820L,
                outAnimation = TextAnimationType.FADE_BLUR,
                outDurationMs = 450L,
                loopAnimation = TextLoopAnimation.WAVE_CHARS,
                loopSpeed = 1.15f,
                loopIntensity = 0.9f
            )
        }
    }
}
