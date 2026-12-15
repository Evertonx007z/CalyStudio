package com.caly.studio.ui.editor

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.R
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.engine.media.ExportUiState
import com.caly.studio.ui.home.formatTimecodeShort
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExportStudioOverlay(
    project: CalyProject,
    coverBitmap: Bitmap?,
    hardwareProfile: HardwareProfile,
    exportState: ExportUiState,
    onUpdateSettings: (ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val isExporting = exportState is ExportUiState.Exporting

    BackHandler(enabled = true) {
        if (!isExporting) {
            onDismiss()
        }
    }

    val stageKey = when (exportState) {
        is ExportUiState.Idle -> 0
        is ExportUiState.Exporting -> 1
        is ExportUiState.Completed -> 2
        is ExportUiState.Failed -> 3
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ExportAmbientBackdrop(
                isExporting = isExporting,
                isCompleted = exportState is ExportUiState.Completed
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                ExportStudioTopBar(
                    project = project,
                    stageKey = stageKey,
                    canClose = !isExporting,
                    onClose = onDismiss
                )

                AnimatedContent(
                    targetState = stageKey,
                    transitionSpec = {
                        (fadeIn(tween(280)) + scaleIn(
                            initialScale = 0.94f,
                            animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                        ) + slideInVertically(
                            initialOffsetY = { it / 14 },
                            animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                        )) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f))
                    },
                    modifier = Modifier.weight(1f),
                    label = "exportStudioStage"
                ) { stage ->
                    when (stage) {
                        0 -> ExportConfigStage(
                            project = project,
                            coverBitmap = coverBitmap,
                            hardwareProfile = hardwareProfile,
                            onUpdateSettings = onUpdateSettings,
                            onStartExport = onStartExport
                        )
                        1 -> {
                            val active = exportState as? ExportUiState.Exporting
                                ?: ExportUiState.Exporting(0, 0L)
                            ExportRenderingStage(
                                project = project,
                                coverBitmap = coverBitmap,
                                state = active,
                                onCancel = onCancelExport
                            )
                        }
                        2 -> {
                            val done = exportState as? ExportUiState.Completed
                            if (done != null) {
                                ExportCompletedStage(
                                    project = project,
                                    coverBitmap = coverBitmap,
                                    state = done,
                                    onDone = onDismiss
                                )
                            }
                        }
                        else -> {
                            val fail = exportState as? ExportUiState.Failed
                            ExportFailedStage(
                                message = fail?.message ?: "Erro ao exportar vídeo.",
                                onRetry = onStartExport,
                                onDismiss = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportAmbientBackdrop(
    isExporting: Boolean,
    isCompleted: Boolean
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val infinite = rememberInfiniteTransition(label = "exportAmbient")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isExporting) 7500 else 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambientDrift"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isExporting) 2000 else 4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientPulse"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val topCenter = Offset(
            x = size.width * (0.50f + 0.08f * cos(drift)),
            y = size.height * (0.14f + 0.03f * sin(drift))
        )
        val topRadius = size.width * 0.82f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = if (isExporting || isCompleted) 0.15f else 0.09f),
                    Color.Transparent
                ),
                center = topCenter,
                radius = topRadius
            ),
            radius = topRadius,
            center = topCenter
        )

        val bottomCenter = Offset(
            x = size.width * (0.78f - 0.06f * cos(drift)),
            y = size.height * (0.86f - 0.02f * sin(drift))
        )
        val bottomRadius = size.width * 0.68f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = bottomCenter,
                radius = bottomRadius
            ),
            radius = bottomRadius,
            center = bottomCenter
        )
    }
}

@Composable
private fun ExportStudioTopBar(
    project: CalyProject,
    stageKey: Int,
    canClose: Boolean,
    onClose: () -> Unit
) {
    val badgeText = when (stageKey) {
        1 -> "Renderizando"
        2 -> "Salvo"
        3 -> "Atenção"
        else -> "${project.aspectRatio.label}  •  ${formatTimecodeShort(project.totalDurationMs)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (canClose) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Spacer(Modifier.size(40.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when (stageKey) {
                    1 -> "Exportando vídeo"
                    2 -> "Exportação concluída"
                    3 -> "Falha na exportação"
                    else -> stringResource(R.string.export_title)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(Modifier.size(40.dp))
    }
}

@Composable
private fun ExportConfigStage(
    project: CalyProject,
    coverBitmap: Bitmap?,
    hardwareProfile: HardwareProfile,
    onUpdateSettings: (ExportSettings) -> Unit,
    onStartExport: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val settings = project.exportSettings
    val hasActiveAudio = remember(project.tracks) {
        project.tracks.any { track ->
            !track.isMuted && track.clips.any { clip ->
                !clip.isMuted && clip.kind != com.caly.studio.core.model.MediaKind.IMAGE && clip.kind != com.caly.studio.core.model.MediaKind.TEXT && (clip.volume > 0.01f || clip.hasVolumeKeyframes)
            }
        }
    }
    val estMb = settings.estimateSizeMb(
        durationMs = project.totalDurationMs,
        hasAudio = hasActiveAudio,
        aspectRatio = project.aspectRatio
    )
    val formattedSize = if (estMb >= 1024f) {
        String.format(Locale.US, "%.2f GB", estMb / 1024f)
    } else {
        String.format(Locale.US, "%.1f MB", estMb)
    }
    val scrollState = rememberScrollState()

    val socialRef = settings.copy(resolution = ExportResolution.FHD_1080P, frameRate = 30)
        .recommendedBitrateMbps(1.0f, project.aspectRatio)
    val fluidRef = settings.copy(resolution = ExportResolution.FHD_1080P, frameRate = 60)
        .recommendedBitrateMbps(1.0f, project.aspectRatio)
    val cinemaRef = settings.copy(resolution = ExportResolution.UHD_4K, frameRate = 30)
        .recommendedBitrateMbps(1.35f, project.aspectRatio)

    val isSocialPreset = settings.resolution == ExportResolution.FHD_1080P &&
        settings.frameRate == 30 && kotlin.math.abs(settings.bitrateMbps - socialRef) <= 2
    val isFluidPreset = settings.resolution == ExportResolution.FHD_1080P &&
        settings.frameRate == 60 && kotlin.math.abs(settings.bitrateMbps - fluidRef) <= 3
    val isCinemaPreset = settings.resolution == ExportResolution.UHD_4K &&
        settings.frameRate == 30 && kotlin.math.abs(settings.bitrateMbps - cinemaRef) <= 5

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = project.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${settings.resolution.label}  •  ${settings.frameRate} fps  •  ${settings.codec.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            AnimatedContent(
                                targetState = "~$formattedSize",
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 2 }) togetherWith
                                        (fadeOut(tween(120)) + slideOutVertically { -it / 2 })
                                },
                                label = "heroSizeAnim"
                            ) { sizeLabel ->
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpressivePresetPill(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Social",
                    subtitle = "1080p • 30",
                    selected = isSocialPreset,
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                resolution = ExportResolution.FHD_1080P,
                                frameRate = 30,
                                bitrateMbps = socialRef
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                ExpressivePresetPill(
                    icon = Icons.Rounded.Bolt,
                    title = "Fluido",
                    subtitle = "1080p • 60",
                    selected = isFluidPreset,
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                resolution = ExportResolution.FHD_1080P,
                                frameRate = 60,
                                bitrateMbps = fluidRef
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                ExpressivePresetPill(
                    icon = Icons.Rounded.HighQuality,
                    title = "Cinema",
                    subtitle = "4K • 30",
                    selected = isCinemaPreset,
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                resolution = ExportResolution.UHD_4K,
                                frameRate = 30,
                                bitrateMbps = cinemaRef
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            ExpressiveBentoSection(title = stringResource(R.string.export_resolution)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val resItems = listOf(
                        Triple(ExportResolution.HD_720P, "720p", "HD"),
                        Triple(ExportResolution.FHD_1080P, "1080p", "Full HD"),
                        Triple(ExportResolution.UHD_4K, "4K", "Ultra HD")
                    )
                    resItems.forEach { (res, main, sub) ->
                        ExpressiveChoiceTile(
                            title = main,
                            subtitle = sub,
                            selected = settings.resolution == res,
                            onClick = {
                                onUpdateSettings(
                                    settings.withAdaptedBitrate(
                                        resolution = res,
                                        aspectRatio = project.aspectRatio
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            ExpressiveBentoSection(title = stringResource(R.string.export_fps)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fpsItems = listOf(
                        Triple(24, "24 fps", "Cinema"),
                        Triple(30, "30 fps", "Padrão"),
                        Triple(60, "60 fps", "Fluido")
                    )
                    fpsItems.forEach { (fps, main, sub) ->
                        ExpressiveChoiceTile(
                            title = main,
                            subtitle = sub,
                            selected = settings.frameRate == fps,
                            onClick = {
                                onUpdateSettings(
                                    settings.withAdaptedBitrate(
                                        frameRate = fps,
                                        aspectRatio = project.aspectRatio
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val tierBitrates = remember(settings.resolution, settings.frameRate, settings.codec, project.aspectRatio) {
                settings.tierBitrates(project.aspectRatio)
            }
            val sliderBounds = remember(settings.resolution, settings.frameRate, settings.codec, project.aspectRatio) {
                settings.sliderRange(project.aspectRatio)
            }
            val closestTierIndex = remember(settings.bitrateMbps, tierBitrates) {
                tierBitrates.indices.minByOrNull { kotlin.math.abs(tierBitrates[it] - settings.bitrateMbps) } ?: 1
            }

            ExpressiveBentoSection(
                title = "Qualidade do vídeo",
                trailingBadge = "${settings.bitrateMbps} Mbps"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tierLabels = listOf("Leve", "Padrão", "Alta", "Máxima")
                    tierLabels.forEachIndexed { idx, label ->
                        val mbps = tierBitrates[idx]
                        val active = idx == closestTierIndex && kotlin.math.abs(settings.bitrateMbps - mbps) <= (mbps * 0.22f).roundToInt().coerceAtLeast(2)
                        ExpressiveMiniChip(
                            label = label,
                            selected = active,
                            onClick = { onUpdateSettings(settings.copy(bitrateMbps = mbps)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = settings.bitrateMbps.toFloat().coerceIn(sliderBounds.start, sliderBounds.endInclusive),
                    onValueChange = { onUpdateSettings(settings.copy(bitrateMbps = it.roundToInt())) },
                    valueRange = sliderBounds,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )
            }

            val codecs = if (hardwareProfile.supportsHevcHwEncoder) {
                listOf(ExportCodec.H264, ExportCodec.HEVC)
            } else {
                listOf(ExportCodec.H264)
            }
            ExpressiveBentoSection(title = "Formato de vídeo") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    codecs.forEach { codec ->
                        val desc = if (codec == ExportCodec.H264) "Universal" else "Mais leve"
                        ExpressiveChoiceTile(
                            title = codec.label,
                            subtitle = desc,
                            selected = settings.codec == codec,
                            onClick = {
                                onUpdateSettings(
                                    settings.withAdaptedBitrate(
                                        codec = codec,
                                        aspectRatio = project.aspectRatio
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    Text(
                        text = "Tamanho est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formattedSize,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                ExpressiveHeroButton(
                    icon = Icons.Rounded.Upload,
                    label = stringResource(R.string.export_start),
                    enabled = project.clipCount > 0,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onStartExport()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExportRenderingStage(
    project: CalyProject,
    coverBitmap: Bitmap?,
    state: ExportUiState.Exporting,
    onCancel: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val smoothProgress by animateFloatAsState(
        targetValue = (state.progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "renderSmoothPct"
    )

    val infinite = rememberInfiniteTransition(label = "renderPortal")
    val sheenOffset by infinite.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheenSweep"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val phaseText = when {
        state.progressPercent < 15 -> "Preparando trilhas e efeitos..."
        state.progressPercent < 55 -> "Renderizando vídeo em hardware..."
        state.progressPercent < 88 -> "Processando cor e áudio..."
        else -> "Finalizando e salvando na Galeria..."
    }

    val etaSeconds = if (state.progressPercent >= 4 && state.elapsedMs > 500L) {
        val totalEstMs = (state.elapsedMs * 100L) / state.progressPercent.coerceAtLeast(1)
        ((totalEstMs - state.elapsedMs).coerceAtLeast(0L) / 1000L).toInt()
    } else {
        -1
    }

    val videoRatio = project.aspectRatio.ratio.coerceIn(0.45f, 2.4f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(4.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp),
                contentAlignment = Alignment.Center
            ) {
                val pad = 12.dp
                val availW = (maxWidth - pad * 2).coerceAtLeast(120.dp)
                val availH = (maxHeight - pad * 2).coerceAtLeast(120.dp)
                val boxRatio = availW / availH
                val frameW = if (videoRatio >= boxRatio) availW else availH * videoRatio
                val frameH = if (videoRatio >= boxRatio) availW / videoRatio else availH
                val outerW = frameW + pad * 2
                val outerH = frameH + pad * 2

                Box(
                    modifier = Modifier.size(outerW, outerH),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 4.5.dp.toPx()
                        val inset = 5.dp.toPx()
                        val left = inset
                        val top = inset
                        val right = size.width - inset
                        val bottom = size.height - inset
                        val cornerR = 26.dp.toPx().coerceAtMost(minOf(right - left, bottom - top) * 0.42f)

                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.22f * glowPulse),
                                    primaryContainer.copy(alpha = 0.06f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = maxOf(size.width, size.height) * 0.65f
                            ),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerR + 8f, cornerR + 8f)
                        )

                        val perimeterPath = buildTopCenteredRoundedRectPath(
                            left = left,
                            top = top,
                            right = right,
                            bottom = bottom,
                            radius = cornerR
                        )

                        drawPath(
                            path = perimeterPath,
                            color = trackColor.copy(alpha = 0.68f),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        val measure = PathMeasure()
                        measure.setPath(perimeterPath, false)
                        val totalLen = measure.length
                        val activeLen = (totalLen * smoothProgress.coerceIn(0.015f, 1f)).coerceAtMost(totalLen)
                        val progressPath = Path()
                        measure.getSegment(0f, activeLen, progressPath, true)

                        drawPath(
                            path = progressPath,
                            brush = Brush.sweepGradient(
                                colors = listOf(primary, tertiary, primary),
                                center = center
                            ),
                            style = Stroke(width = strokePx + 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        val tipPos = measure.getPosition(activeLen)
                        if (tipPos != Offset.Unspecified) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.85f), primary.copy(alpha = 0.35f), Color.Transparent),
                                    center = tipPos,
                                    radius = 13.dp.toPx()
                                ),
                                radius = 13.dp.toPx(),
                                center = tipPos
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 3.8.dp.toPx(),
                                center = tipPos
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(frameW, frameH)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverBitmap != null) {
                            Image(
                                bitmap = coverBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.44f))
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sx = size.width * sheenOffset
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    start = Offset(sx - size.width * 0.32f, 0f),
                                    end = Offset(sx + size.width * 0.32f, size.height)
                                )
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${(smoothProgress * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-1).sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = Color.Black.copy(alpha = 0.48f)
                            ) {
                                Text(
                                    text = "${project.aspectRatio.label}  •  ${project.exportSettings.resolution.label}  •  ${project.exportSettings.frameRate}fps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = phaseText,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically { it / 3 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically { -it / 3 })
                },
                label = "renderPhaseText"
            ) { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LinearWavyProgressIndicator(
                        progress = { smoothProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryMiniStat(
                            label = "Decorrido",
                            value = formatElapsedSec(state.elapsedMs / 1000L)
                        )
                        TelemetryMiniStat(
                            label = "Restante",
                            value = if (etaSeconds >= 0) "~${formatElapsedSec(etaSeconds.toLong())}" else "Calculando"
                        )
                        TelemetryMiniStat(
                            label = "Codec",
                            value = project.exportSettings.codec.label
                        )
                    }
                }
            }

            Text(
                text = "Você pode minimizar o app - a exportação continua em segundo plano.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        ExpressiveHeroButton(
            icon = Icons.Rounded.Close,
            label = stringResource(R.string.export_cancel),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun ExportCompletedStage(
    project: CalyProject,
    coverBitmap: Bitmap?,
    state: ExportUiState.Completed,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val badgeScale = remember { Animatable(0.3f) }
    val checkDraw = remember { Animatable(0f) }
    val confettiProgress = remember { Animatable(0f) }

    val particles = remember {
        val rng = Random(42)
        List(38) {
            val angle = rng.nextFloat() * (2.0 * PI).toFloat()
            val speed = 0.28f + rng.nextFloat() * 0.72f
            ConfettiParticle(
                angle = angle,
                speed = speed,
                sizeDp = 5f + rng.nextFloat() * 6f,
                spinRate = (rng.nextFloat() - 0.5f) * 520f,
                colorIndex = rng.nextInt(4),
                isCircle = rng.nextBoolean()
            )
        }
    }

    LaunchedEffect(state.outputUri) {
        if (prefs.hapticFeedbackEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        badgeScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(state.outputUri) {
        checkDraw.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, delayMillis = 120, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(state.outputUri) {
        confettiProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1750, easing = FastOutSlowInEasing)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (confettiProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = confettiProgress.value
                val origin = Offset(size.width * 0.5f, size.height * 0.17f)
                val maxSpread = size.minDimension * 0.56f
                val palette = listOf(primary, secondary, tertiary, Color(0xFF00E5FF))
                val alpha = (1f - ((p - 0.55f) / 0.45f).coerceIn(0f, 1f))
                particles.forEach { pt ->
                    val dist = maxSpread * pt.speed * (1f - (1f - p) * (1f - p))
                    val gravity = size.height * 0.14f * p * p
                    val x = origin.x + cos(pt.angle) * dist
                    val y = origin.y + sin(pt.angle) * dist + gravity
                    val col = palette[pt.colorIndex].copy(alpha = alpha)
                    val sz = pt.sizeDp.dp.toPx()
                    if (pt.isCircle) {
                        drawCircle(color = col, radius = sz * 0.5f, center = Offset(x, y))
                    } else {
                        rotate(degrees = pt.spinRate * p, pivot = Offset(x, y)) {
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(x - sz * 0.6f, y - sz * 0.3f),
                                size = Size(sz * 1.2f, sz * 0.6f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(sz * 0.25f, sz * 0.25f)
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            scaleX = badgeScale.value
                            scaleY = badgeScale.value
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val onPrimary = MaterialTheme.colorScheme.onPrimary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = 0.30f), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.56f
                            ),
                            radius = size.minDimension * 0.56f,
                            center = center
                        )
                        val boxSize = size.minDimension * 0.78f
                        val inset = (size.minDimension - boxSize) / 2f
                        drawRoundRect(
                            color = primary,
                            topLeft = Offset(inset, inset),
                            size = Size(boxSize, boxSize),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx(), 24.dp.toPx())
                        )

                        val prog = checkDraw.value
                        val p1 = Offset(size.width * 0.32f, size.height * 0.52f)
                        val p2 = Offset(size.width * 0.45f, size.height * 0.64f)
                        val p3 = Offset(size.width * 0.69f, size.height * 0.38f)
                        val checkPath = Path().apply {
                            moveTo(p1.x, p1.y)
                            val firstLeg = (prog / 0.42f).coerceIn(0f, 1f)
                            lineTo(
                                p1.x + (p2.x - p1.x) * firstLeg,
                                p1.y + (p2.y - p1.y) * firstLeg
                            )
                            if (prog > 0.42f) {
                                val secondLeg = ((prog - 0.42f) / 0.58f).coerceIn(0f, 1f)
                                lineTo(
                                    p2.x + (p3.x - p2.x) * secondLeg,
                                    p2.y + (p3.y - p2.y) * secondLeg
                                )
                            }
                        }
                        drawPath(
                            path = checkPath,
                            color = onPrimary,
                            style = Stroke(
                                width = 5.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                Text(
                    text = "Vídeo pronto!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "Salvo na sua Galeria em Movies/CalyStudio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clickable {
                                    runCatching {
                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(state.outputUri, "video/mp4")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(viewIntent)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap.asImageBitmap(),
                                    contentDescription = state.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.32f))
                            )
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Assistir vídeo",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TelemetryMiniStat(
                                label = "Tamanho",
                                value = String.format(Locale.US, "%.1f MB", state.fileSizeBytes / (1024f * 1024f))
                            )
                            TelemetryMiniStat(
                                label = "Duração",
                                value = formatTimecodeShort(state.durationMs)
                            )
                            TelemetryMiniStat(
                                label = "Qualidade",
                                value = "${project.exportSettings.resolution.label} • ${project.exportSettings.frameRate}"
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveHeroButton(
                    icon = Icons.Rounded.Share,
                    label = stringResource(R.string.export_share),
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, state.outputUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, state.displayName))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                ExpressiveHeroButton(
                    icon = Icons.Rounded.Close,
                    label = "Voltar ao editor",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ExportFailedStage(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(12.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Text(
                text = "Não foi possível exportar",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveHeroButton(
                icon = Icons.Rounded.Refresh,
                label = "Tentar novamente",
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth()
            )
            ExpressiveHeroButton(
                icon = Icons.Rounded.Close,
                label = "Voltar ao editor",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExpressiveBentoSection(
    title: String,
    trailingBadge: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                if (trailingBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = trailingBadge,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun ExpressivePresetPill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "presetScale"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 16.dp else 24.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "presetCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "presetBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "presetFg"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(interactionSource = interaction, indication = null) {
                if (prefs.hapticFeedbackEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ExpressiveChoiceTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "choiceScale"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 20.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "choiceCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "choiceBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "choiceFg"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(interactionSource = interaction, indication = null) {
                if (prefs.hapticFeedbackEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.76f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ExpressiveMiniChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "miniBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "miniFg"
    )
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = bg,
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ExpressiveHeroButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val prefs = LocalStudioPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "heroBtnScale"
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 16.dp else 28.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "heroBtnCorner"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.38f),
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TelemetryMiniStat(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class ConfettiParticle(
    val angle: Float,
    val speed: Float,
    val sizeDp: Float,
    val spinRate: Float,
    val colorIndex: Int,
    val isCircle: Boolean
)

private fun buildTopCenteredRoundedRectPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float
): Path {
    val cx = (left + right) * 0.5f
    val r = radius.coerceAtMost(minOf(right - left, bottom - top) * 0.5f)
    return Path().apply {
        moveTo(cx, top)
        lineTo(right - r, top)
        quadraticTo(right, top, right, top + r)
        lineTo(right, bottom - r)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r)
        lineTo(left, top + r)
        quadraticTo(left, top, left + r, top)
        close()
    }
}

private fun formatElapsedSec(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    val mins = s / 60L
    val secs = s % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
