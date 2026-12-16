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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.Refresh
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
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.engine.media.CalyImageAiEngine
import com.caly.studio.engine.media.ImageAiProgress
import com.caly.studio.engine.media.ImageAiStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ImageAiPanelMode {
    PROCESSING,
    CELEBRATING,
    READY
}

private enum class ImageReadySubTab {
    COMPARE,
    CONFIG
}

private object ImageStudioChimePlayer {
    private const val SAMPLE_RATE = 44_100
    private val scope = CoroutineScope(Dispatchers.IO)

    fun playCrystalChime() {
        scope.launch {
            runCatching {
                val durationSec = 0.84
                val totalSamples = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(totalSamples)
                val notes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66, 1479.98)
                val starts = doubleArrayOf(0.0, 0.058, 0.118, 0.184, 0.258)
                val decays = doubleArrayOf(7.2, 6.4, 5.6, 4.6, 3.9)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var sample = 0.0
                    for (n in notes.indices) {
                        val dt = t - starts[n]
                        if (dt >= 0.0) {
                            val attack = (dt / 0.006).coerceAtMost(1.0)
                            val env = attack * exp(-dt * decays[n])
                            val f = notes[n]
                            val body = sin(2.0 * PI * f * dt)
                            val bell = 0.28 * sin(2.0 * PI * (f * 2.0) * dt) * exp(-dt * 8.5)
                            val sparkle = 0.11 * sin(2.0 * PI * (f * 3.0) * dt) * exp(-dt * 15.0)
                            sample += (body + bell + sparkle) * env
                        }
                    }
                    val tailFade = if (t > durationSec - 0.07) {
                        ((durationSec - t) / 0.07).coerceIn(0.0, 1.0)
                    } else {
                        1.0
                    }
                    val scaled = (sample * 0.18 * tailFade).coerceIn(-0.92, 0.92)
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
internal fun ImageAiInspectorBody(
    clip: Clip,
    hardwareProfile: HardwareProfile?,
    imageAiProgress: ImageAiProgress,
    onRunImageEnhance: (ImageEnhanceModel, ImageEnhancePreset, ImageScaleFactor, Float) -> Unit,
    onCancelImageEnhance: () -> Unit,
    onDismissImageAiStatus: () -> Unit,
    onRemasterImage: (ImageEnhancePreset, Float, Boolean) -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onDisableImageEnhance: () -> Unit,
    onDeleteModel: (ImageEnhanceModel) -> Unit,
    onOpenFullCompare: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    val cfg = clip.imageConfig

    var selectedModel by remember(clip.id, cfg.enhanceModel) { mutableStateOf(cfg.enhanceModel) }
    var selectedScale by remember(clip.id, cfg.scaleFactor) { mutableStateOf(cfg.scaleFactor) }
    var modelCheckNonce by remember { mutableIntStateOf(0) }

    val isFastDownloaded = remember(modelCheckNonce, imageAiProgress.stage) {
        CalyImageAiEngine.isModelDownloaded(context, ImageEnhanceModel.FAST_V3)
    }
    val isUltraDownloaded = remember(modelCheckNonce, imageAiProgress.stage) {
        CalyImageAiEngine.isModelDownloaded(context, ImageEnhanceModel.ULTRA_PLKSR)
    }
    val isArtDownloaded = remember(modelCheckNonce, imageAiProgress.stage) {
        CalyImageAiEngine.isModelDownloaded(context, ImageEnhanceModel.ANIME_ART_6B)
    }

    val isProcessingThisClip = imageAiProgress.clipId == clip.id && (
        imageAiProgress.stage == ImageAiStage.DOWNLOADING_MODEL ||
            imageAiProgress.stage == ImageAiStage.PREPARING_IMAGE ||
            imageAiProgress.stage == ImageAiStage.ENHANCING_AI ||
            imageAiProgress.stage == ImageAiStage.FINISHING
        )
    val isCelebratingThisClip = imageAiProgress.clipId == clip.id &&
        imageAiProgress.stage == ImageAiStage.COMPLETED
    val isFailed = imageAiProgress.clipId == clip.id && imageAiProgress.stage == ImageAiStage.FAILED
    val hasProcessedImage = cfg.enhanceEnabled &&
        !cfg.enhancedImagePath.isNullOrBlank() &&
        File(cfg.enhancedImagePath!!).exists()
    val configChangedSinceProcess = hasProcessedImage &&
        (selectedModel != cfg.enhanceModel || selectedScale != cfg.scaleFactor)

    var readySubTab by remember(clip.id, hasProcessedImage) {
        mutableStateOf(ImageReadySubTab.COMPARE)
    }

    val estTarget = remember(clip.width, clip.height, selectedScale, hardwareProfile) {
        CalyImageAiEngine.computeTargetDimensions(clip.width, clip.height, selectedScale, hardwareProfile)
    }

    val panelMode = when {
        isProcessingThisClip -> ImageAiPanelMode.PROCESSING
        isCelebratingThisClip -> ImageAiPanelMode.CELEBRATING
        else -> ImageAiPanelMode.READY
    }

    AnimatedContent(
        targetState = panelMode,
        transitionSpec = {
            (scaleIn(initialScale = 0.94f, animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)) + fadeIn(tween(220))) togetherWith
                (scaleOut(targetScale = 0.96f) + fadeOut(tween(160)))
        },
        label = "imageAiStageSwap"
    ) { mode ->
        when (mode) {
            ImageAiPanelMode.PROCESSING -> {
                ImageAiProcessingPortal(
                    progress = imageAiProgress,
                    onCancel = onCancelImageEnhance
                )
            }
            ImageAiPanelMode.CELEBRATING -> {
                ImageAiCelebrationPortal(
                    model = imageAiProgress.model,
                    resolutionBadge = imageAiProgress.detail.ifBlank { "${estTarget.first}x${estTarget.second}" },
                    hapticEnabled = prefs.hapticFeedbackEnabled,
                    onFinished = {
                        readySubTab = ImageReadySubTab.COMPARE
                        onDismissImageAiStatus()
                    }
                )
            }
            ImageAiPanelMode.READY -> {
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
                                    text = imageAiProgress.detail.ifBlank { "Erro ao melhorar foto" },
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
                                        .clickable(onClick = onDismissImageAiStatus)
                                )
                            }
                        }
                    }

                    if (hasProcessedImage) {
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
                                ImageSegmentPill(
                                    label = "Comparar",
                                    icon = Icons.Rounded.Compare,
                                    selected = readySubTab == ImageReadySubTab.COMPARE,
                                    onClick = {
                                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        readySubTab = ImageReadySubTab.COMPARE
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ImageSegmentPill(
                                    label = "Modelo & Estilo",
                                    icon = CalyIcons.ImageUpscaleAi,
                                    selected = readySubTab == ImageReadySubTab.CONFIG,
                                    onClick = {
                                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        readySubTab = ImageReadySubTab.CONFIG
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = readySubTab,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                            label = "imageReadySubTab"
                        ) { tab ->
                            when (tab) {
                                ImageReadySubTab.COMPARE -> {
                                    ImageAiCompletedHeroCard(
                                        clip = clip,
                                        showingEnhanced = !cfg.bypassCompare,
                                        onSelectEnhancedMode = { wantEnhanced ->
                                            if (wantEnhanced == cfg.bypassCompare) {
                                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleBeforeAfter()
                                            }
                                        },
                                        onOpenFullCompare = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onOpenFullCompare()
                                        },
                                        onStrengthChange = { v -> onRemasterImage(cfg.enhancePreset, v, false) },
                                        onStrengthFinished = { onRemasterImage(cfg.enhancePreset, cfg.enhanceStrength, true) },
                                        onDisable = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDisableImageEnhance()
                                        }
                                    )
                                }
                                ImageReadySubTab.CONFIG -> {
                                    ImageAiConfigSection(
                                        selectedModel = selectedModel,
                                        selectedScale = selectedScale,
                                        selectedPreset = cfg.enhancePreset,
                                        sourceW = clip.width,
                                        sourceH = clip.height,
                                        targetW = estTarget.first,
                                        targetH = estTarget.second,
                                        isFastDownloaded = isFastDownloaded,
                                        isUltraDownloaded = isUltraDownloaded,
                                        isArtDownloaded = isArtDownloaded,
                                        hardwareProfile = hardwareProfile,
                                        hasProcessed = true,
                                        configChanged = configChangedSinceProcess,
                                        onSelectModel = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedModel = it
                                        },
                                        onDeleteModel = {
                                            onDeleteModel(it)
                                            modelCheckNonce++
                                        },
                                        onSelectScale = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedScale = it
                                        },
                                        onSelectPreset = { nextPreset ->
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRemasterImage(nextPreset, cfg.enhanceStrength, true)
                                        },
                                        onRun = {
                                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onRunImageEnhance(selectedModel, cfg.enhancePreset, selectedScale, cfg.enhanceStrength)
                                        },
                                        maxHeightDp = 250
                                    )
                                }
                            }
                        }
                    } else {
                        ImageAiConfigSection(
                            selectedModel = selectedModel,
                            selectedScale = selectedScale,
                            selectedPreset = cfg.enhancePreset,
                            sourceW = clip.width,
                            sourceH = clip.height,
                            targetW = estTarget.first,
                            targetH = estTarget.second,
                            isFastDownloaded = isFastDownloaded,
                            isUltraDownloaded = isUltraDownloaded,
                            isArtDownloaded = isArtDownloaded,
                            hardwareProfile = hardwareProfile,
                            hasProcessed = false,
                            configChanged = false,
                            onSelectModel = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedModel = it
                            },
                            onDeleteModel = {
                                onDeleteModel(it)
                                modelCheckNonce++
                            },
                            onSelectScale = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedScale = it
                            },
                            onSelectPreset = { nextPreset ->
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRemasterImage(nextPreset, cfg.enhanceStrength, true)
                            },
                            onRun = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRunImageEnhance(selectedModel, cfg.enhancePreset, selectedScale, cfg.enhanceStrength)
                            },
                            maxHeightDp = 290
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageAiConfigSection(
    selectedModel: ImageEnhanceModel,
    selectedScale: ImageScaleFactor,
    selectedPreset: ImageEnhancePreset,
    sourceW: Int,
    sourceH: Int,
    targetW: Int,
    targetH: Int,
    isFastDownloaded: Boolean,
    isUltraDownloaded: Boolean,
    isArtDownloaded: Boolean,
    hardwareProfile: HardwareProfile?,
    hasProcessed: Boolean,
    configChanged: Boolean,
    onSelectModel: (ImageEnhanceModel) -> Unit,
    onDeleteModel: (ImageEnhanceModel) -> Unit,
    onSelectScale: (ImageScaleFactor) -> Unit,
    onSelectPreset: (ImageEnhancePreset) -> Unit,
    onRun: () -> Unit,
    maxHeightDp: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        ImageSectionHeader(
            title = "MODO DE MELHORIA",
            badge = "Offline no aparelho"
        )

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ImageModelBentoCard(
                    title = ImageEnhanceModel.FAST_V3.label,
                    tag = "Leve",
                    description = "Melhora fotos comuns em segundos",
                    sizeBadge = if (isFastDownloaded) "Pronto" else "4.6 MB",
                    downloaded = isFastDownloaded,
                    selected = selectedModel == ImageEnhanceModel.FAST_V3,
                    onClick = { onSelectModel(ImageEnhanceModel.FAST_V3) },
                    onDeleteModel = if (isFastDownloaded) { { onDeleteModel(ImageEnhanceModel.FAST_V3) } } else null,
                    modifier = Modifier.weight(1f)
                )
                ImageModelBentoCard(
                    title = ImageEnhanceModel.ULTRA_PLKSR.label,
                    tag = "Estúdio",
                    description = "Máximo detalhe em fotos reais",
                    sizeBadge = if (isUltraDownloaded) "Pronto" else "28.3 MB",
                    downloaded = isUltraDownloaded,
                    selected = selectedModel == ImageEnhanceModel.ULTRA_PLKSR,
                    onClick = { onSelectModel(ImageEnhanceModel.ULTRA_PLKSR) },
                    onDeleteModel = if (isUltraDownloaded) { { onDeleteModel(ImageEnhanceModel.ULTRA_PLKSR) } } else null,
                    modifier = Modifier.weight(1f)
                )
            }
            ImageModelBentoCard(
                title = ImageEnhanceModel.ANIME_ART_6B.label,
                tag = "Gráfico",
                description = "Deixa logos, prints, adesivos e desenhos super limpos",
                sizeBadge = if (isArtDownloaded) "Pronto" else "17.1 MB",
                downloaded = isArtDownloaded,
                selected = selectedModel == ImageEnhanceModel.ANIME_ART_6B,
                onClick = { onSelectModel(ImageEnhanceModel.ANIME_ART_6B) },
                onDeleteModel = if (isArtDownloaded) { { onDeleteModel(ImageEnhanceModel.ANIME_ART_6B) } } else null,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(visible = selectedModel != ImageEnhanceModel.FAST_V3) {
            ImageRamBanner(
                model = selectedModel,
                totalRamMb = hardwareProfile?.totalRamMb ?: 0L
            )
        }

        ImageSectionHeader(
            title = "AUMENTO DE RESOLUÇÃO",
            badge = "${sourceW}x${sourceH} -> ${targetW}x${targetH}"
        )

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
                ImageSegmentPill(
                    label = "2x Alta Nitidez",
                    icon = Icons.Rounded.HighQuality,
                    selected = selectedScale == ImageScaleFactor.X2,
                    onClick = { onSelectScale(ImageScaleFactor.X2) },
                    modifier = Modifier.weight(1f)
                )
                ImageSegmentPill(
                    label = "4x Ultra HD",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = selectedScale == ImageScaleFactor.X4,
                    onClick = { onSelectScale(ImageScaleFactor.X4) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ImagePresetBentoSection(
            selected = selectedPreset,
            onSelect = onSelectPreset
        )

        val needsDownload = when (selectedModel) {
            ImageEnhanceModel.FAST_V3 -> !isFastDownloaded
            ImageEnhanceModel.ULTRA_PLKSR -> !isUltraDownloaded
            ImageEnhanceModel.ANIME_ART_6B -> !isArtDownloaded
        }
        val primaryCta = !hasProcessed || configChanged

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (primaryCta) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onRun)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = when {
                        needsDownload -> Icons.Rounded.Download
                        primaryCta -> CalyIcons.ImageUpscaleAi
                        else -> Icons.Rounded.Refresh
                    },
                    contentDescription = null,
                    tint = if (primaryCta) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        needsDownload -> "Baixar ${selectedModel.label} e Melhorar"
                        hasProcessed && configChanged -> "Aplicar ${selectedModel.label} (${selectedScale.label})"
                        hasProcessed -> "Reprocessar com ${selectedModel.label}"
                        else -> "Melhorar Foto (${selectedScale.label})"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (primaryCta) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ImageAiCompletedHeroCard(
    clip: Clip,
    showingEnhanced: Boolean,
    onSelectEnhancedMode: (Boolean) -> Unit,
    onOpenFullCompare: () -> Unit,
    onStrengthChange: (Float) -> Unit,
    onStrengthFinished: () -> Unit,
    onDisable: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val cfg = clip.imageConfig
    val resText = if (cfg.sourceWidth > 0 && cfg.outputWidth > 0) {
        "${cfg.sourceWidth}x${cfg.sourceHeight} -> ${cfg.outputWidth}x${cfg.outputHeight}"
    } else {
        cfg.scaleFactor.label
    }

    val cardBg by animateColorAsState(
        targetValue = if (showingEnhanced) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgHeroBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (showingEnhanced) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgHeroBorder"
    )
    val titleColor by animateColorAsState(
        targetValue = if (showingEnhanced) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgHeroTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (showingEnhanced) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgHeroSub"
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
            verticalArrangement = Arrangement.spacedBy(9.dp)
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
                            if (showingEnhanced) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showingEnhanced) Icons.Rounded.Verified else Icons.Rounded.Image,
                        contentDescription = null,
                        tint = if (showingEnhanced) {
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
                            text = if (showingEnhanced) "Foto Melhorada" else "Vendo Original",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (showingEnhanced) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ) {
                            Text(
                                text = cfg.scaleFactor.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = if (showingEnhanced) titleColor else subColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${cfg.enhanceModel.label} · $resText",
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
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenFullCompare)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Comparar Antes e Depois em Tela Cheia",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false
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
                    ImageSegmentPill(
                        label = "Original (Antes)",
                        icon = Icons.Rounded.Image,
                        selected = !showingEnhanced,
                        onClick = { onSelectEnhancedMode(false) },
                        modifier = Modifier.weight(1f)
                    )
                    ImageSegmentPill(
                        label = "Melhorada (IA)",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = showingEnhanced,
                        onClick = { onSelectEnhancedMode(true) },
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
                        text = "Intensidade da Melhoria",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = subColor
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = "${(cfg.enhanceStrength * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Slider(
                    value = cfg.enhanceStrength.coerceIn(0f, 1f),
                    onValueChange = onStrengthChange,
                    onValueChangeFinished = onStrengthFinished,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImageAiProcessingPortal(
    progress: ImageAiProgress,
    onCancel: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val smoothProgress by animateFloatAsState(
        targetValue = progress.progress.coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "imgAiProgress"
    )
    val infinite = rememberInfiniteTransition(label = "imgPortalAnim")
    val scanSweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanSweep"
    )
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lensSpin"
    )
    val shimmerPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )

    val stageTitle = when (progress.stage) {
        ImageAiStage.DOWNLOADING_MODEL -> "Baixando ${progress.model.label}"
        ImageAiStage.PREPARING_IMAGE -> "Preparando Imagem"
        ImageAiStage.ENHANCING_AI -> "Recriando Detalhes (${progress.model.label})"
        ImageAiStage.FINISHING -> "Aplicando Acabamento"
        else -> "Processando..."
    }

    val overallFrac = when (progress.stage) {
        ImageAiStage.DOWNLOADING_MODEL -> smoothProgress
        ImageAiStage.PREPARING_IMAGE -> 0.04f + smoothProgress * 0.10f
        ImageAiStage.ENHANCING_AI -> 0.14f + smoothProgress * 0.74f
        ImageAiStage.FINISHING -> 0.88f + smoothProgress * 0.12f
        else -> smoothProgress
    }.coerceIn(0f, 1f)

    val badgePath = remember { Path() }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceHigh,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.34f)),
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
                    .height(92.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.5f
                    val scanX = w * (0.08f + 0.84f * scanSweep)

                    val cols = 16
                    val rows = 6
                    val cellW = w / cols
                    val cellH = h / rows
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val px = (c + 0.5f) * cellW
                            val py = (r + 0.5f) * cellH
                            val distToScan = kotlin.math.abs(px - scanX) / (w * 0.18f)
                            val highlight = (1f - distToScan).coerceIn(0f, 1f)
                            val enhancedSide = px < scanX
                            val pulse = 0.5f + 0.5f * sin((shimmerPhase + c * 0.45f + r * 0.7f).toDouble()).toFloat()
                            val dotRadius = if (enhancedSide) {
                                (1.4.dp.toPx() + 1.8.dp.toPx() * highlight)
                            } else {
                                (2.6.dp.toPx() * (0.65f + 0.35f * pulse))
                            }
                            val dotColor = if (enhancedSide) primary else tertiary
                            val alpha = if (enhancedSide) {
                                0.18f + 0.55f * highlight
                            } else {
                                0.10f + 0.18f * pulse
                            }
                            drawCircle(
                                color = dotColor.copy(alpha = alpha),
                                radius = dotRadius,
                                center = Offset(px, py)
                            )
                        }
                    }

                    val beamWidth = 42.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                primary.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            startX = scanX - beamWidth,
                            endX = scanX + beamWidth
                        )
                    )
                    drawLine(
                        color = primary.copy(alpha = 0.85f),
                        start = Offset(scanX, 8.dp.toPx()),
                        end = Offset(scanX, h - 8.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    val outerR = 34.dp.toPx()
                    drawCircle(
                        color = primary.copy(alpha = 0.20f),
                        radius = outerR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    val rBase = 26.dp.toPx()
                    val lobes = 12
                    val rotRad = Math.toRadians(spinDeg.toDouble())
                    badgePath.reset()
                    val pts = 72
                    for (p in 0..pts) {
                        val a = (p.toDouble() / pts) * 2.0 * PI
                        val r = rBase * (1.0 + 0.08 * sin(lobes * a))
                        val px = cx + (r * cos(a + rotRad)).toFloat()
                        val py = cy + (r * sin(a + rotRad)).toFloat()
                        if (p == 0) badgePath.moveTo(px, py) else badgePath.lineTo(px, py)
                    }
                    badgePath.close()

                    drawPath(
                        path = badgePath,
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.96f), lerp(primary, tertiary, 0.34f)),
                            center = Offset(cx, cy),
                            radius = rBase * 1.25f
                        )
                    )
                    drawPath(
                        path = badgePath,
                        color = Color.White.copy(alpha = 0.36f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                Icon(
                    imageVector = CalyIcons.ImageUpscaleAi,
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
private fun ImageAiCelebrationPortal(
    model: ImageEnhanceModel,
    resolutionBadge: String,
    hapticEnabled: Boolean,
    onFinished: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val sealScale = remember { Animatable(0.30f) }
    val checkDraw = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "imgCelebrateSpin")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "imgCelSpin"
    )

    LaunchedEffect(Unit) {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        ImageStudioChimePlayer.playCrystalChime()
        launch {
            sealScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 360f)
            )
        }
        launch {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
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
        delay(1850L)
        onFinished()
    }

    val particles = remember {
        List(20) { idx ->
            val angle = (idx.toDouble() / 20.0) * 2.0 * PI + if (idx % 2 == 0) 0.07 else -0.05
            val dist = if (idx % 3 == 0) 1.0f else if (idx % 2 == 0) 0.78f else 0.56f
            val radius = if (idx % 3 == 0) 3.5f else 2.2f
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

                    val maxReach = 64.dp.toPx()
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
                    val lobes = 12
                    val rotRad = Math.toRadians(spinDeg.toDouble())
                    badgePath.reset()
                    val pts = 72
                    for (p in 0..pts) {
                        val a = (p.toDouble() / pts) * 2.0 * PI
                        val r = rBase * (1.0 + 0.08 * sin(lobes * a))
                        val px = cx + (r * cos(a + rotRad)).toFloat()
                        val py = cy + (r * sin(a + rotRad)).toFloat()
                        if (p == 0) badgePath.moveTo(px, py) else badgePath.lineTo(px, py)
                    }
                    badgePath.close()

                    drawPath(
                        path = badgePath,
                        brush = Brush.radialGradient(
                            colors = listOf(primary, lerp(primary, tertiary, 0.30f)),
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
                    text = "Foto Melhorada!",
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
                            text = "${model.label} · $resolutionBadge",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = "Toque para comparar Antes e Depois",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ImageModelBentoCard(
    title: String,
    tag: String,
    description: String,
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
        label = "imgCardCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgCardBg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgCardTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgCardSub"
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
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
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
                        text = tag,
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
                        MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 0.22f else 0.14f)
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
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImageRamBanner(
    model: ImageEnhanceModel,
    totalRamMb: Long
) {
    val ramGb = (totalRamMb / 1024f).coerceAtLeast(0f)
    val ramLabel = String.format(Locale.US, "%.1f GB", ramGb)
    val isLowRam = totalRamMb in 1L..3584L
    val isMidRam = totalRamMb in 3585L..5632L

    val bg: Color
    val fg: Color
    val icon: ImageVector
    val message: String
    when {
        isLowRam && model == ImageEnhanceModel.ULTRA_PLKSR -> {
            bg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
            fg = MaterialTheme.colorScheme.onErrorContainer
            icon = Icons.Rounded.WarningAmber
            message = "Seu aparelho tem $ramLabel de memória. O modo Detalhe Real pode demorar mais - o Nitidez Rápida é mais veloz aqui."
        }
        isMidRam && model == ImageEnhanceModel.ULTRA_PLKSR -> {
            bg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.82f)
            fg = MaterialTheme.colorScheme.onTertiaryContainer
            icon = Icons.Rounded.Memory
            message = "Seu aparelho tem $ramLabel de memória - o modo Detalhe Real funciona bem e pode levar alguns segundos extras."
        }
        model == ImageEnhanceModel.ANIME_ART_6B -> {
            bg = MaterialTheme.colorScheme.surfaceContainerHighest
            fg = MaterialTheme.colorScheme.onSurface
            icon = Icons.Rounded.CheckCircle
            message = "Ideal para logos transparentes, prints com texto, adesivos e ilustrações."
        }
        else -> {
            bg = MaterialTheme.colorScheme.surfaceContainerHighest
            fg = MaterialTheme.colorScheme.onSurface
            icon = Icons.Rounded.CheckCircle
            message = "Seu aparelho ($ramLabel) está pronto para máxima qualidade em fotos reais."
        }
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

private data class ImagePresetVisual(
    val preset: ImageEnhancePreset,
    val icon: ImageVector,
    val description: String
)

private fun imagePresetVisualFor(preset: ImageEnhancePreset): ImagePresetVisual = when (preset) {
    ImageEnhancePreset.NATURAL -> ImagePresetVisual(
        preset = preset,
        icon = Icons.Rounded.PhotoFilter,
        description = "Visual fiel, sem exageros"
    )
    ImageEnhancePreset.CRISP -> ImagePresetVisual(
        preset = preset,
        icon = Icons.Rounded.HighQuality,
        description = "Mais foco nos detalhes"
    )
    ImageEnhancePreset.PORTRAIT -> ImagePresetVisual(
        preset = preset,
        icon = Icons.Rounded.FaceRetouchingNatural,
        description = "Pele suave e rosto nítido"
    )
    ImageEnhancePreset.GRAPHIC -> ImagePresetVisual(
        preset = preset,
        icon = Icons.Rounded.Brush,
        description = "Bordas limpas e cores vivas"
    )
}

@Composable
private fun ImagePresetBentoSection(
    selected: ImageEnhancePreset,
    onSelect: (ImageEnhancePreset) -> Unit
) {
    val activeVisual = imagePresetVisualFor(selected)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ImageSectionHeader(
            title = "ACABAMENTO",
            badge = activeVisual.description
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ImagePresetBentoCard(
                visual = imagePresetVisualFor(ImageEnhancePreset.NATURAL),
                selected = selected == ImageEnhancePreset.NATURAL,
                onClick = { onSelect(ImageEnhancePreset.NATURAL) },
                modifier = Modifier.weight(1f)
            )
            ImagePresetBentoCard(
                visual = imagePresetVisualFor(ImageEnhancePreset.CRISP),
                selected = selected == ImageEnhancePreset.CRISP,
                onClick = { onSelect(ImageEnhancePreset.CRISP) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ImagePresetBentoCard(
                visual = imagePresetVisualFor(ImageEnhancePreset.PORTRAIT),
                selected = selected == ImageEnhancePreset.PORTRAIT,
                onClick = { onSelect(ImageEnhancePreset.PORTRAIT) },
                modifier = Modifier.weight(1f)
            )
            ImagePresetBentoCard(
                visual = imagePresetVisualFor(ImageEnhancePreset.GRAPHIC),
                selected = selected == ImageEnhancePreset.GRAPHIC,
                onClick = { onSelect(ImageEnhancePreset.GRAPHIC) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ImagePresetBentoCard(
    visual: ImagePresetVisual,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 18.dp,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgPresetCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgPresetBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgPresetFg"
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgPresetSub"
    )
    val safeCorner = corner.coerceAtLeast(6.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = bg,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
            }
        ),
        modifier = modifier
            .clip(RoundedCornerShape(safeCorner))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = visual.preset.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = visual.description,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ImageSegmentPill(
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
        label = "imgSegBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "imgSegFg"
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
private fun ImageSectionHeader(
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
            label = "imgHeaderBadge"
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
