package com.caly.studio.core.designsystem

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.caly.studio.core.model.ControlDensity
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.PerformanceMode
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.SurfaceThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "caly_studio_preferences"
)

class StudioPreferencesRepository(private val context: Context) {
    private object Keys {
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val SEED_COLOR_ARGB = longPreferencesKey("seed_color_argb")
        val SURFACE_MODE = stringPreferencesKey("surface_mode")
        val MOTION_PREFERENCE = stringPreferencesKey("motion_preference")
        val TIMELINE_TRACK_HEIGHT_DP = intPreferencesKey("timeline_track_height_dp")
        val LEFT_HANDED_MODE = booleanPreferencesKey("left_handed_mode")
        val CONTROL_DENSITY = stringPreferencesKey("control_density")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val SHOW_SAFE_GUIDES = booleanPreferencesKey("show_safe_guides")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioPrefsDataStore.data.map { prefs ->
        StudioPreferences(
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
            seedColorArgb = prefs[Keys.SEED_COLOR_ARGB] ?: 0xFF7C4DFFL,
            surfaceMode = prefs[Keys.SURFACE_MODE]
                ?.let { runCatching { SurfaceThemeMode.valueOf(it) }.getOrNull() }
                ?: SurfaceThemeMode.AMOLED_BLACK,
            motionPreference = prefs[Keys.MOTION_PREFERENCE]
                ?.let { runCatching { MotionPreference.valueOf(it) }.getOrNull() }
                ?: MotionPreference.EXPRESSIVE,
            timelineTrackHeightDp = (prefs[Keys.TIMELINE_TRACK_HEIGHT_DP] ?: 60).coerceIn(44, 88),
            leftHandedMode = prefs[Keys.LEFT_HANDED_MODE] ?: false,
            controlDensity = prefs[Keys.CONTROL_DENSITY]
                ?.let { runCatching { ControlDensity.valueOf(it) }.getOrNull() }
                ?: ControlDensity.COMFORTABLE,
            performanceMode = prefs[Keys.PERFORMANCE_MODE]
                ?.let { runCatching { PerformanceMode.valueOf(it) }.getOrNull() }
                ?: PerformanceMode.ADAPTIVE_AUTO,
            showSafeGuides = prefs[Keys.SHOW_SAFE_GUIDES] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true
        )
    }

    suspend fun update(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioPrefsDataStore.edit { prefs ->
            val current = StudioPreferences(
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
                seedColorArgb = prefs[Keys.SEED_COLOR_ARGB] ?: 0xFF7C4DFFL,
                surfaceMode = prefs[Keys.SURFACE_MODE]
                    ?.let { runCatching { SurfaceThemeMode.valueOf(it) }.getOrNull() }
                    ?: SurfaceThemeMode.AMOLED_BLACK,
                motionPreference = prefs[Keys.MOTION_PREFERENCE]
                    ?.let { runCatching { MotionPreference.valueOf(it) }.getOrNull() }
                    ?: MotionPreference.EXPRESSIVE,
                timelineTrackHeightDp = (prefs[Keys.TIMELINE_TRACK_HEIGHT_DP] ?: 60).coerceIn(44, 88),
                leftHandedMode = prefs[Keys.LEFT_HANDED_MODE] ?: false,
                controlDensity = prefs[Keys.CONTROL_DENSITY]
                    ?.let { runCatching { ControlDensity.valueOf(it) }.getOrNull() }
                    ?: ControlDensity.COMFORTABLE,
                performanceMode = prefs[Keys.PERFORMANCE_MODE]
                    ?.let { runCatching { PerformanceMode.valueOf(it) }.getOrNull() }
                    ?: PerformanceMode.ADAPTIVE_AUTO,
                showSafeGuides = prefs[Keys.SHOW_SAFE_GUIDES] ?: false,
                hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true
            )
            val next = transform(current)
            prefs[Keys.USE_DYNAMIC_COLOR] = next.useDynamicColor
            prefs[Keys.SEED_COLOR_ARGB] = next.seedColorArgb
            prefs[Keys.SURFACE_MODE] = next.surfaceMode.name
            prefs[Keys.MOTION_PREFERENCE] = next.motionPreference.name
            prefs[Keys.TIMELINE_TRACK_HEIGHT_DP] = next.timelineTrackHeightDp.coerceIn(44, 88)
            prefs[Keys.LEFT_HANDED_MODE] = next.leftHandedMode
            prefs[Keys.CONTROL_DENSITY] = next.controlDensity.name
            prefs[Keys.PERFORMANCE_MODE] = next.performanceMode.name
            prefs[Keys.SHOW_SAFE_GUIDES] = next.showSafeGuides
            prefs[Keys.HAPTIC_FEEDBACK] = next.hapticFeedbackEnabled
        }
    }
}
