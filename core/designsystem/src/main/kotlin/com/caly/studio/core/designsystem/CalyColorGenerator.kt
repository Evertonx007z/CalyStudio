package com.caly.studio.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class SeedColorPreset(
    val nameKey: String,
    val argb: Long
)

object CalyColorGenerator {
    val presets: List<SeedColorPreset> = listOf(
        SeedColorPreset("violet", 0xFF7C4DFFL),
        SeedColorPreset("coral", 0xFFFF5252L),
        SeedColorPreset("mint", 0xFF00C896L),
        SeedColorPreset("cobalt", 0xFF2979FFL),
        SeedColorPreset("amber", 0xFFFF9100L),
        SeedColorPreset("rose", 0xFFF50057L),
        SeedColorPreset("cyan", 0xFF00B8D4L),
        SeedColorPreset("lime", 0xFF9EE400L)
    )

    fun fromSeed(seedArgb: Long, dark: Boolean, amoledBlack: Boolean): ColorScheme {
        val seed = Color(seedArgb)
        val (h, s, _) = rgbToHsl(seed)
        val chroma = s.coerceIn(0.45f, 0.92f)
        val secondaryHue = (h + 28f) % 360f
        val tertiaryHue = (h + 150f) % 360f

        return if (dark) {
            val baseDark = darkColorScheme(
                primary = hslToColor(h, (chroma * 0.95f).coerceIn(0.45f, 0.95f), 0.78f),
                onPrimary = hslToColor(h, chroma, 0.14f),
                primaryContainer = hslToColor(h, (chroma * 0.78f).coerceIn(0.35f, 0.85f), 0.28f),
                onPrimaryContainer = hslToColor(h, chroma, 0.93f),
                secondary = hslToColor(secondaryHue, (chroma * 0.55f).coerceIn(0.25f, 0.65f), 0.76f),
                onSecondary = hslToColor(secondaryHue, 0.45f, 0.16f),
                secondaryContainer = hslToColor(secondaryHue, 0.38f, 0.24f),
                onSecondaryContainer = hslToColor(secondaryHue, 0.55f, 0.91f),
                tertiary = hslToColor(tertiaryHue, (chroma * 0.72f).coerceIn(0.35f, 0.8f), 0.76f),
                onTertiary = hslToColor(tertiaryHue, 0.50f, 0.14f),
                tertiaryContainer = hslToColor(tertiaryHue, 0.48f, 0.24f),
                onTertiaryContainer = hslToColor(tertiaryHue, 0.75f, 0.92f),
                background = hslToColor(h, 0.14f, 0.07f),
                onBackground = hslToColor(h, 0.10f, 0.93f),
                surface = hslToColor(h, 0.14f, 0.08f),
                onSurface = hslToColor(h, 0.10f, 0.93f),
                surfaceVariant = hslToColor(h, 0.16f, 0.18f),
                onSurfaceVariant = hslToColor(h, 0.14f, 0.75f),
                surfaceContainerLowest = hslToColor(h, 0.16f, 0.05f),
                surfaceContainerLow = hslToColor(h, 0.15f, 0.10f),
                surfaceContainer = hslToColor(h, 0.15f, 0.13f),
                surfaceContainerHigh = hslToColor(h, 0.16f, 0.17f),
                surfaceContainerHighest = hslToColor(h, 0.18f, 0.22f),
                outline = hslToColor(h, 0.14f, 0.48f),
                outlineVariant = hslToColor(h, 0.16f, 0.24f),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6)
            )
            if (amoledBlack) applyAmoledOverlay(baseDark, h) else baseDark
        } else {
            lightColorScheme(
                primary = hslToColor(h, chroma, 0.42f),
                onPrimary = Color.White,
                primaryContainer = hslToColor(h, (chroma * 0.85f).coerceIn(0.35f, 0.9f), 0.90f),
                onPrimaryContainer = hslToColor(h, chroma, 0.16f),
                secondary = hslToColor(secondaryHue, 0.42f, 0.40f),
                onSecondary = Color.White,
                secondaryContainer = hslToColor(secondaryHue, 0.50f, 0.90f),
                onSecondaryContainer = hslToColor(secondaryHue, 0.45f, 0.16f),
                tertiary = hslToColor(tertiaryHue, 0.58f, 0.38f),
                onTertiary = Color.White,
                tertiaryContainer = hslToColor(tertiaryHue, 0.62f, 0.90f),
                onTertiaryContainer = hslToColor(tertiaryHue, 0.55f, 0.15f),
                background = hslToColor(h, 0.18f, 0.98f),
                onBackground = hslToColor(h, 0.14f, 0.10f),
                surface = hslToColor(h, 0.18f, 0.98f),
                onSurface = hslToColor(h, 0.14f, 0.10f),
                surfaceVariant = hslToColor(h, 0.18f, 0.90f),
                onSurfaceVariant = hslToColor(h, 0.14f, 0.32f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = hslToColor(h, 0.18f, 0.95f),
                surfaceContainer = hslToColor(h, 0.18f, 0.93f),
                surfaceContainerHigh = hslToColor(h, 0.20f, 0.90f),
                surfaceContainerHighest = hslToColor(h, 0.22f, 0.87f),
                outline = hslToColor(h, 0.14f, 0.48f),
                outlineVariant = hslToColor(h, 0.16f, 0.80f),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002)
            )
        }
    }

    fun applyAmoledOverlay(scheme: ColorScheme, accentHue: Float = 260f): ColorScheme =
        scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = hslToColor(accentHue, 0.14f, 0.055f),
            surfaceContainer = hslToColor(accentHue, 0.16f, 0.085f),
            surfaceContainerHigh = hslToColor(accentHue, 0.18f, 0.125f),
            surfaceContainerHighest = hslToColor(accentHue, 0.20f, 0.17f),
            outlineVariant = hslToColor(accentHue, 0.18f, 0.18f)
        )

    fun extractHue(color: Color): Float = rgbToHsl(color).first

    fun colorFromHue(hueDegrees: Float): Long {
        val c = hslToColor(hueDegrees % 360f, 0.86f, 0.58f)
        val a = 0xFFL shl 24
        val r = ((c.red * 255f).toLong() and 0xFFL) shl 16
        val g = ((c.green * 255f).toLong() and 0xFFL) shl 8
        val b = (c.blue * 255f).toLong() and 0xFFL
        return a or r or g or b
    }

    private fun rgbToHsl(color: Color): Triple<Float, Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return Triple(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val hue = ((h % 360f) + 360f) % 360f
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}
