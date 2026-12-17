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
    const val OBSIDIAN_MONOCHROME_ARGB: Long = 0xFFF4F4F6L

    val presets: List<SeedColorPreset> = listOf(
        SeedColorPreset("Obsidian", OBSIDIAN_MONOCHROME_ARGB),
        SeedColorPreset("Violet", 0xFF8B5CF6L),
        SeedColorPreset("Cobalt", 0xFF3B82F6L),
        SeedColorPreset("Cyan", 0xFF06B6D4L),
        SeedColorPreset("Mint", 0xFF10B981L),
        SeedColorPreset("Coral", 0xFFFF5A5FL),
        SeedColorPreset("Amber", 0xFFF59E0BL),
        SeedColorPreset("Rose", 0xFFF43F5EL)
    )

    fun isMonochromeSeed(seedArgb: Long, useDynamicColor: Boolean): Boolean =
        useDynamicColor || seedArgb == OBSIDIAN_MONOCHROME_ARGB

    fun fromSeed(
        seedArgb: Long,
        dark: Boolean,
        amoledBlack: Boolean,
        monochrome: Boolean = false
    ): ColorScheme {
        val seed = Color(seedArgb)
        val (h, s, _) = rgbToHsl(seed)
        val isMono = monochrome || s < 0.08f
        val chroma = s.coerceIn(0.50f, 0.90f)
        val secondaryHue = (h + 24f) % 360f
        val tertiaryHue = (h + 52f) % 360f

        return if (dark) {
            val primaryColor = if (isMono) Color(0xFFF4F4F6) else hslToColor(h, (chroma * 0.92f).coerceIn(0.55f, 0.92f), 0.68f)
            val onPrimaryColor = if (isMono) Color(0xFF0A0A0D) else Color(0xFF0A0A0E)
            val primaryContainerColor = if (isMono) Color(0xFF272731) else hslToColor(h, (chroma * 0.55f).coerceIn(0.28f, 0.60f), 0.22f)
            val onPrimaryContainerColor = if (isMono) Color(0xFFF4F4F6) else hslToColor(h, 0.85f, 0.92f)
            val secondaryColor = if (isMono) Color(0xFFC4C4CE) else hslToColor(secondaryHue, 0.45f, 0.72f)
            val secondaryContainerColor = if (isMono) Color(0xFF21212A) else Color(0xFF202029)
            val tertiaryColor = if (isMono) Color(0xFF8B7BFF) else hslToColor(tertiaryHue, 0.65f, 0.72f)
            val tertiaryContainerColor = if (isMono) Color(0xFF221F33) else Color(0xFF22212E)

            val baseDark = darkColorScheme(
                primary = primaryColor,
                onPrimary = onPrimaryColor,
                primaryContainer = primaryContainerColor,
                onPrimaryContainer = onPrimaryContainerColor,
                secondary = secondaryColor,
                onSecondary = Color(0xFF101014),
                secondaryContainer = secondaryContainerColor,
                onSecondaryContainer = Color(0xFFE6E6EC),
                tertiary = tertiaryColor,
                onTertiary = Color(0xFF0E0C1A),
                tertiaryContainer = tertiaryContainerColor,
                onTertiaryContainer = Color(0xFFE8E4FF),
                background = Color(0xFF0B0B0D),
                onBackground = Color(0xFFF4F4F6),
                surface = Color(0xFF0F0F12),
                onSurface = Color(0xFFF4F4F6),
                surfaceVariant = Color(0xFF1D1D24),
                onSurfaceVariant = Color(0xFF9A9AA6),
                surfaceContainerLowest = Color(0xFF08080A),
                surfaceContainerLow = Color(0xFF121216),
                surfaceContainer = Color(0xFF17171C),
                surfaceContainerHigh = Color(0xFF1F1F26),
                surfaceContainerHighest = Color(0xFF282831),
                outline = Color(0xFF52525E),
                outlineVariant = Color(0xFF262630),
                inverseSurface = Color(0xFFF4F4F6),
                inverseOnSurface = Color(0xFF0D0D10),
                error = Color(0xFFFF6B6B),
                onError = Color(0xFF2B0707),
                errorContainer = Color(0xFF3A1418),
                onErrorContainer = Color(0xFFFFD6D6)
            )
            if (amoledBlack) {
                baseDark.copy(
                    background = Color(0xFF040405),
                    surface = Color(0xFF08080A),
                    surfaceContainerLowest = Color(0xFF020203),
                    surfaceContainerLow = Color(0xFF0B0B0E),
                    surfaceContainer = Color(0xFF101014),
                    surfaceContainerHigh = Color(0xFF17171D),
                    surfaceContainerHighest = Color(0xFF202028),
                    outlineVariant = Color(0xFF1D1D25)
                )
            } else {
                baseDark
            }
        } else {
            val primaryColor = if (isMono) Color(0xFF141418) else hslToColor(h, chroma, 0.44f)
            val primaryContainerColor = if (isMono) Color(0xFFE4E4EA) else hslToColor(h, (chroma * 0.72f).coerceIn(0.30f, 0.78f), 0.91f)
            val onPrimaryContainerColor = if (isMono) Color(0xFF141418) else hslToColor(h, chroma, 0.16f)
            lightColorScheme(
                primary = primaryColor,
                onPrimary = Color.White,
                primaryContainer = primaryContainerColor,
                onPrimaryContainer = onPrimaryContainerColor,
                secondary = if (isMono) Color(0xFF44444F) else hslToColor(secondaryHue, 0.42f, 0.40f),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE8E8EE),
                onSecondaryContainer = Color(0xFF18181F),
                tertiary = if (isMono) Color(0xFF6B5CE7) else hslToColor(tertiaryHue, 0.56f, 0.42f),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFEBE8FA),
                onTertiaryContainer = Color(0xFF201A4A),
                background = Color(0xFFF6F6F8),
                onBackground = Color(0xFF111115),
                surface = Color(0xFFF9F9FB),
                onSurface = Color(0xFF111115),
                surfaceVariant = Color(0xFFEAEAEF),
                onSurfaceVariant = Color(0xFF5A5A66),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = Color(0xFFF2F2F5),
                surfaceContainer = Color(0xFFECECF0),
                surfaceContainerHigh = Color(0xFFE5E5EB),
                surfaceContainerHighest = Color(0xFFDDDDE4),
                outline = Color(0xFF8C8C98),
                outlineVariant = Color(0xFFD5D5DE),
                inverseSurface = Color(0xFF18181D),
                inverseOnSurface = Color(0xFFF4F4F6),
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
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.15).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, fontFeatureSettings = "tnum")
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
    val isMono = DesktopColorGenerator.isMonochromeSeed(preferences.seedColorArgb, preferences.useDynamicColor)
    val target = DesktopColorGenerator.fromSeed(preferences.seedColorArgb, useDark, useAmoled, monochrome = isMono)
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
