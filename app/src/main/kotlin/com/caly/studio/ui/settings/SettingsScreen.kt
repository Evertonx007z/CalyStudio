package com.caly.studio.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.caly.studio.R
import com.caly.studio.core.designsystem.CalyColorGenerator
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.ExpressiveColorSwatch
import com.caly.studio.core.designsystem.ExpressiveSegmentedSelector
import com.caly.studio.core.designsystem.ExpressiveSurfaceCard
import com.caly.studio.core.model.ControlDensity
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.PerformanceMode
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.SurfaceThemeMode
import com.caly.studio.engine.nativecore.CalyNativeEngine

@Composable
fun SettingsScreen(
    preferences: StudioPreferences,
    hardwareProfile: HardwareProfile,
    onUpdatePreferences: ((StudioPreferences) -> StudioPreferences) -> Unit,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item(key = "live_preview") {
                LiveStudioPreviewCard(preferences = preferences)
            }

            item(key = "theme_section") {
                ExpressiveSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = stringResource(R.string.settings_theme_section),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_dynamic_color),
                                subtitle = stringResource(R.string.settings_dynamic_color_desc),
                                checked = preferences.useDynamicColor,
                                onCheckedChange = { enabled ->
                                    onUpdatePreferences { it.copy(useDynamicColor = enabled) }
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = !preferences.useDynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_seed_color),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(CalyColorGenerator.presets) { preset ->
                                        ExpressiveColorSwatch(
                                            color = Color(preset.argb),
                                            selected = preferences.seedColorArgb == preset.argb,
                                            onClick = {
                                                onUpdatePreferences { it.copy(seedColorArgb = preset.argb) }
                                            }
                                        )
                                    }
                                }

                                val currentHue = CalyColorGenerator.extractHue(Color(preferences.seedColorArgb))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${stringResource(R.string.settings_custom_hue)} (${currentHue.toInt()}°)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        Color(0xFFFF4D4D),
                                                        Color(0xFFFFD600),
                                                        Color(0xFF00E676),
                                                        Color(0xFF00E5FF),
                                                        Color(0xFF536DFE),
                                                        Color(0xFFD500F9),
                                                        Color(0xFFFF4D4D)
                                                    )
                                                )
                                            )
                                    )
                                    Slider(
                                        value = currentHue,
                                        onValueChange = { hue ->
                                            onUpdatePreferences {
                                                it.copy(seedColorArgb = CalyColorGenerator.colorFromHue(hue))
                                            }
                                        },
                                        valueRange = 0f..359f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_surface_mode),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val amoledLabel = stringResource(R.string.settings_surface_amoled)
                            val darkLabel = stringResource(R.string.settings_surface_dark)
                            val lightLabel = stringResource(R.string.settings_surface_light)
                            val sysLabel = stringResource(R.string.settings_surface_system)
                            ExpressiveSegmentedSelector(
                                options = SurfaceThemeMode.entries,
                                selected = preferences.surfaceMode,
                                labelOf = {
                                    when (it) {
                                        SurfaceThemeMode.AMOLED_BLACK -> amoledLabel
                                        SurfaceThemeMode.DARK -> darkLabel
                                        SurfaceThemeMode.LIGHT -> lightLabel
                                        SurfaceThemeMode.SYSTEM -> sysLabel
                                    }
                                },
                                onSelect = { mode ->
                                    onUpdatePreferences { it.copy(surfaceMode = mode) }
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_motion_mode),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val expLabel = stringResource(R.string.settings_motion_expressive)
                            val stdLabel = stringResource(R.string.settings_motion_standard)
                            val redLabel = stringResource(R.string.settings_motion_reduced)
                            ExpressiveSegmentedSelector(
                                options = MotionPreference.entries,
                                selected = preferences.motionPreference,
                                labelOf = {
                                    when (it) {
                                        MotionPreference.EXPRESSIVE -> expLabel
                                        MotionPreference.STANDARD -> stdLabel
                                        MotionPreference.REDUCED -> redLabel
                                    }
                                },
                                onSelect = { motion ->
                                    onUpdatePreferences { it.copy(motionPreference = motion) }
                                }
                            )
                        }
                    }
                }
            }

            item(key = "workspace_section") {
                ExpressiveSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = stringResource(R.string.settings_workspace_section),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_track_height),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${preferences.timelineTrackHeightDp} dp",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = preferences.timelineTrackHeightDp.toFloat(),
                                onValueChange = { v ->
                                    onUpdatePreferences { it.copy(timelineTrackHeightDp = v.toInt()) }
                                },
                                valueRange = 44f..84f
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_density),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val compactLabel = stringResource(R.string.settings_density_compact)
                            val comfyLabel = stringResource(R.string.settings_density_comfortable)
                            ExpressiveSegmentedSelector(
                                options = ControlDensity.entries,
                                selected = preferences.controlDensity,
                                labelOf = {
                                    when (it) {
                                        ControlDensity.COMPACT -> compactLabel
                                        ControlDensity.COMFORTABLE -> comfyLabel
                                    }
                                },
                                onSelect = { density ->
                                    onUpdatePreferences { it.copy(controlDensity = density) }
                                }
                            )
                        }

                        ToggleSettingRow(
                            title = stringResource(R.string.settings_left_handed),
                            subtitle = stringResource(R.string.settings_left_handed_desc),
                            checked = preferences.leftHandedMode,
                            onCheckedChange = { enabled ->
                                onUpdatePreferences { it.copy(leftHandedMode = enabled) }
                            }
                        )

                        ToggleSettingRow(
                            title = stringResource(R.string.settings_safe_guides),
                            subtitle = null,
                            checked = preferences.showSafeGuides,
                            onCheckedChange = { enabled ->
                                onUpdatePreferences { it.copy(showSafeGuides = enabled) }
                            }
                        )

                        ToggleSettingRow(
                            title = stringResource(R.string.settings_haptics),
                            subtitle = null,
                            checked = preferences.hapticFeedbackEnabled,
                            onCheckedChange = { enabled ->
                                onUpdatePreferences { it.copy(hapticFeedbackEnabled = enabled) }
                            }
                        )
                    }
                }
            }

            item(key = "hardware_section") {
                ExpressiveSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_hardware_section),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val autoLabel = stringResource(R.string.settings_perf_auto)
                        val qualityLabel = stringResource(R.string.settings_perf_quality)
                        val lightLabel = stringResource(R.string.settings_perf_battery)
                        ExpressiveSegmentedSelector(
                            options = PerformanceMode.entries,
                            selected = preferences.performanceMode,
                            labelOf = {
                                when (it) {
                                    PerformanceMode.ADAPTIVE_AUTO -> autoLabel
                                    PerformanceMode.QUALITY_FIRST -> qualityLabel
                                    PerformanceMode.BATTERY_SAVER -> lightLabel
                                }
                            },
                            onSelect = { perf ->
                                onUpdatePreferences { it.copy(performanceMode = perf) }
                            }
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DiagnosticLine("Device", hardwareProfile.deviceModel)
                                DiagnosticLine("SoC", hardwareProfile.socName)
                                DiagnosticLine("RAM", "${hardwareProfile.totalRamMb} MB")
                                DiagnosticLine(
                                    "HW Codecs",
                                    buildString {
                                        if (hardwareProfile.supportsH264HwEncoder) append("H.264 ")
                                        if (hardwareProfile.supportsHevcHwEncoder) append("HEVC ")
                                        if (hardwareProfile.supportsAv1HwDecoder) append("AV1-Dec")
                                    }.trim().ifBlank { "Software fallback" }
                                )
                                DiagnosticLine("Decoders", "${hardwareProfile.maxConcurrentDecoders} parallel")
                                DiagnosticLine("Native DSP", CalyNativeEngine.engineVersion)
                            }
                        }
                    }
                }
            }

            item(key = "bottom_pad") {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun LiveStudioPreviewCard(preferences: StudioPreferences) {
    val trackHeight by animateDpAsState(
        targetValue = (preferences.timelineTrackHeightDp * 0.55f).dp,
        animationSpec = CalyMotion.spatialSpring(preferences.motionPreference),
        label = "previewTrackH"
    )
    ExpressiveSurfaceCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.settings_preview_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!preferences.leftHandedMode) {
                    PreviewHeaderPill()
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(trackHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.4f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                    )
                }
                if (preferences.leftHandedMode) {
                    PreviewHeaderPill()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCut,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeaderPill() {
    Box(
        modifier = Modifier
            .width(34.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "V1",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
