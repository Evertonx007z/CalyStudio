package com.caly.studio.ui.editor

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.caly.studio.PendingAudioConversion
import com.caly.studio.core.model.AudioEqPreset
import com.caly.studio.core.model.ClipAudioConfig
import com.caly.studio.core.model.FadeCurve
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.InspectorTab
import com.caly.studio.R
import com.caly.studio.core.designsystem.CalyIcons
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.ExpressiveActionButton
import com.caly.studio.core.designsystem.ExpressiveSegmentedSelector
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipColorGrade
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.ClipTransform
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.core.model.VideoScaleMode
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.media.ExportUiState
import com.caly.studio.engine.media.ImageAiProgress
import com.caly.studio.engine.media.VoiceAiProgress
import com.caly.studio.ui.home.formatTimecodeShort
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TransformParam {
    FRAMING,
    SCALE,
    ROTATION,
    OPACITY
}

private enum class ColorParam {
    EXPOSURE,
    CONTRAST,
    SATURATION,
    TEMPERATURE,
    VIGNETTE
}

private enum class FadeParam {
    FADE_IN,
    FADE_OUT,
    CURVE
}

private enum class PitchParam {
    PITCH,
    SPEED
}

private enum class EqParam {
    BASS,
    MID,
    TREBLE,
    PAN
}

@Composable
fun ClipInspectorPanel(
    clip: Clip?,
    tab: InspectorTab,
    playheadMs: Long = 0L,
    isPlaying: Boolean = false,
    hardwareProfile: HardwareProfile? = null,
    voiceAiProgress: VoiceAiProgress = VoiceAiProgress(),
    imageAiProgress: ImageAiProgress = ImageAiProgress(),
    onUpdateClip: (commit: Boolean, (Clip) -> Clip) -> Unit,
    onPickCustomFont: () -> Unit = {},
    onTriggerTextAnimPreview: () -> Unit = {},
    onDetectBeats: (Float) -> Unit = {},
    onClearBeats: () -> Unit = {},
    onRunVoiceEnhance: (VoiceEnhanceModel, VoiceEnhancePreset, Float) -> Unit = { _, _, _ -> },
    onCancelVoiceEnhance: () -> Unit = {},
    onDismissVoiceAiStatus: () -> Unit = {},
    onRemasterVoice: (VoiceEnhancePreset, Float, Boolean) -> Unit = { _, _, _ -> },
    onToggleVoiceBeforeAfter: () -> Unit = {},
    onDisableVoiceEnhance: () -> Unit = {},
    onDeleteVoiceModel: (VoiceEnhanceModel) -> Unit = {},
    onRunImageEnhance: (ImageEnhanceModel, ImageEnhancePreset, ImageScaleFactor, Float) -> Unit = { _, _, _, _ -> },
    onCancelImageEnhance: () -> Unit = {},
    onDismissImageAiStatus: () -> Unit = {},
    onRemasterImage: (ImageEnhancePreset, Float, Boolean) -> Unit = { _, _, _ -> },
    onToggleImageBeforeAfter: () -> Unit = {},
    onDisableImageEnhance: () -> Unit = {},
    onDeleteImageModel: (ImageEnhanceModel) -> Unit = {},
    onOpenImageCompareViewer: () -> Unit = {},
    onToggleKeyframe: (Set<AnimatableProperty>?) -> Unit = {},
    onUpdateEasing: (BezierEasing, Set<AnimatableProperty>?, Boolean) -> Unit = { _, _, _ -> },
    onClearKeyframes: (Set<AnimatableProperty>?) -> Unit = {},
    onJumpPrevKeyframe: (Set<AnimatableProperty>?) -> Unit = {},
    onJumpNextKeyframe: (Set<AnimatableProperty>?) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        if (clip == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.editor_no_clip_selected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val (headerIcon, headerTitle) = when (tab) {
                InspectorTab.SPEED -> Icons.Rounded.Speed to stringResource(R.string.editor_speed_tab)
                InspectorTab.KEYFRAMES -> Icons.Rounded.AutoGraph to stringResource(R.string.editor_keyframes_tab)
                InspectorTab.TRANSFORM -> Icons.Rounded.Tune to stringResource(R.string.editor_transform)
                InspectorTab.COLOR -> Icons.Rounded.MovieFilter to stringResource(R.string.editor_color)
                InspectorTab.AUDIO -> Icons.AutoMirrored.Rounded.VolumeUp to stringResource(R.string.editor_volume_tab)
                InspectorTab.FADE -> Icons.Rounded.TrendingUp to stringResource(R.string.editor_fade_tab)
                InspectorTab.PITCH_SPEED -> Icons.Rounded.MusicNote to stringResource(R.string.editor_pitch_tab)
                InspectorTab.AUDIO_EQ -> Icons.Rounded.Equalizer to stringResource(R.string.editor_eq_tab)
                InspectorTab.BEATS -> Icons.Rounded.AutoAwesome to stringResource(R.string.editor_beats_tab)
                InspectorTab.VOICE_AI -> CalyIcons.VoiceAi to "Voz IA Estúdio"
                InspectorTab.IMAGE_AI -> CalyIcons.ImageUpscaleAi to "Melhorar Foto IA"
                InspectorTab.TEXT_EDIT -> Icons.Rounded.Edit to "Editar Texto"
                InspectorTab.TEXT_PRESETS -> Icons.Rounded.AutoAwesome to "Estilos Pro"
                InspectorTab.TEXT_FONT -> Icons.Rounded.FontDownload to "Tipografia"
                InspectorTab.TEXT_STYLE -> Icons.Rounded.FormatColorText to "Visual & Efeitos"
                InspectorTab.TEXT_ANIMATION -> Icons.Rounded.Animation to "Animação de Texto"
                InspectorTab.NONE -> Icons.Rounded.Tune to clip.displayName
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tab != InspectorTab.VOICE_AI && tab != InspectorTab.IMAGE_AI) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable {
                                    when (tab) {
                                        InspectorTab.SPEED -> onUpdateClip(true) { it.copy(speed = 1f) }
                                        InspectorTab.KEYFRAMES -> onClearKeyframes(null)
                                        InspectorTab.TRANSFORM -> onUpdateClip(true) { it.copy(transform = ClipTransform()) }
                                        InspectorTab.COLOR -> onUpdateClip(true) { it.copy(colorGrade = ClipColorGrade()) }
                                        InspectorTab.AUDIO -> onUpdateClip(true) { it.copy(volume = 1f, isMuted = false) }
                                        InspectorTab.FADE -> onUpdateClip(true) {
                                            it.copy(audioConfig = it.audioConfig.copy(fadeInMs = 0L, fadeOutMs = 0L, fadeCurve = FadeCurve.SMOOTH))
                                        }
                                        InspectorTab.PITCH_SPEED -> onUpdateClip(true) {
                                            it.copy(speed = 1f, audioConfig = it.audioConfig.copy(pitchSemitones = 0f))
                                        }
                                        InspectorTab.AUDIO_EQ -> onUpdateClip(true) {
                                            it.copy(audioConfig = it.audioConfig.copy(bassDb = 0f, midDb = 0f, trebleDb = 0f, pan = 0f, eqPreset = AudioEqPreset.FLAT))
                                        }
                                        InspectorTab.BEATS -> onClearBeats()
                                        InspectorTab.VOICE_AI -> onDisableVoiceEnhance()
                                        InspectorTab.IMAGE_AI -> onDisableImageEnhance()
                                        InspectorTab.TEXT_EDIT -> onUpdateClip(true) { c ->
                                            val cur = c.textConfig ?: ClipTextConfig()
                                            c.copy(textConfig = cur.copy(alignment = com.caly.studio.core.model.TextAlignment.CENTER, allCaps = false, italic = false))
                                        }
                                        InspectorTab.TEXT_PRESETS,
                                        InspectorTab.TEXT_FONT,
                                        InspectorTab.TEXT_STYLE -> onUpdateClip(true) { c ->
                                            val keptText = c.textConfig?.text ?: "Seu texto"
                                            c.copy(textConfig = ClipTextConfig(text = keptText))
                                        }
                                        InspectorTab.TEXT_ANIMATION -> onUpdateClip(true) { c ->
                                            val cur = c.textConfig ?: ClipTextConfig()
                                            c.copy(
                                                textConfig = cur.copy(
                                                    inAnimation = com.caly.studio.core.model.TextAnimationType.NONE,
                                                    outAnimation = com.caly.studio.core.model.TextAnimationType.NONE,
                                                    loopAnimation = com.caly.studio.core.model.TextLoopAnimation.NONE
                                                )
                                            )
                                        }
                                        InspectorTab.NONE -> {}
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.editor_reset),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "inspectorBody"
            ) { currentTab ->
                when (currentTab) {
                    InspectorTab.SPEED -> SpeedInspectorBody(clip = clip, onUpdateClip = onUpdateClip)
                    InspectorTab.KEYFRAMES -> KeyframeInspectorBody(
                        clip = clip,
                        playheadMs = playheadMs,
                        onToggleKeyframe = onToggleKeyframe,
                        onUpdateEasing = onUpdateEasing,
                        onJumpPrev = onJumpPrevKeyframe,
                        onJumpNext = onJumpNextKeyframe
                    )
                    InspectorTab.TRANSFORM -> TransformInspectorBody(
                        clip = clip,
                        playheadMs = playheadMs,
                        onUpdateClip = onUpdateClip
                    )
                    InspectorTab.COLOR -> ColorInspectorBody(
                        clip = clip,
                        playheadMs = playheadMs,
                        onUpdateClip = onUpdateClip
                    )
                    InspectorTab.AUDIO -> AudioInspectorBody(
                        clip = clip,
                        playheadMs = playheadMs,
                        onUpdateClip = onUpdateClip
                    )
                    InspectorTab.FADE -> FadeInspectorBody(clip = clip, onUpdateClip = onUpdateClip)
                    InspectorTab.PITCH_SPEED -> PitchSpeedInspectorBody(clip = clip, onUpdateClip = onUpdateClip)
                    InspectorTab.AUDIO_EQ -> AudioEqInspectorBody(clip = clip, onUpdateClip = onUpdateClip)
                    InspectorTab.BEATS -> BeatsInspectorBody(
                        clip = clip,
                        onDetectBeats = onDetectBeats,
                        onClearBeats = onClearBeats
                    )
                    InspectorTab.VOICE_AI -> VoiceAiInspectorBody(
                        clip = clip,
                        hardwareProfile = hardwareProfile,
                        voiceAiProgress = voiceAiProgress,
                        onRunVoiceEnhance = onRunVoiceEnhance,
                        onCancelVoiceEnhance = onCancelVoiceEnhance,
                        onDismissVoiceAiStatus = onDismissVoiceAiStatus,
                        onRemasterVoice = onRemasterVoice,
                        onToggleBeforeAfter = onToggleVoiceBeforeAfter,
                        onDisableVoiceEnhance = onDisableVoiceEnhance,
                        onDeleteModel = onDeleteVoiceModel
                    )
                    InspectorTab.IMAGE_AI -> ImageAiInspectorBody(
                        clip = clip,
                        hardwareProfile = hardwareProfile,
                        imageAiProgress = imageAiProgress,
                        onRunImageEnhance = onRunImageEnhance,
                        onCancelImageEnhance = onCancelImageEnhance,
                        onDismissImageAiStatus = onDismissImageAiStatus,
                        onRemasterImage = onRemasterImage,
                        onToggleBeforeAfter = onToggleImageBeforeAfter,
                        onDisableImageEnhance = onDisableImageEnhance,
                        onDeleteModel = onDeleteImageModel,
                        onOpenFullCompare = onOpenImageCompareViewer
                    )
                    InspectorTab.TEXT_EDIT -> TextEditInspectorBody(
                        clip = clip,
                        onUpdateClip = onUpdateClip
                    )
                    InspectorTab.TEXT_PRESETS -> TextPresetsInspectorBody(
                        clip = clip,
                        isPlaying = isPlaying,
                        onUpdateClip = onUpdateClip,
                        onTriggerAnimPreview = onTriggerTextAnimPreview
                    )
                    InspectorTab.TEXT_FONT -> TextFontInspectorBody(
                        clip = clip,
                        onUpdateClip = onUpdateClip,
                        onPickCustomFont = onPickCustomFont
                    )
                    InspectorTab.TEXT_STYLE -> TextStyleInspectorBody(
                        clip = clip,
                        onUpdateClip = onUpdateClip
                    )
                    InspectorTab.TEXT_ANIMATION -> TextAnimationInspectorBody(
                        clip = clip,
                        isPlaying = isPlaying,
                        onUpdateClip = onUpdateClip,
                        onTriggerAnimPreview = onTriggerTextAnimPreview
                    )
                    InspectorTab.NONE -> Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun SpeedInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    val presets = listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrecisionRulerDial(
            value = clip.speed,
            valueRange = 0.25f..4f,
            defaultValue = 1f,
            formattedValue = String.format(Locale.US, "%.2fx", clip.speed),
            subtitle = formatTimecodeShort(clip.timelineDurationMs),
            onValueChange = { v -> onUpdateClip(false) { it.copy(speed = v) } },
            onValueChangeFinished = { onUpdateClip(true) { it } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                QuickPresetChip(
                    label = String.format(Locale.US, "%.2gx", preset),
                    selected = abs(clip.speed - preset) < 0.04f,
                    onClick = { onUpdateClip(true) { it.copy(speed = preset) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TransformInspectorBody(
    clip: Clip,
    playheadMs: Long,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    var activeParam by remember { mutableStateOf(TransformParam.SCALE) }
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val evalTransform = clip.evaluateTransformAt(localMs)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (activeParam) {
            TransformParam.FRAMING -> {
                val fitLabel = stringResource(R.string.editor_framing_fit)
                val fillLabel = stringResource(R.string.editor_framing_fill)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ExpressiveSegmentedSelector(
                        options = VideoScaleMode.entries,
                        selected = evalTransform.scaleMode,
                        labelOf = {
                            when (it) {
                                VideoScaleMode.FIT -> fitLabel
                                VideoScaleMode.FILL -> fillLabel
                            }
                        },
                        onSelect = { mode ->
                            onUpdateClip(true) {
                                it.copy(
                                    transform = it.evaluateTransformAt(localMs).copy(
                                        scaleMode = mode,
                                        scale = 1f,
                                        translationX = 0f,
                                        translationY = 0f
                                    )
                                )
                            }
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Use pinça ou as alças direto no vídeo acima",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            TransformParam.SCALE -> {
                PrecisionRulerDial(
                    value = evalTransform.scale,
                    valueRange = 0.25f..3f,
                    defaultValue = 1f,
                    formattedValue = "${(evalTransform.scale * 100).roundToInt()}%",
                    subtitle = if (clip.hasTransformKeyframes) "Auto-keyframe ativo" else "Pinça ou alças no vídeo",
                    onValueChange = { v ->
                        onUpdateClip(false) { it.copy(transform = it.evaluateTransformAt(localMs).copy(scale = v)) }
                    },
                    onValueChangeFinished = { onUpdateClip(true) { it } }
                )
            }
            TransformParam.ROTATION -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrecisionRulerDial(
                        value = evalTransform.rotationDegrees,
                        valueRange = -180f..180f,
                        defaultValue = 0f,
                        formattedValue = "${evalTransform.rotationDegrees.roundToInt()}°",
                        subtitle = if (clip.hasTransformKeyframes) "Auto-keyframe ativo" else null,
                        onValueChange = { v ->
                            val snapped = if (abs(v) < 2.5f) 0f else v
                            onUpdateClip(false) { it.copy(transform = it.evaluateTransformAt(localMs).copy(rotationDegrees = snapped)) }
                        },
                        onValueChangeFinished = { onUpdateClip(true) { it } }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickPresetChip(
                            label = "-90°",
                            icon = Icons.AutoMirrored.Rounded.RotateLeft,
                            selected = false,
                            onClick = {
                                onUpdateClip(true) {
                                    val baseT = it.evaluateTransformAt(localMs)
                                    val next = ((baseT.rotationDegrees - 90f + 180f) % 360f + 360f) % 360f - 180f
                                    it.copy(transform = baseT.copy(rotationDegrees = next))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickPresetChip(
                            label = "0°",
                            selected = abs(evalTransform.rotationDegrees) < 1f,
                            onClick = {
                                onUpdateClip(true) { it.copy(transform = it.evaluateTransformAt(localMs).copy(rotationDegrees = 0f)) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickPresetChip(
                            label = "+90°",
                            icon = Icons.AutoMirrored.Rounded.RotateRight,
                            selected = false,
                            onClick = {
                                onUpdateClip(true) {
                                    val baseT = it.evaluateTransformAt(localMs)
                                    val next = ((baseT.rotationDegrees + 90f + 180f) % 360f + 360f) % 360f - 180f
                                    it.copy(transform = baseT.copy(rotationDegrees = next))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            TransformParam.OPACITY -> {
                PrecisionRulerDial(
                    value = evalTransform.opacity,
                    valueRange = 0f..1f,
                    defaultValue = 1f,
                    formattedValue = "${(evalTransform.opacity * 100).roundToInt()}%",
                    subtitle = if (clip.hasTransformKeyframes) "Auto-keyframe ativo" else null,
                    onValueChange = { v ->
                        onUpdateClip(false) { it.copy(transform = it.evaluateTransformAt(localMs).copy(opacity = v)) }
                    },
                    onValueChangeFinished = { onUpdateClip(true) { it } }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveDialTab(
                icon = Icons.Rounded.AspectRatio,
                label = "Formato",
                selected = activeParam == TransformParam.FRAMING,
                modified = evalTransform.scaleMode != VideoScaleMode.FIT,
                onClick = { activeParam = TransformParam.FRAMING }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.ZoomIn,
                label = "Escala",
                selected = activeParam == TransformParam.SCALE,
                modified = abs(evalTransform.scale - 1f) > 0.01f,
                onClick = { activeParam = TransformParam.SCALE }
            )
            ExpressiveDialTab(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                label = "Girar",
                selected = activeParam == TransformParam.ROTATION,
                modified = abs(evalTransform.rotationDegrees) > 0.5f,
                onClick = { activeParam = TransformParam.ROTATION }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Opacity,
                label = "Opac.",
                selected = activeParam == TransformParam.OPACITY,
                modified = evalTransform.opacity < 0.99f,
                onClick = { activeParam = TransformParam.OPACITY }
            )
        }
    }
}

@Composable
private fun ColorInspectorBody(
    clip: Clip,
    playheadMs: Long,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    var activeParam by remember { mutableStateOf(ColorParam.EXPOSURE) }
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val g = clip.evaluateColorGradeAt(localMs)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (activeParam) {
            ColorParam.EXPOSURE -> PrecisionRulerDial(
                value = g.exposure,
                valueRange = -1f..1f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.0f", g.exposure * 100f),
                subtitle = stringResource(R.string.editor_exposure),
                onValueChange = { v -> onUpdateClip(false) { it.copy(colorGrade = it.evaluateColorGradeAt(localMs).copy(exposure = v)) } },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            ColorParam.CONTRAST -> PrecisionRulerDial(
                value = g.contrast,
                valueRange = -1f..1f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.0f", g.contrast * 100f),
                subtitle = stringResource(R.string.editor_contrast),
                onValueChange = { v -> onUpdateClip(false) { it.copy(colorGrade = it.evaluateColorGradeAt(localMs).copy(contrast = v)) } },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            ColorParam.SATURATION -> PrecisionRulerDial(
                value = g.saturation,
                valueRange = -1f..1f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.0f", g.saturation * 100f),
                subtitle = stringResource(R.string.editor_saturation),
                onValueChange = { v -> onUpdateClip(false) { it.copy(colorGrade = it.evaluateColorGradeAt(localMs).copy(saturation = v)) } },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            ColorParam.TEMPERATURE -> PrecisionRulerDial(
                value = g.temperature,
                valueRange = -1f..1f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.0f", g.temperature * 100f),
                subtitle = stringResource(R.string.editor_temperature),
                onValueChange = { v -> onUpdateClip(false) { it.copy(colorGrade = it.evaluateColorGradeAt(localMs).copy(temperature = v)) } },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            ColorParam.VIGNETTE -> PrecisionRulerDial(
                value = g.vignette,
                valueRange = 0f..1f,
                defaultValue = 0f,
                formattedValue = "${(g.vignette * 100).roundToInt()}%",
                subtitle = stringResource(R.string.editor_vignette),
                onValueChange = { v -> onUpdateClip(false) { it.copy(colorGrade = it.evaluateColorGradeAt(localMs).copy(vignette = v)) } },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveDialTab(
                icon = Icons.Rounded.Brightness6,
                label = "Luz",
                selected = activeParam == ColorParam.EXPOSURE,
                modified = abs(g.exposure) > 0.01f,
                onClick = { activeParam = ColorParam.EXPOSURE }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Contrast,
                label = "Contr.",
                selected = activeParam == ColorParam.CONTRAST,
                modified = abs(g.contrast) > 0.01f,
                onClick = { activeParam = ColorParam.CONTRAST }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Palette,
                label = "Cor",
                selected = activeParam == ColorParam.SATURATION,
                modified = abs(g.saturation) > 0.01f,
                onClick = { activeParam = ColorParam.SATURATION }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Thermostat,
                label = "Temp.",
                selected = activeParam == ColorParam.TEMPERATURE,
                modified = abs(g.temperature) > 0.01f,
                onClick = { activeParam = ColorParam.TEMPERATURE }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Vignette,
                label = "Vinheta",
                selected = activeParam == ColorParam.VIGNETTE,
                modified = g.vignette > 0.01f,
                onClick = { activeParam = ColorParam.VIGNETTE }
            )
        }
    }
}

@Composable
private fun AudioInspectorBody(
    clip: Clip,
    playheadMs: Long,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    val volumePresets = listOf(0f, 0.5f, 1f, 1.5f, 2f)
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val evalVol = clip.evaluateVolumeAt(localMs)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrecisionRulerDial(
            value = if (clip.isMuted) 0f else evalVol,
            valueRange = 0f..2f,
            defaultValue = 1f,
            formattedValue = if (clip.isMuted) "0%" else "${(evalVol * 100).roundToInt()}%",
            subtitle = if (clip.isMuted) "Mutado" else if (clip.hasVolumeKeyframes) "Auto-keyframe ativo" else stringResource(R.string.editor_volume),
            onValueChange = { v ->
                onUpdateClip(false) { it.copy(volume = v, isMuted = v <= 0.01f) }
            },
            onValueChangeFinished = { onUpdateClip(true) { it } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickPresetChip(
                label = if (clip.isMuted) "Som" else "Mutar",
                icon = if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                selected = clip.isMuted,
                onClick = { onUpdateClip(true) { it.copy(isMuted = !it.isMuted, volume = it.evaluateVolumeAt(localMs)) } },
                modifier = Modifier.weight(1.3f)
            )
            volumePresets.forEach { preset ->
                QuickPresetChip(
                    label = "${(preset * 100).toInt()}%",
                    selected = !clip.isMuted && abs(evalVol - preset) < 0.04f,
                    onClick = { onUpdateClip(true) { it.copy(volume = preset, isMuted = preset == 0f) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PrecisionRulerDial(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    formattedValue: String,
    subtitle: String?,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    var lastHapticTick by remember { mutableIntStateOf(-1) }
    var workingValue by remember { mutableFloatStateOf(value) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = formattedValue,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .pointerInput(valueRange, defaultValue) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (prefs.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            latestOnChange(defaultValue)
                            latestOnFinished()
                        }
                    )
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            workingValue = latestValue
                            lastHapticTick = (((latestValue - valueRange.start) / span) * 40f).roundToInt()
                        },
                        onDragEnd = { latestOnFinished() },
                        onDragCancel = { latestOnFinished() },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val deltaFraction = (-dragAmount / (size.width * 0.85f))
                            workingValue = (workingValue + deltaFraction * span)
                                .coerceIn(valueRange.start, valueRange.endInclusive)
                            val tickIdx = (((workingValue - valueRange.start) / span) * 40f).roundToInt()
                            if (tickIdx != lastHapticTick) {
                                lastHapticTick = tickIdx
                                if (prefs.hapticFeedbackEnabled && tickIdx % 4 == 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            latestOnChange(workingValue)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
                val totalTicks = 40
                val tickSpacing = size.width * 0.042f
                val activeTickFloat = normalized * totalTicks

                for (i in 0..totalTicks) {
                    val offsetFromCenter = (i - activeTickFloat) * tickSpacing
                    val x = centerX + offsetFromCenter
                    if (x < 8f || x > size.width - 8f) continue
                    val distFraction = (abs(offsetFromCenter) / (size.width * 0.48f)).coerceIn(0f, 1f)
                    val fade = (1f - distFraction * distFraction).coerceIn(0.08f, 1f)
                    val isMajor = i % 5 == 0
                    val isDefaultTick = abs((i.toFloat() / totalTicks) - ((defaultValue - valueRange.start) / span)) < 0.02f
                    val tickH = when {
                        isDefaultTick -> size.height * 0.56f
                        isMajor -> size.height * 0.44f
                        else -> size.height * 0.24f
                    }
                    val topY = (size.height - tickH) / 2f
                    drawLine(
                        color = if (isDefaultTick) primaryColor.copy(alpha = fade * 0.9f) else tickColor.copy(alpha = fade * (if (isMajor) 0.78f else 0.4f)),
                        start = Offset(x, topY),
                        end = Offset(x, topY + tickH),
                        strokeWidth = if (isMajor || isDefaultTick) 2.2f else 1.4f,
                        cap = StrokeCap.Round
                    )
                }

                drawLine(
                    color = primaryColor,
                    start = Offset(centerX, 6f),
                    end = Offset(centerX, size.height - 6f),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ExpressiveDialTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modified: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "dialTabScale"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 22.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "dialTabCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "dialTabBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "dialTabFg"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (prefs.hapticFeedbackEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = RoundedCornerShape(corner),
                color = bg,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (modified) {
                Box(
                    modifier = Modifier
                        .padding(3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val prefs = LocalStudioPreferences.current
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "presetBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "presetFg"
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.size(3.dp))
            }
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HardwareExportSheet(
    project: CalyProject,
    hardwareProfile: HardwareProfile,
    exportState: ExportUiState,
    onUpdateSettings: (ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settings = project.exportSettings

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.export_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedContent(targetState = exportState, label = "exportStateAnim") { state ->
                when (state) {
                    is ExportUiState.Idle -> {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.export_codec),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val codecs = if (hardwareProfile.supportsHevcHwEncoder) {
                                    ExportCodec.entries
                                } else {
                                    listOf(ExportCodec.H264)
                                }
                                ExpressiveSegmentedSelector(
                                    options = codecs,
                                    selected = settings.codec.takeIf { it in codecs } ?: ExportCodec.H264,
                                    labelOf = { it.label },
                                    onSelect = { onUpdateSettings(settings.copy(codec = it)) }
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.export_resolution),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                ExpressiveSegmentedSelector(
                                    options = ExportResolution.entries,
                                    selected = settings.resolution,
                                    labelOf = { it.label },
                                    onSelect = { onUpdateSettings(settings.copy(resolution = it)) }
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.export_fps),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                ExpressiveSegmentedSelector(
                                    options = listOf(24, 30, 60),
                                    selected = settings.frameRate,
                                    labelOf = { "$it fps" },
                                    onSelect = { onUpdateSettings(settings.copy(frameRate = it)) }
                                )
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_bitrate),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${settings.bitrateMbps} Mbps",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = settings.bitrateMbps.toFloat(),
                                    onValueChange = { v -> onUpdateSettings(settings.copy(bitrateMbps = v.toInt())) },
                                    valueRange = 4f..50f
                                )
                            }

                            val estMb = settings.estimateSizeMb(project.totalDurationMs)
                            Text(
                                text = stringResource(R.string.export_estimated_size, estMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            ExpressiveActionButton(
                                icon = Icons.Rounded.MovieFilter,
                                label = stringResource(R.string.export_start),
                                onClick = onStartExport,
                                enabled = project.clipCount > 0,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    is ExportUiState.Exporting -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.export_rendering, state.progressPercent),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearWavyProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                            )
                            ExpressiveActionButton(
                                icon = Icons.Rounded.Close,
                                label = stringResource(R.string.export_cancel),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = onCancelExport,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    is ExportUiState.Completed -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.export_done),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${state.displayName} (${String.format(Locale.US, "%.1f", state.fileSizeBytes / (1024f * 1024f))} MB - ${String.format(Locale.US, "%.1fs", state.durationMs / 1000f)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExpressiveActionButton(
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
                                    modifier = Modifier.weight(1f)
                                )
                                ExpressiveActionButton(
                                    icon = Icons.Rounded.CheckCircle,
                                    label = stringResource(R.string.export_close),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = onDismiss
                                )
                            }
                        }
                    }

                    is ExportUiState.Failed -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            ExpressiveActionButton(
                                icon = Icons.Rounded.Refresh,
                                label = stringResource(R.string.export_start),
                                onClick = onStartExport,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun ConvertVideoToAudioDialog(
    pending: PendingAudioConversion,
    onConvertOnlyAudio: () -> Unit,
    onExtractCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFF6D00).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color(0xFFFF9100),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = stringResource(R.string.convert_audio_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.convert_audio_desc, pending.clipName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExpressiveActionButton(
                    icon = Icons.Rounded.GraphicEq,
                    label = stringResource(R.string.convert_audio_only),
                    onClick = onConvertOnlyAudio,
                    modifier = Modifier.fillMaxWidth()
                )
                ExpressiveActionButton(
                    icon = Icons.Rounded.ContentCopy,
                    label = stringResource(R.string.convert_audio_extract_copy),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onExtractCopy,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.convert_audio_cancel))
            }
        }
    )
}

@Composable
private fun FadeInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    var activeParam by remember { mutableStateOf(FadeParam.FADE_IN) }
    val cfg = clip.audioConfig
    val maxFadeSec = (clip.timelineDurationMs / 1000f).coerceIn(0.5f, 10f)
    val durationPresets = listOf(0f, 0.5f, 1.5f, 3f, 5f).filter { it <= maxFadeSec + 0.01f }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (activeParam) {
            FadeParam.FADE_IN -> {
                val sec = cfg.fadeInMs / 1000f
                PrecisionRulerDial(
                    value = sec,
                    valueRange = 0f..maxFadeSec,
                    defaultValue = 0f,
                    formattedValue = String.format(Locale.US, "%.1fs", sec),
                    subtitle = stringResource(R.string.editor_fade_in),
                    onValueChange = { v ->
                        onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(fadeInMs = (v * 1000f).toLong())) }
                    },
                    onValueChangeFinished = { onUpdateClip(true) { it } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    durationPresets.forEach { preset ->
                        QuickPresetChip(
                            label = if (preset == 0f) "0s" else String.format(Locale.US, "%.1gs", preset),
                            selected = abs(sec - preset) < 0.08f,
                            onClick = {
                                onUpdateClip(true) { it.copy(audioConfig = it.audioConfig.copy(fadeInMs = (preset * 1000f).toLong())) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            FadeParam.FADE_OUT -> {
                val sec = cfg.fadeOutMs / 1000f
                PrecisionRulerDial(
                    value = sec,
                    valueRange = 0f..maxFadeSec,
                    defaultValue = 0f,
                    formattedValue = String.format(Locale.US, "%.1fs", sec),
                    subtitle = stringResource(R.string.editor_fade_out),
                    onValueChange = { v ->
                        onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(fadeOutMs = (v * 1000f).toLong())) }
                    },
                    onValueChangeFinished = { onUpdateClip(true) { it } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    durationPresets.forEach { preset ->
                        QuickPresetChip(
                            label = if (preset == 0f) "0s" else String.format(Locale.US, "%.1gs", preset),
                            selected = abs(sec - preset) < 0.08f,
                            onClick = {
                                onUpdateClip(true) { it.copy(audioConfig = it.audioConfig.copy(fadeOutMs = (preset * 1000f).toLong())) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            FadeParam.CURVE -> {
                val smoothLbl = stringResource(R.string.editor_curve_smooth)
                val linearLbl = stringResource(R.string.editor_curve_linear)
                val expLbl = stringResource(R.string.editor_curve_exp)
                ExpressiveSegmentedSelector(
                    options = FadeCurve.entries,
                    selected = cfg.fadeCurve,
                    labelOf = {
                        when (it) {
                            FadeCurve.SMOOTH -> smoothLbl
                            FadeCurve.LINEAR -> linearLbl
                            FadeCurve.EXPONENTIAL -> expLbl
                        }
                    },
                    onSelect = { curve ->
                        onUpdateClip(true) { it.copy(audioConfig = it.audioConfig.copy(fadeCurve = curve)) }
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveDialTab(
                icon = Icons.Rounded.TrendingUp,
                label = "Fade In",
                selected = activeParam == FadeParam.FADE_IN,
                modified = cfg.fadeInMs > 0L,
                onClick = { activeParam = FadeParam.FADE_IN }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.GraphicEq,
                label = "Fade Out",
                selected = activeParam == FadeParam.FADE_OUT,
                modified = cfg.fadeOutMs > 0L,
                onClick = { activeParam = FadeParam.FADE_OUT }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Tune,
                label = "Curva",
                selected = activeParam == FadeParam.CURVE,
                modified = cfg.fadeCurve != FadeCurve.SMOOTH,
                onClick = { activeParam = FadeParam.CURVE }
            )
        }
    }
}

@Composable
private fun PitchSpeedInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    var activeParam by remember { mutableStateOf(PitchParam.PITCH) }
    val cfg = clip.audioConfig

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (activeParam) {
            PitchParam.PITCH -> {
                val st = cfg.pitchSemitones
                PrecisionRulerDial(
                    value = st,
                    valueRange = -12f..12f,
                    defaultValue = 0f,
                    formattedValue = String.format(Locale.US, "%+.1f st", st),
                    subtitle = "Tom / Pitch",
                    onValueChange = { v ->
                        val snapped = if (abs(v) < 0.35f) 0f else v
                        onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(pitchSemitones = snapped)) }
                    },
                    onValueChangeFinished = { onUpdateClip(true) { it } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-6f, -3f, 0f, 3f, 6f).forEach { preset ->
                        QuickPresetChip(
                            label = if (preset == 0f) "0" else String.format(Locale.US, "%+.0f", preset),
                            selected = abs(st - preset) < 0.25f,
                            onClick = {
                                onUpdateClip(true) { it.copy(audioConfig = it.audioConfig.copy(pitchSemitones = preset)) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PitchParam.SPEED -> {
                SpeedInspectorBody(clip = clip, onUpdateClip = onUpdateClip)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveDialTab(
                icon = Icons.Rounded.MusicNote,
                label = "Tom",
                selected = activeParam == PitchParam.PITCH,
                modified = abs(cfg.pitchSemitones) > 0.1f,
                onClick = { activeParam = PitchParam.PITCH }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.Speed,
                label = "Veloc.",
                selected = activeParam == PitchParam.SPEED,
                modified = abs(clip.speed - 1f) > 0.02f,
                onClick = { activeParam = PitchParam.SPEED }
            )
        }
    }
}

@Composable
private fun AudioEqInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    var activeParam by remember { mutableStateOf(EqParam.BASS) }
    val cfg = clip.audioConfig

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val presetLabels = listOf(
                AudioEqPreset.FLAT to "Flat",
                AudioEqPreset.BASS_BOOST to "Bass",
                AudioEqPreset.VOICE_CLARITY to "Voz",
                AudioEqPreset.LO_FI to "Lo-Fi",
                AudioEqPreset.RADIO to "Rádio",
                AudioEqPreset.CINEMA to "Cine"
            )
            presetLabels.forEach { (preset, label) ->
                QuickPresetChip(
                    label = label,
                    selected = cfg.eqPreset == preset &&
                        abs(cfg.bassDb - preset.bassDb) < 0.4f &&
                        abs(cfg.midDb - preset.midDb) < 0.4f &&
                        abs(cfg.trebleDb - preset.trebleDb) < 0.4f,
                    onClick = {
                        onUpdateClip(true) {
                            it.copy(
                                audioConfig = it.audioConfig.copy(
                                    eqPreset = preset,
                                    bassDb = preset.bassDb,
                                    midDb = preset.midDb,
                                    trebleDb = preset.trebleDb
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (activeParam) {
            EqParam.BASS -> PrecisionRulerDial(
                value = cfg.bassDb,
                valueRange = -12f..12f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.1f dB", cfg.bassDb),
                subtitle = "Graves (140 Hz)",
                onValueChange = { v ->
                    onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(bassDb = v)) }
                },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            EqParam.MID -> PrecisionRulerDial(
                value = cfg.midDb,
                valueRange = -12f..12f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.1f dB", cfg.midDb),
                subtitle = "Médios (1 kHz)",
                onValueChange = { v ->
                    onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(midDb = v)) }
                },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            EqParam.TREBLE -> PrecisionRulerDial(
                value = cfg.trebleDb,
                valueRange = -12f..12f,
                defaultValue = 0f,
                formattedValue = String.format(Locale.US, "%+.1f dB", cfg.trebleDb),
                subtitle = "Agudos (6.5 kHz)",
                onValueChange = { v ->
                    onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(trebleDb = v)) }
                },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
            EqParam.PAN -> PrecisionRulerDial(
                value = cfg.pan,
                valueRange = -1f..1f,
                defaultValue = 0f,
                formattedValue = when {
                    abs(cfg.pan) < 0.04f -> "Centro"
                    cfg.pan < 0f -> "L ${(-cfg.pan * 100).roundToInt()}%"
                    else -> "R ${(cfg.pan * 100).roundToInt()}%"
                },
                subtitle = "Balanço Estéreo",
                onValueChange = { v ->
                    val snapped = if (abs(v) < 0.05f) 0f else v
                    onUpdateClip(false) { it.copy(audioConfig = it.audioConfig.copy(pan = snapped)) }
                },
                onValueChangeFinished = { onUpdateClip(true) { it } }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveDialTab(
                icon = Icons.Rounded.Equalizer,
                label = "Graves",
                selected = activeParam == EqParam.BASS,
                modified = abs(cfg.bassDb) > 0.2f,
                onClick = { activeParam = EqParam.BASS }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.GraphicEq,
                label = "Médios",
                selected = activeParam == EqParam.MID,
                modified = abs(cfg.midDb) > 0.2f,
                onClick = { activeParam = EqParam.MID }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.AutoAwesome,
                label = "Agudos",
                selected = activeParam == EqParam.TREBLE,
                modified = abs(cfg.trebleDb) > 0.2f,
                onClick = { activeParam = EqParam.TREBLE }
            )
            ExpressiveDialTab(
                icon = Icons.Rounded.SurroundSound,
                label = "L / R",
                selected = activeParam == EqParam.PAN,
                modified = abs(cfg.pan) > 0.04f,
                onClick = { activeParam = EqParam.PAN }
            )
        }
    }
}

@Composable
private fun BeatsInspectorBody(
    clip: Clip,
    onDetectBeats: (Float) -> Unit,
    onClearBeats: () -> Unit
) {
    val beatCount = clip.audioConfig.beatMarkersMs.size
    var sensitivity by remember { mutableFloatStateOf(1.30f) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (beatCount > 0) {
                stringResource(R.string.editor_beats_found, beatCount)
            } else {
                stringResource(R.string.editor_beats_empty)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (beatCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPresetChip(
                label = "Suave",
                selected = abs(sensitivity - 1.48f) < 0.05f,
                onClick = { sensitivity = 1.48f },
                modifier = Modifier.weight(1f)
            )
            QuickPresetChip(
                label = "Normal",
                selected = abs(sensitivity - 1.30f) < 0.05f,
                onClick = { sensitivity = 1.30f },
                modifier = Modifier.weight(1f)
            )
            QuickPresetChip(
                label = "Intenso",
                selected = abs(sensitivity - 1.15f) < 0.05f,
                onClick = { sensitivity = 1.15f },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveActionButton(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.editor_detect_beats),
                onClick = { onDetectBeats(sensitivity) },
                modifier = Modifier.weight(1f)
            )
            if (beatCount > 0) {
                ExpressiveActionButton(
                    icon = Icons.Rounded.DeleteSweep,
                    label = stringResource(R.string.editor_clear_beats),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onClearBeats
                )
            }
        }
    }
}
