package com.caly.studio.desktop.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.SurfaceThemeMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

val LocalDesktopPreferences = staticCompositionLocalOf { StudioPreferences() }

data class SeedColorPreset(val name: String, val argb: Long)

object DesktopColorGenerator {
    val presets: List<SeedColorPreset> = listOf(
        SeedColorPreset("Violet", 0xFF7C4DFFL),
        SeedColorPreset("Coral", 0xFFFF5252L),
        SeedColorPreset("Mint", 0xFF00C896L),
        SeedColorPreset("Cobalt", 0xFF2979FFL),
        SeedColorPreset("Amber", 0xFFFF9100L),
        SeedColorPreset("Rose", 0xFFF50057L),
        SeedColorPreset("Cyan", 0xFF00B8D4L),
        SeedColorPreset("Lime", 0xFF9EE400L)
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
            if (amoledBlack) {
                baseDark.copy(
                    background = Color(0xFF06070A),
                    surface = Color(0xFF090B0F),
                    surfaceContainerLowest = Color(0xFF050608),
                    surfaceContainerLow = hslToColor(h, 0.14f, 0.065f),
                    surfaceContainer = hslToColor(h, 0.16f, 0.095f),
                    surfaceContainerHigh = hslToColor(h, 0.18f, 0.135f),
                    surfaceContainerHighest = hslToColor(h, 0.20f, 0.18f),
                    outlineVariant = hslToColor(h, 0.18f, 0.19f)
                )
            } else {
                baseDark
            }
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

object DesktopMotion {
    fun <T> spatialSpring(pref: MotionPreference): FiniteAnimationSpec<T> = when (pref) {
        MotionPreference.EXPRESSIVE -> spring(dampingRatio = 0.72f, stiffness = 460f)
        MotionPreference.STANDARD -> spring(dampingRatio = 0.9f, stiffness = 540f)
        MotionPreference.REDUCED -> tween(110)
    }

    fun <T> effectsSpring(pref: MotionPreference): FiniteAnimationSpec<T> = when (pref) {
        MotionPreference.EXPRESSIVE -> spring(dampingRatio = 0.86f, stiffness = 600f)
        MotionPreference.STANDARD -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 680f)
        MotionPreference.REDUCED -> tween(80)
    }

    fun <T> snappyPressSpring(pref: MotionPreference): FiniteAnimationSpec<T> = when (pref) {
        MotionPreference.EXPRESSIVE -> spring(dampingRatio = 0.62f, stiffness = 620f)
        MotionPreference.STANDARD -> spring(dampingRatio = 0.85f, stiffness = 700f)
        MotionPreference.REDUCED -> tween(70)
    }
}

object DesktopCalyIcons {
    val VoiceAi: ImageVector by lazy {
        ImageVector.Builder(
            name = "DesktopVoiceAi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.6f, 4.0f)
                arcTo(3.1f, 3.1f, 0f, false, true, 12.7f, 7.1f)
                verticalLineTo(10.3f)
                arcTo(3.1f, 3.1f, 0f, false, true, 6.5f, 10.3f)
                verticalLineTo(7.1f)
                arcTo(3.1f, 3.1f, 0f, false, true, 9.6f, 4.0f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.2f, 10.6f)
                curveTo(4.2f, 13.6f, 6.6f, 16.0f, 9.6f, 16.0f)
                curveTo(12.6f, 16.0f, 15.0f, 13.6f, 15.0f, 10.6f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.6f, 16.0f)
                verticalLineTo(19.6f)
                moveTo(6.9f, 19.6f)
                horizontalLineTo(12.3f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.4f, 3.2f)
                lineTo(19.45f, 5.95f)
                lineTo(22.2f, 7.0f)
                lineTo(19.45f, 8.05f)
                lineTo(18.4f, 10.8f)
                lineTo(17.35f, 8.05f)
                lineTo(14.6f, 7.0f)
                lineTo(17.35f, 5.95f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(15.8f, 11.45f)
                arcTo(1.15f, 1.15f, 0f, true, true, 15.8f, 13.75f)
                arcTo(1.15f, 1.15f, 0f, true, true, 15.8f, 11.45f)
                close()
            }
        }.build()
    }

    val ImageUpscaleAi: ImageVector by lazy {
        ImageVector.Builder(
            name = "DesktopImageUpscaleAi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.2f, 4.6f)
                horizontalLineTo(6.6f)
                curveTo(5.1f, 4.6f, 3.9f, 5.8f, 3.9f, 7.3f)
                verticalLineTo(17.4f)
                curveTo(3.9f, 18.9f, 5.1f, 20.1f, 6.6f, 20.1f)
                horizontalLineTo(16.7f)
                curveTo(18.2f, 20.1f, 19.4f, 18.9f, 19.4f, 17.4f)
                verticalLineTo(12.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.3f, 17.2f)
                lineTo(9.5f, 13.2f)
                curveTo(9.9f, 12.7f, 10.65f, 12.7f, 11.05f, 13.2f)
                lineTo(13.1f, 15.7f)
                lineTo(14.4f, 14.3f)
                curveTo(14.8f, 13.85f, 15.5f, 13.9f, 15.85f, 14.35f)
                lineTo(17.6f, 17.2f)
                horizontalLineTo(6.3f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.4f, 7.75f)
                arcTo(1.45f, 1.45f, 0f, true, true, 8.4f, 10.65f)
                arcTo(1.45f, 1.45f, 0f, true, true, 8.4f, 7.75f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.3f, 2.7f)
                lineTo(19.45f, 5.65f)
                lineTo(22.4f, 6.8f)
                lineTo(19.45f, 7.95f)
                lineTo(18.3f, 10.9f)
                lineTo(17.15f, 7.95f)
                lineTo(14.2f, 6.8f)
                lineTo(17.15f, 5.65f)
                close()
            }
        }.build()
    }
}

private val DesktopShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val DesktopTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 13.sp, fontFeatureSettings = "tnum")
)

@Composable
fun CalyDesktopTheme(
    preferences: StudioPreferences = StudioPreferences(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.surfaceMode) {
        SurfaceThemeMode.AMOLED_BLACK, SurfaceThemeMode.DARK -> true
        SurfaceThemeMode.LIGHT -> false
        SurfaceThemeMode.SYSTEM -> systemDark
    }
    val useAmoled = preferences.surfaceMode == SurfaceThemeMode.AMOLED_BLACK
    val target = DesktopColorGenerator.fromSeed(preferences.seedColorArgb, useDark, useAmoled)
    val spec = DesktopMotion.effectsSpring<Color>(preferences.motionPreference)

    val p by animateColorAsState(target.primary, spec, label = "dPrimary")
    val pc by animateColorAsState(target.primaryContainer, spec, label = "dPrimaryC")
    val bg by animateColorAsState(target.background, spec, label = "dBg")
    val sf by animateColorAsState(target.surface, spec, label = "dSf")
    val sc by animateColorAsState(target.surfaceContainer, spec, label = "dSc")
    val sch by animateColorAsState(target.surfaceContainerHigh, spec, label = "dSch")

    val smooth = target.copy(
        primary = p,
        primaryContainer = pc,
        background = bg,
        surface = sf,
        surfaceContainer = sc,
        surfaceContainerHigh = sch
    )

    CompositionLocalProvider(LocalDesktopPreferences provides preferences) {
        MaterialTheme(
            colorScheme = smooth,
            shapes = DesktopShapes,
            typography = DesktopTypography,
            content = content
        )
    }
}
