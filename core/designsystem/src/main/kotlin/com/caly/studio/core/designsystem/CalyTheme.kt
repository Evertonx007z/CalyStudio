package com.caly.studio.core.designsystem

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.SurfaceThemeMode

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalyStudioTheme(
    preferences: StudioPreferences = StudioPreferences(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.surfaceMode) {
        SurfaceThemeMode.AMOLED_BLACK, SurfaceThemeMode.DARK -> true
        SurfaceThemeMode.LIGHT -> false
        SurfaceThemeMode.SYSTEM -> systemDark
    }
    val useAmoled = preferences.surfaceMode == SurfaceThemeMode.AMOLED_BLACK

    val targetScheme: ColorScheme = if (
        preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        val dynamicScheme = if (useDark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        if (useAmoled) {
            val hue = CalyColorGenerator.extractHue(dynamicScheme.primary)
            CalyColorGenerator.applyAmoledOverlay(dynamicScheme, hue)
        } else {
            dynamicScheme
        }
    } else {
        CalyColorGenerator.fromSeed(
            seedArgb = preferences.seedColorArgb,
            dark = useDark,
            amoledBlack = useAmoled
        )
    }

    val colorSpec = CalyMotion.effectsSpring<Color>(preferences.motionPreference)
    val animatedPrimary by animateColorAsState(targetScheme.primary, colorSpec, label = "primary")
    val animatedPrimaryContainer by animateColorAsState(targetScheme.primaryContainer, colorSpec, label = "primaryContainer")
    val animatedSecondary by animateColorAsState(targetScheme.secondary, colorSpec, label = "secondary")
    val animatedTertiary by animateColorAsState(targetScheme.tertiary, colorSpec, label = "tertiary")
    val animatedBackground by animateColorAsState(targetScheme.background, colorSpec, label = "background")
    val animatedSurface by animateColorAsState(targetScheme.surface, colorSpec, label = "surface")
    val animatedSurfaceContainer by animateColorAsState(targetScheme.surfaceContainer, colorSpec, label = "surfaceContainer")
    val animatedSurfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, colorSpec, label = "surfaceContainerHigh")

    val smoothScheme = targetScheme.copy(
        primary = animatedPrimary,
        primaryContainer = animatedPrimaryContainer,
        secondary = animatedSecondary,
        tertiary = animatedTertiary,
        background = animatedBackground,
        surface = animatedSurface,
        surfaceContainer = animatedSurfaceContainer,
        surfaceContainerHigh = animatedSurfaceContainerHigh
    )

    val motionScheme = when (preferences.motionPreference) {
        MotionPreference.EXPRESSIVE -> MotionScheme.expressive()
        MotionPreference.STANDARD, MotionPreference.REDUCED -> MotionScheme.standard()
    }

    CompositionLocalProvider(LocalStudioPreferences provides preferences) {
        MaterialExpressiveTheme(
            colorScheme = smoothScheme,
            motionScheme = motionScheme,
            shapes = CalyShapes,
            typography = CalyTypography,
            content = content
        )
    }
}
