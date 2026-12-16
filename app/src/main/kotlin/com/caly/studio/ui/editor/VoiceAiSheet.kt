package com.caly.studio.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.media.CalyVoiceAiEngine
import com.caly.studio.engine.media.VoiceAiProgress
import com.caly.studio.engine.media.VoiceAiStage
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun VoiceAiInspectorBody(
    clip: Clip,
    hardwareProfile: HardwareProfile?,
    voiceAiProgress: VoiceAiProgress,
    onRunVoiceEnhance: (VoiceEnhanceModel, VoiceEnhancePreset, Float) -> Unit,
    onCancelVoiceEnhance: () -> Unit,
    onDismissVoiceAiStatus: () -> Unit,
    onRemasterVoice: (VoiceEnhancePreset, Float, Boolean) -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onDeleteModel: (VoiceEnhanceModel) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    val cfg = clip.audioConfig

    var selectedModel by remember(clip.id, cfg.voiceEnhanceModel) { mutableStateOf(cfg.voiceEnhanceModel) }
    var modelCheckNonce by remember { mutableIntStateOf(0) }

    val isFastDownloaded = remember(modelCheckNonce, voiceAiProgress.stage) {
        CalyVoiceAiEngine.isModelDownloaded(context, VoiceEnhanceModel.STUDIO_FAST)
    }
    val isUltraDownloaded = remember(modelCheckNonce, voiceAiProgress.stage) {
        CalyVoiceAiEngine.isModelDownloaded(context, VoiceEnhanceModel.ULTRA_48K)
    }

    val isProcessingThisClip = voiceAiProgress.clipId == clip.id && (
        voiceAiProgress.stage == VoiceAiStage.DOWNLOADING_MODEL ||
            voiceAiProgress.stage == VoiceAiStage.DECODING_AUDIO ||
            voiceAiProgress.stage == VoiceAiStage.ENHANCING_AI ||
            voiceAiProgress.stage == VoiceAiStage.MASTERING
        )
    val isFailed = voiceAiProgress.clipId == clip.id && voiceAiProgress.stage == VoiceAiStage.FAILED
    val hasProcessedAudio = cfg.voiceEnhanceEnabled &&
        !cfg.enhancedAudioPath.isNullOrBlank() &&
        File(cfg.enhancedAudioPath!!).exists()
    val modelChangedSinceProcess = hasProcessedAudio && selectedModel != cfg.voiceEnhanceModel

    AnimatedContent(
        targetState = isProcessingThisClip,
        transitionSpec = {
            (scaleIn(initialScale = 0.94f, animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)) + fadeIn()) togetherWith
                (scaleOut(targetScale = 0.96f) + fadeOut())
        },
        label = "voiceAiStageSwap"
    ) { busy ->
        if (busy) {
            VoiceAiProcessingPortal(
                progress = voiceAiProgress,
                onCancel = onCancelVoiceEnhance
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isFailed) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = voiceAiProgress.detail.ifBlank { "Erro ao processar voz" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable(onClick = onDismissVoiceAiStatus)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceModelBentoCard(
                        title = "Estúdio IA",
                        subtitle = "Rápido - qualquer celular",
                        sizeBadge = if (isFastDownloaded) "Pronto" else "0.7 MB",
                        downloaded = isFastDownloaded,
                        selected = selectedModel == VoiceEnhanceModel.STUDIO_FAST,
                        onClick = {
                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedModel = VoiceEnhanceModel.STUDIO_FAST
                        },
                        onDeleteModel = null,
                        modifier = Modifier.weight(1f)
                    )
                    VoiceModelBentoCard(
                        title = "Ultra 48 kHz",
                        subtitle = "Isola vozes e animais",
                        sizeBadge = if (isUltraDownloaded) "Pronto" else "94 MB",
                        downloaded = isUltraDownloaded,
                        selected = selectedModel == VoiceEnhanceModel.ULTRA_48K,
                        onClick = {
                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedModel = VoiceEnhanceModel.ULTRA_48K
                        },
                        onDeleteModel = if (isUltraDownloaded) {
                            {
                                onDeleteModel(VoiceEnhanceModel.ULTRA_48K)
                                modelCheckNonce++
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = selectedModel == VoiceEnhanceModel.ULTRA_48K) {
                    UltraRamCompatibilityBanner(totalRamMb = hardwareProfile?.totalRamMb ?: 0L)
                }

                VoicePresetStrip(
                    selected = cfg.voiceEnhancePreset,
                    onSelect = { nextPreset ->
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRemasterVoice(nextPreset, cfg.voiceEnhanceStrength, true)
                    }
                )

                if (hasProcessedAudio) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val showingClean = !cfg.voiceEnhanceBypassCompare
                        val toggleBg by animateColorAsState(
                            targetValue = if (showingClean) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                            label = "voiceAbBg"
                        )
                        val toggleFg by animateColorAsState(
                            targetValue = if (showingClean) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                            label = "voiceAbFg"
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = toggleBg,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleBeforeAfter()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (showingClean) Icons.Rounded.AutoAwesome else Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = toggleFg,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (showingClean) "Voz IA Ativa (Toque: Antes)" else "Original (Toque: Depois)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = toggleFg,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (modelChangedSinceProcess) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRunVoiceEnhance(selectedModel, cfg.voiceEnhancePreset, cfg.voiceEnhanceStrength)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = if (modelChangedSinceProcess) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                if (modelChangedSinceProcess) {
                                    Text(
                                        text = "Aplicar",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Intensidade da Limpeza",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    text = "${(cfg.voiceEnhanceStrength * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Slider(
                            value = cfg.voiceEnhanceStrength.coerceIn(0f, 1f),
                            onValueChange = { v -> onRemasterVoice(cfg.voiceEnhancePreset, v, false) },
                            onValueChangeFinished = {
                                onRemasterVoice(cfg.voiceEnhancePreset, cfg.voiceEnhanceStrength, true)
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    val needsDownload = when (selectedModel) {
                        VoiceEnhanceModel.STUDIO_FAST -> !isFastDownloaded
                        VoiceEnhanceModel.ULTRA_48K -> !isUltraDownloaded
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRunVoiceEnhance(selectedModel, cfg.voiceEnhancePreset, cfg.voiceEnhanceStrength)
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (needsDownload) Icons.Rounded.Download else Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (needsDownload) {
                                    "Baixar ${selectedModel.label} e Limpar Voz"
                                } else {
                                    "Limpar Voz com ${selectedModel.label}"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VoiceAiProcessingPortal(
    progress: VoiceAiProgress,
    onCancel: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val smoothProgress by animateFloatAsState(
        targetValue = progress.progress.coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "voiceProgress"
    )
    val infinite = rememberInfiniteTransition(label = "voicePortalAnim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voiceWavePhase"
    )
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voiceBadgeSpin"
    )

    val stageTitle = when (progress.stage) {
        VoiceAiStage.DOWNLOADING_MODEL -> "Baixando ${progress.model.label}"
        VoiceAiStage.DECODING_AUDIO -> "Analisando Áudio"
        VoiceAiStage.ENHANCING_AI -> "Purificando Voz com IA"
        VoiceAiStage.MASTERING -> "Masterizando Estúdio"
        else -> "Processando..."
    }

    val overallFrac = when (progress.stage) {
        VoiceAiStage.DOWNLOADING_MODEL -> smoothProgress
        VoiceAiStage.DECODING_AUDIO -> 0.05f + smoothProgress * 0.15f
        VoiceAiStage.ENHANCING_AI -> 0.20f + smoothProgress * 0.70f
        VoiceAiStage.MASTERING -> 0.90f + smoothProgress * 0.10f
        else -> smoothProgress
    }.coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceHigh,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cy = h * 0.5f
                    val clarity = overallFrac.coerceIn(0f, 1f)
                    val waveColor = lerp(tertiary, primary, clarity)

                    val barCount = 34
                    val spacing = w / (barCount + 1)
                    for (i in 0 until barCount) {
                        val normX = (i.toFloat() / (barCount - 1)) * 2f - 1f
                        val centerEnvelope = (1f - normX * normX).coerceAtLeast(0.12f)
                        val cleanWave = sin((i * 0.42f - phase).toDouble()).toFloat() * 0.5f + 0.5f
                        val noiseJitter = abs(sin((i * 3.7f + phase * 3.1f).toDouble())).toFloat() * (1f - clarity)
                        val amp = (0.18f + cleanWave * 0.62f + noiseJitter * 0.45f) * centerEnvelope
                        val barH = (h * 0.72f * amp).coerceAtLeast(4.dp.toPx())
                        val bx = (i + 1) * spacing
                        drawLine(
                            color = waveColor.copy(alpha = 0.28f + 0.55f * centerEnvelope),
                            start = Offset(bx, cy - barH * 0.5f),
                            end = Offset(bx, cy + barH * 0.5f),
                            strokeWidth = 3.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    val rBase = 26.dp.toPx()
                    val lobes = 10
                    val rotRad = Math.toRadians(spinDeg.toDouble())
                    val badgePath = Path()
                    val pts = 72
                    for (p in 0..pts) {
                        val a = (p.toDouble() / pts) * 2.0 * PI
                        val r = rBase * (1.0 + 0.085 * sin(lobes * a))
                        val px = w * 0.5f + (r * cos(a + rotRad)).toFloat()
                        val py = cy + (r * sin(a + rotRad)).toFloat()
                        if (p == 0) badgePath.moveTo(px, py) else badgePath.lineTo(px, py)
                    }
                    badgePath.close()

                    drawPath(
                        path = badgePath,
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.95f), lerp(primary, tertiary, 0.35f)),
                            center = Offset(w * 0.5f, cy),
                            radius = rBase * 1.2f
                        )
                    )
                    drawPath(
                        path = badgePath,
                        color = Color.White.copy(alpha = 0.35f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stageTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = progress.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${(overallFrac * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = primary
                )
            }

            LinearWavyProgressIndicator(
                progress = { overallFrac },
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCancel)
            ) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceModelBentoCard(
    title: String,
    subtitle: String,
    sizeBadge: String,
    downloaded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onDeleteModel: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 18.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "voiceCardCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "voiceCardBg"
    )
    val safeCorner = corner.coerceAtLeast(6.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = bg,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(safeCorner))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (downloaded) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Text(
                            text = sizeBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (downloaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (onDeleteModel != null) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onDeleteModel)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UltraRamCompatibilityBanner(totalRamMb: Long) {
    val ramGb = (totalRamMb / 1024f).coerceAtLeast(0f)
    val ramLabel = String.format(Locale.US, "%.1f GB", ramGb)
    val (bg, fg, icon, message) = when {
        totalRamMb in 1L..4095L -> Quad(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.WarningAmber,
            "Seu aparelho tem $ramLabel de RAM. O Ultra 48 kHz pode travar ou fechar por memória - recomendamos o Estúdio IA."
        )
        totalRamMb in 4096L..5999L -> Quad(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.Memory,
            "Seu aparelho tem $ramLabel de RAM. O Ultra 48 kHz roda em segundo plano, mas pode demorar mais em vídeos longos."
        )
        else -> Quad(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CheckCircle,
            "Aparelho com $ramLabel de RAM - pronto para o Modo Ultra 48 kHz (remove vozes ao fundo e animais)."
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 3
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun VoicePresetStrip(
    selected: VoiceEnhancePreset,
    onSelect: (VoiceEnhancePreset) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(VoiceEnhancePreset.entries, key = { it.name }) { preset ->
            val isSel = preset == selected
            val corner by animateDpAsState(
                targetValue = if (isSel) 12.dp else 18.dp,
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
                label = "vpCorner"
            )
            val bg by animateColorAsState(
                targetValue = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "vpBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "vpFg"
            )
            val icon: ImageVector = when (preset) {
                VoiceEnhancePreset.PODCAST_STUDIO -> Icons.Rounded.Mic
                VoiceEnhancePreset.NATURAL_VOICE -> Icons.Rounded.Headphones
                VoiceEnhancePreset.EXTREME_CLEAN -> Icons.Rounded.Verified
                VoiceEnhancePreset.GAMEPLAY_MIC -> Icons.Rounded.SportsEsports
            }
            val safeCorner = corner.coerceAtLeast(4.dp)

            Surface(
                shape = RoundedCornerShape(safeCorner),
                color = bg,
                border = if (!isSel) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)) else null,
                modifier = Modifier
                    .clip(RoundedCornerShape(safeCorner))
                    .clickable { onSelect(preset) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
