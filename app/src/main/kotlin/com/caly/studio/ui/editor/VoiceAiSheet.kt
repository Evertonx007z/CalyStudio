package com.caly.studio.ui.editor

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.core.designsystem.CalyIcons
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.media.CalyVoiceAiEngine
import com.caly.studio.engine.media.VoiceAiProgress
import com.caly.studio.engine.media.VoiceAiStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class VoiceAiPanelMode {
    PROCESSING,
    CELEBRATING,
    READY
}

private enum class VoiceReadySubTab {
    COMPARE,
    CONFIG
}

private object StudioChimePlayer {
    private const val SAMPLE_RATE = 44_100
    private val scope = CoroutineScope(Dispatchers.IO)

    fun playCompletionChime() {
        scope.launch {
            runCatching {
                val durationSec = 0.72
                val totalSamples = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(totalSamples)
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                val noteStarts = doubleArrayOf(0.0, 0.068, 0.136, 0.210)
                val noteDecays = doubleArrayOf(6.8, 6.2, 5.4, 4.2)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var sample = 0.0
                    for (n in notes.indices) {
                        val dt = t - noteStarts[n]
                        if (dt >= 0.0) {
                            val attack = (dt / 0.008).coerceAtMost(1.0)
                            val env = attack * exp(-dt * noteDecays[n])
                            val freq = notes[n]
                            val fundamental = sin(2.0 * PI * freq * dt)
                            val harmonic = 0.24 * sin(2.0 * PI * (freq * 2.0) * dt) * exp(-dt * 9.0)
                            val shimmer = 0.08 * sin(2.0 * PI * (freq * 3.0) * dt) * exp(-dt * 14.0)
                            sample += (fundamental + harmonic + shimmer) * env
                        }
                    }
                    val tailFade = if (t > durationSec - 0.06) {
                        ((durationSec - t) / 0.06).coerceIn(0.0, 1.0)
                    } else {
                        1.0
                    }
                    val scaled = (sample * 0.20 * tailFade).coerceIn(-0.92, 0.92)
                    pcm[i] = (scaled * 32767.0).toInt().toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    delay((durationSec * 1000).toLong() + 80L)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }
}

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
    onDisableVoiceEnhance: () -> Unit,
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
    val isCelebratingThisClip = voiceAiProgress.clipId == clip.id &&
        voiceAiProgress.stage == VoiceAiStage.COMPLETED
    val isFailed = voiceAiProgress.clipId == clip.id && voiceAiProgress.stage == VoiceAiStage.FAILED
    val hasProcessedAudio = cfg.voiceEnhanceEnabled &&
        !cfg.enhancedAudioPath.isNullOrBlank() &&
        File(cfg.enhancedAudioPath!!).exists()
    val modelChangedSinceProcess = hasProcessedAudio && selectedModel != cfg.voiceEnhanceModel
    var readySubTab by remember(clip.id, hasProcessedAudio) {
        mutableStateOf(VoiceReadySubTab.COMPARE)
    }

    val panelMode = when {
        isProcessingThisClip -> VoiceAiPanelMode.PROCESSING
        isCelebratingThisClip -> VoiceAiPanelMode.CELEBRATING
        else -> VoiceAiPanelMode.READY
    }

    AnimatedContent(
        targetState = panelMode,
        transitionSpec = {
            (scaleIn(initialScale = 0.94f, animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)) + fadeIn(tween(220))) togetherWith
                (scaleOut(targetScale = 0.96f) + fadeOut(tween(160)))
        },
        label = "voiceAiStageSwap"
    ) { mode ->
        when (mode) {
            VoiceAiPanelMode.PROCESSING -> {
                VoiceAiProcessingPortal(
                    progress = voiceAiProgress,
                    onCancel = onCancelVoiceEnhance
                )
            }
            VoiceAiPanelMode.CELEBRATING -> {
                VoiceAiCelebrationPortal(
                    model = voiceAiProgress.model,
                    preset = cfg.voiceEnhancePreset,
                    hapticEnabled = prefs.hapticFeedbackEnabled,
                    onFinished = {
                        readySubTab = VoiceReadySubTab.COMPARE
                        onDismissVoiceAiStatus()
                    }
                )
            }
            VoiceAiPanelMode.READY -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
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

                    if (hasProcessedAudio) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VoiceAbSegmentPill(
                                    label = "Comparar",
                                    icon = Icons.Rounded.Verified,
                                    selected = readySubTab == VoiceReadySubTab.COMPARE,
                                    onClick = {
                                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        readySubTab = VoiceReadySubTab.COMPARE
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                VoiceAbSegmentPill(
                                    label = "Modelo & Presets",
                                    icon = CalyIcons.VoiceAi,
                                    selected = readySubTab == VoiceReadySubTab.CONFIG,
                                    onClick = {
                                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        readySubTab = VoiceReadySubTab.CONFIG
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = readySubTab,
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                            },
                            label = "voiceReadySubTab"
                        ) { tab ->
                            when (tab) {
                                VoiceReadySubTab.COMPARE -> {
                                    VoiceAiCompletedHeroCard(
                                        model = cfg.voiceEnhanceModel,
                                        preset = cfg.voiceEnhancePreset,
                                        strength = cfg.voiceEnhanceStrength,
                                        showingClean = !cfg.voiceEnhanceBypassCompare,
                                        onSelectCleanMode = { wantClean ->
                                            if (wantClean == cfg.voiceEnhanceBypassCompare) {
                                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleBeforeAfter()
                                            }
                                        },
                                        onStrengthChange = { v -> onRemasterVoice(cfg.voiceEnhancePreset, v, false) },
                                        onStrengthFinished = { onRemasterVoice(cfg.voiceEnhancePreset, cfg.voiceEnhanceStrength, true) },
                                        onDisable = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDisableVoiceEnhance()
                                        }
                                    )
                                }
                                VoiceReadySubTab.CONFIG -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 250.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        VoiceSectionHeader(
                                            title = "MODO DE LIMPEZA",
                                            badge = "Offline no aparelho"
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            VoiceModelBentoCard(
                                                title = VoiceEnhanceModel.STUDIO_FAST.label,
                                                specTag = "Leve",
                                                subtitle = "Limpa ruídos - qualquer celular",
                                                sizeBadge = if (isFastDownloaded) "Pronto" else "1.4 MB",
                                                downloaded = isFastDownloaded,
                                                selected = selectedModel == VoiceEnhanceModel.STUDIO_FAST,
                                                onClick = {
                                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedModel = VoiceEnhanceModel.STUDIO_FAST
                                                },
                                                onDeleteModel = if (isFastDownloaded) {
                                                    {
                                                        onDeleteModel(VoiceEnhanceModel.STUDIO_FAST)
                                                        modelCheckNonce++
                                                    }
                                                } else null,
                                                modifier = Modifier.weight(1f)
                                            )
                                            VoiceModelBentoCard(
                                                title = VoiceEnhanceModel.ULTRA_48K.label,
                                                specTag = "Máxima",
                                                subtitle = "Isola vozes ao fundo e animais",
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

                                        VoicePresetBentoSection(
                                            selected = cfg.voiceEnhancePreset,
                                            onSelect = { nextPreset ->
                                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRemasterVoice(nextPreset, cfg.voiceEnhanceStrength, true)
                                            }
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (modelChangedSinceProcess) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(18.dp))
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
                                                    imageVector = if (modelChangedSinceProcess) CalyIcons.VoiceAi else Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    tint = if (modelChangedSinceProcess) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(Modifier.width(7.dp))
                                                Text(
                                                    text = if (modelChangedSinceProcess) {
                                                        "Aplicar ${selectedModel.label}"
                                                    } else {
                                                        "Reprocessar com ${selectedModel.label}"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (modelChangedSinceProcess) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 285.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            VoiceSectionHeader(
                                title = "MODO DE LIMPEZA",
                                badge = "Offline no aparelho"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VoiceModelBentoCard(
                                    title = VoiceEnhanceModel.STUDIO_FAST.label,
                                    specTag = "Leve",
                                    subtitle = "Limpa ruídos - qualquer celular",
                                    sizeBadge = if (isFastDownloaded) "Pronto" else "1.4 MB",
                                    downloaded = isFastDownloaded,
                                    selected = selectedModel == VoiceEnhanceModel.STUDIO_FAST,
                                    onClick = {
                                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedModel = VoiceEnhanceModel.STUDIO_FAST
                                    },
                                    onDeleteModel = if (isFastDownloaded) {
                                        {
                                            onDeleteModel(VoiceEnhanceModel.STUDIO_FAST)
                                            modelCheckNonce++
                                        }
                                    } else null,
                                    modifier = Modifier.weight(1f)
                                )
                                VoiceModelBentoCard(
                                    title = VoiceEnhanceModel.ULTRA_48K.label,
                                    specTag = "Máxima",
                                    subtitle = "Isola vozes ao fundo e animais",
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

                            VoicePresetBentoSection(
                                selected = cfg.voiceEnhancePreset,
                                onSelect = { nextPreset ->
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRemasterVoice(nextPreset, cfg.voiceEnhanceStrength, true)
                                }
                            )

                            val needsDownload = when (selectedModel) {
                                VoiceEnhanceModel.STUDIO_FAST -> !isFastDownloaded
                                VoiceEnhanceModel.ULTRA_48K -> !isUltraDownloaded
                            }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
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
                                        imageVector = if (needsDownload) Icons.Rounded.Download else CalyIcons.VoiceAi,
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
    }
}

@Composable
private fun VoiceAiCelebrationPortal(
    model: VoiceEnhanceModel,
    preset: VoiceEnhancePreset,
    hapticEnabled: Boolean,
    onFinished: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val sealScale = remember { Animatable(0.32f) }
    val checkDraw = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "voiceCelebrateSpin")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "celebrateSpin"
    )

    LaunchedEffect(Unit) {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        StudioChimePlayer.playCompletionChime()
        launch {
            sealScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 360f)
            )
        }
        launch {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(140L)
            checkDraw.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(180L)
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320)
            )
        }
        delay(1750L)
        onFinished()
    }

    val particles = remember {
        List(18) { idx ->
            val angle = (idx.toDouble() / 18.0) * 2.0 * PI + if (idx % 2 == 0) 0.08 else -0.06
            val dist = if (idx % 3 == 0) 1.0f else if (idx % 2 == 0) 0.78f else 0.58f
            val radius = if (idx % 3 == 0) 3.4f else 2.3f
            Triple(angle, dist, radius)
        }
    }

    val badgePath = remember { Path() }
    val checkFullPath = remember { Path() }
    val checkSegmentPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = surfaceHigh,
        border = BorderStroke(1.5.dp, primary.copy(alpha = 0.48f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onFinished)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val burst = burstProgress.value
                    val s = sealScale.value

                    val ring1Radius = (28.dp.toPx() + 58.dp.toPx() * burst)
                    val ring1Alpha = ((1f - burst) * 0.55f).coerceIn(0f, 1f)
                    drawCircle(
                        color = primary.copy(alpha = ring1Alpha),
                        radius = ring1Radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (3.dp.toPx() * (1f - burst * 0.65f)).coerceAtLeast(1f))
                    )

                    val delayedBurst = ((burst - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    if (delayedBurst > 0f) {
                        val ring2Radius = (24.dp.toPx() + 74.dp.toPx() * delayedBurst)
                        val ring2Alpha = ((1f - delayedBurst) * 0.36f).coerceIn(0f, 1f)
                        drawCircle(
                            color = tertiary.copy(alpha = ring2Alpha),
                            radius = ring2Radius,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }

                    val maxReach = 62.dp.toPx()
                    val particleFade = (1f - (burst * 1.1f).coerceAtMost(1f)).coerceIn(0f, 1f)
                    if (particleFade > 0.01f) {
                        for (i in particles.indices) {
                            val (angle, distFactor, dotDp) = particles[i]
                            val travel = (20.dp.toPx() + maxReach * distFactor * burst)
                            val px = cx + (cos(angle) * travel).toFloat()
                            val py = cy + (sin(angle) * travel).toFloat()
                            val dotColor = if (i % 2 == 0) primary else tertiary
                            drawCircle(
                                color = dotColor.copy(alpha = particleFade * 0.9f),
                                radius = dotDp.dp.toPx() * (0.5f + 0.5f * particleFade),
                                center = Offset(px, py)
                            )
                        }
                    }

                    val rBase = 33.dp.toPx() * s
                    val lobes = 10
                    val rotRad = Math.toRadians(spinDeg.toDouble())
                    badgePath.reset()
                    val pts = 72
                    for (p in 0..pts) {
                        val a = (p.toDouble() / pts) * 2.0 * PI
                        val r = rBase * (1.0 + 0.085 * sin(lobes * a))
                        val px = cx + (r * cos(a + rotRad)).toFloat()
                        val py = cy + (r * sin(a + rotRad)).toFloat()
                        if (p == 0) badgePath.moveTo(px, py) else badgePath.lineTo(px, py)
                    }
                    badgePath.close()

                    drawPath(
                        path = badgePath,
                        brush = Brush.radialGradient(
                            colors = listOf(primary, lerp(primary, tertiary, 0.28f)),
                            center = Offset(cx, cy),
                            radius = (rBase * 1.35f).coerceAtLeast(1f)
                        )
                    )
                    drawPath(
                        path = badgePath,
                        color = Color.White.copy(alpha = 0.32f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    val cProg = checkDraw.value
                    if (cProg > 0.01f) {
                        val cs = 15.dp.toPx() * s
                        checkFullPath.reset()
                        checkFullPath.moveTo(cx - cs * 0.72f, cy + cs * 0.04f)
                        checkFullPath.lineTo(cx - cs * 0.16f, cy + cs * 0.58f)
                        checkFullPath.lineTo(cx + cs * 0.78f, cy - cs * 0.52f)
                        pathMeasure.setPath(checkFullPath, false)
                        checkSegmentPath.reset()
                        pathMeasure.getSegment(0f, pathMeasure.length * cProg, checkSegmentPath, true)
                        drawPath(
                            path = checkSegmentPath,
                            color = onPrimary,
                            style = Stroke(
                                width = 3.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
            ) {
                Text(
                    text = "Voz Purificada!",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${model.label} · ${preset.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = "Toque para ajustar ou comparar Antes e Depois",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VoiceAiCompletedHeroCard(
    model: VoiceEnhanceModel,
    preset: VoiceEnhancePreset,
    strength: Float,
    showingClean: Boolean,
    onSelectCleanMode: (Boolean) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onStrengthFinished: () -> Unit,
    onDisable: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val cardBg by animateColorAsState(
        targetValue = if (showingClean) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "completedHeroBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (showingClean) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "completedHeroBorder"
    )
    val titleColor by animateColorAsState(
        targetValue = if (showingClean) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "completedHeroTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (showingClean) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "completedHeroSub"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.3.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (showingClean) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showingClean) Icons.Rounded.Verified else Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (showingClean) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showingClean) "Voz Purificada" else "Ouvindo Original",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (showingClean) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ) {
                            Text(
                                text = if (showingClean) "Concluído" else "Antes",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = if (showingClean) titleColor else subColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${model.label} · ${preset.label} · ${(strength * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f))
                        .clickable(onClick = onDisable),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VoiceAbSegmentPill(
                        label = "Original (Antes)",
                        icon = Icons.Rounded.GraphicEq,
                        selected = !showingClean,
                        onClick = { onSelectCleanMode(false) },
                        modifier = Modifier.weight(1f)
                    )
                    VoiceAbSegmentPill(
                        label = "Voz IA (Depois)",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = showingClean,
                        onClick = { onSelectCleanMode(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Intensidade da Limpeza",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = subColor
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = "${(strength * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Slider(
                    value = strength.coerceIn(0f, 1f),
                    onValueChange = onStrengthChange,
                    onValueChangeFinished = onStrengthFinished,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun VoiceAbSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "abSegBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "abSegFg"
    )
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceSectionHeader(
    title: String,
    badge: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        AnimatedContent(
            targetState = badge,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "voiceHeaderBadge"
        ) { currentBadge ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
            ) {
                Text(
                    text = currentBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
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
        VoiceAiStage.ENHANCING_AI -> "Purificando Voz (${progress.model.label})"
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
                    imageVector = CalyIcons.VoiceAi,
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
    specTag: String,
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
        targetValue = if (selected) 15.dp else 20.dp,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "voiceCardCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "voiceCardBg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "voiceCardTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "voiceCardSub"
    )
    val safeCorner = corner.coerceAtLeast(6.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = bg,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            }
        ),
        modifier = modifier
            .clip(RoundedCornerShape(safeCorner))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onDeleteModel != null) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = subColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onDeleteModel)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = specTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = titleColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (downloaded) {
                        if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        }
                    } else {
                        if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    }
                ) {
                    Text(
                        text = sizeBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        ),
                        color = if (downloaded) {
                            if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                        } else {
                            subColor
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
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
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.WarningAmber,
            "Seu aparelho tem $ramLabel de memória. O modo Voz de Estúdio pode travar - recomendamos o Voz Clara."
        )
        totalRamMb in 4096L..5999L -> Quad(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.82f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.Memory,
            "Seu aparelho tem $ramLabel de memória. O modo Voz de Estúdio funciona, mas pode levar mais tempo em vídeos longos."
        )
        else -> Quad(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurface,
            Icons.Rounded.CheckCircle,
            "Aparelho com $ramLabel de memória - pronto para Voz de Estúdio (isola vozes ao fundo e animais)."
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.14f)),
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

private data class VoicePresetVisual(
    val preset: VoiceEnhancePreset,
    val icon: ImageVector,
    val subtitle: String,
    val dspSpec: String
)

private fun presetVisualFor(preset: VoiceEnhancePreset): VoicePresetVisual = when (preset) {
    VoiceEnhancePreset.PODCAST_STUDIO -> VoicePresetVisual(
        preset = preset,
        icon = Icons.Rounded.Mic,
        subtitle = "Som encorpado",
        dspSpec = "Voz presente e quente de estúdio"
    )
    VoiceEnhancePreset.NATURAL_VOICE -> VoicePresetVisual(
        preset = preset,
        icon = Icons.Rounded.Headphones,
        subtitle = "Timbre fiel",
        dspSpec = "Limpa mantendo sua voz natural"
    )
    VoiceEnhancePreset.EXTREME_CLEAN -> VoicePresetVisual(
        preset = preset,
        icon = Icons.Rounded.Verified,
        subtitle = "Corte forte",
        dspSpec = "Remove ruídos pesados de fundo"
    )
    VoiceEnhancePreset.GAMEPLAY_MIC -> VoicePresetVisual(
        preset = preset,
        icon = Icons.Rounded.SportsEsports,
        subtitle = "Voz e headset",
        dspSpec = "Clareza para microfone de headset"
    )
}

@Composable
private fun VoicePresetBentoSection(
    selected: VoiceEnhancePreset,
    onSelect: (VoiceEnhancePreset) -> Unit
) {
    val activeSpec = remember(selected) { presetVisualFor(selected).dspSpec }
    val row1 = remember { listOf(presetVisualFor(VoiceEnhancePreset.PODCAST_STUDIO), presetVisualFor(VoiceEnhancePreset.NATURAL_VOICE)) }
    val row2 = remember { listOf(presetVisualFor(VoiceEnhancePreset.EXTREME_CLEAN), presetVisualFor(VoiceEnhancePreset.GAMEPLAY_MIC)) }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        VoiceSectionHeader(
            title = "ESTILO DE VOZ",
            badge = activeSpec
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row1.forEach { item ->
                VoicePresetBentoCard(
                    item = item,
                    selected = item.preset == selected,
                    onClick = { onSelect(item.preset) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row2.forEach { item ->
                VoicePresetBentoCard(
                    item = item,
                    selected = item.preset == selected,
                    onClick = { onSelect(item.preset) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VoicePresetBentoCard(
    item: VoicePresetVisual,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 19.dp,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "vpCardCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "vpCardBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "vpCardFg"
    )
    val subFg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "vpCardSubFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "vpIconBg"
    )
    val safeCorner = corner.coerceAtLeast(6.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = bg,
        border = if (!selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
        } else {
            null
        },
        modifier = modifier
            .clip(RoundedCornerShape(safeCorner))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = item.preset.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = subFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(
                visible = selected,
                enter = scaleIn(initialScale = 0.5f) + fadeIn(),
                exit = scaleOut(targetScale = 0.5f) + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
