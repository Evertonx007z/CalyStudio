package com.caly.studio.core.designsystem

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.StudioPreferences

val LocalStudioPreferences = staticCompositionLocalOf { StudioPreferences() }

object CalyMotion {
    fun <T> spatialSpring(preference: MotionPreference): FiniteAnimationSpec<T> = when (preference) {
        MotionPreference.EXPRESSIVE -> spring(
            dampingRatio = 0.68f,
            stiffness = 420f
        )
        MotionPreference.STANDARD -> spring(
            dampingRatio = 0.9f,
            stiffness = 520f
        )
        MotionPreference.REDUCED -> tween(durationMillis = 120)
    }

    fun <T> effectsSpring(preference: MotionPreference): FiniteAnimationSpec<T> = when (preference) {
        MotionPreference.EXPRESSIVE -> spring(
            dampingRatio = 0.85f,
            stiffness = 580f
        )
        MotionPreference.STANDARD -> spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 650f
        )
        MotionPreference.REDUCED -> tween(durationMillis = 90)
    }

    fun <T> snappyPressSpring(preference: MotionPreference): FiniteAnimationSpec<T> = when (preference) {
        MotionPreference.EXPRESSIVE -> spring(
            dampingRatio = 0.56f,
            stiffness = 700f
        )
        MotionPreference.STANDARD -> spring(
            dampingRatio = 0.85f,
            stiffness = 800f
        )
        MotionPreference.REDUCED -> tween(durationMillis = 70)
    }
}

val CalyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

val CalyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontFeatureSettings = "tnum"
    )
)
