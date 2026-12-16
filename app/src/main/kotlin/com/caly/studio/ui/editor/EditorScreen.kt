package com.caly.studio.ui.editor

import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.media3.common.PlaybackParameters
import com.caly.studio.engine.media.CalyAudioDspProcessor
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.caly.studio.EditorUiState
import com.caly.studio.InspectorTab
import com.caly.studio.R
import com.caly.studio.core.designsystem.CalyIcons
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.designsystem.MorphingTogglePill
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.model.VideoScaleMode
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.media.CalyImageAiEngine
import com.caly.studio.engine.media.ExportUiState
import com.caly.studio.engine.media.HardwareProfileDetector
import com.caly.studio.engine.media.ImageAiProgress
import com.caly.studio.engine.media.VoiceAiProgress
import com.caly.studio.engine.shaders.CalyEffectFactory
import com.caly.studio.engine.shaders.CalyTextRenderer
import com.caly.studio.ui.home.formatTimecodeShort
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@UnstableApi
@Composable
fun EditorScreen(
    uiState: EditorUiState,
    playheadMsFlow: StateFlow<Long>,
    exoPlayer: ExoPlayer,
    overlayPlayer: ExoPlayer,
    audioPlayer: ExoPlayer,
    voicePlayer: ExoPlayer,
    liveAudioDsp: CalyAudioDspProcessor,
    hardwareProfile: HardwareProfile,
    exportState: ExportUiState,
    voiceAiProgress: VoiceAiProgress,
    imageAiProgress: ImageAiProgress,
    onBack: () -> Unit,
    onDisposePreview: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportMedia: (List<Uri>, MediaKind?, Boolean) -> Unit,
    onClearSmoothScroll: () -> Unit,
    onClearSnapGuide: () -> Unit,
    onAddTrack: (TrackType) -> Unit,
    onAddText: () -> Unit,
    onImportFont: (Uri) -> Unit,
    onSelectClip: (String?) -> Unit,
    onSelectAndOpenTransform: (String) -> Unit,
    onSelectAndOpenTextEdit: (String) -> Unit,
    onSetInspectorTab: (InspectorTab) -> Unit,
    onSplit: () -> Unit,
    onSplitEffectFinished: () -> Unit,
    onDeleteEffectFinished: () -> Unit,
    onRequestConvertToAudio: (String, String, Long) -> Unit,
    onConfirmConvertToAudio: (Boolean) -> Unit,
    onDismissConvertToAudio: () -> Unit,
    onAudioMorphFinished: () -> Unit,
    onDetectBeats: (Float) -> Unit,
    onClearBeats: () -> Unit,
    onRunVoiceEnhance: (VoiceEnhanceModel, VoiceEnhancePreset, Float) -> Unit,
    onCancelVoiceEnhance: () -> Unit,
    onDismissVoiceAiStatus: () -> Unit,
    onRemasterVoice: (VoiceEnhancePreset, Float, Boolean) -> Unit,
    onToggleVoiceBeforeAfter: () -> Unit,
    onDisableVoiceEnhance: () -> Unit,
    onDeleteVoiceModel: (VoiceEnhanceModel) -> Unit,
    onRunImageEnhance: (ImageEnhanceModel, ImageEnhancePreset, ImageScaleFactor, Float) -> Unit,
    onCancelImageEnhance: () -> Unit,
    onDismissImageAiStatus: () -> Unit,
    onRemasterImage: (ImageEnhancePreset, Float, Boolean) -> Unit,
    onToggleImageBeforeAfter: () -> Unit,
    onDisableImageEnhance: () -> Unit,
    onDeleteImageModel: (ImageEnhanceModel) -> Unit,
    onSetShowImageCompare: (Boolean) -> Unit,
    onTrimStart: (Long, Boolean) -> Unit,
    onTrimEnd: (Long, Boolean) -> Unit,
    onMoveClip: (String, String, Long, Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onToggleKeyframe: (Set<AnimatableProperty>?) -> Unit,
    onUpdateKeyframeEasing: (BezierEasing, Set<AnimatableProperty>?, Boolean) -> Unit,
    onClearKeyframes: (Set<AnimatableProperty>?) -> Unit,
    onJumpPrevKeyframe: (Set<AnimatableProperty>?) -> Unit,
    onJumpNextKeyframe: (Set<AnimatableProperty>?) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onToggleTrackVisibility: (String) -> Unit,
    onToggleRipple: () -> Unit,
    onToggleSnap: () -> Unit,
    onSetAspectRatio: (AspectRatio) -> Unit,
    onZoomChange: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onScrub: (Long) -> Unit,
    onPlaybackSeek: (Long) -> Unit,
    onStepFrame: (Int) -> Unit,
    onSetPlaying: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onShowExport: (Boolean) -> Unit,
    onUpdateExportSettings: (ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit
) {
    val project = uiState.project ?: return
    val prefs = LocalStudioPreferences.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    BackHandler(enabled = !uiState.showExportSheet && !uiState.showImageCompareViewer) {
        onBack()
    }
    var statusBannerText by remember { mutableStateOf<String?>(null) }
    var statusBannerNonce by remember { mutableStateOf(0) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var showAddTrackMenu by remember { mutableStateOf(false) }
    var textAnimPreviewNonce by remember { mutableStateOf(0) }
    val textAnimPreviewLocalMs = remember { mutableLongStateOf(-1L) }
    val textAnimPreviewProvider: () -> Long = remember(textAnimPreviewLocalMs) { { textAnimPreviewLocalMs.longValue } }

    LaunchedEffect(uiState.inspectorTab) {
        if (uiState.inspectorTab != InspectorTab.TEXT_EDIT) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    LaunchedEffect(textAnimPreviewNonce, uiState.isPlaying) {
        if (textAnimPreviewNonce == 0 || uiState.isPlaying) {
            textAnimPreviewLocalMs.longValue = -1L
            return@LaunchedEffect
        }
        val sel = uiState.selectedClip
        if (sel == null || sel.kind != MediaKind.TEXT) {
            textAnimPreviewLocalMs.longValue = -1L
            return@LaunchedEffect
        }
        val totalPreviewMs = sel.timelineDurationMs.coerceIn(700L, 2800L)
        val startNs = System.nanoTime()
        try {
            while (isActive) {
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                if (elapsedMs >= totalPreviewMs) break
                textAnimPreviewLocalMs.longValue = elapsedMs
                withFrameNanos {}
            }
        } finally {
            textAnimPreviewLocalMs.longValue = -1L
        }
    }

    LaunchedEffect(statusBannerNonce) {
        if (statusBannerText != null) {
            kotlinx.coroutines.delay(1500L)
            statusBannerText = null
        }
    }

    val rippleOnMsg = stringResource(R.string.editor_ripple_on)
    val rippleOffMsg = stringResource(R.string.editor_ripple_off)
    val snapOnMsg = stringResource(R.string.editor_snap_on)
    val snapOffMsg = stringResource(R.string.editor_snap_off)

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) onImportMedia(uris, null, false)
    }

    val overlayMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        if (uris.isNotEmpty()) onImportMedia(uris, null, true)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportMedia(uris, MediaKind.AUDIO, false)
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportFont(uri)
    }

    val previewShortEdge = remember(prefs.performanceMode, hardwareProfile) {
        HardwareProfileDetector.resolvePreviewShortEdge(prefs.performanceMode, hardwareProfile)
    }

    val isExportingNow = exportState is ExportUiState.Exporting
    var playerAttached by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.showExportSheet, isExportingNow) {
        if (uiState.showExportSheet || isExportingNow) {
            playerAttached = false
            onDisposePreview()
        } else {
            kotlinx.coroutines.delay(90L)
            playerAttached = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onDisposePreview()
        }
    }

    val playheadState = remember { mutableLongStateOf(playheadMsFlow.value) }
    LaunchedEffect(playheadMsFlow) {
        playheadMsFlow.collect { playheadState.longValue = it }
    }
    val playheadProvider: () -> Long = remember(playheadState) { { playheadState.longValue } }
    var isTimelineScrubbing by remember { mutableStateOf(false) }

    val activeBaseClip by remember(project, uiState.isPlaying) {
        derivedStateOf { findActiveBaseVideoClip(project, playheadState.longValue, uiState.isPlaying) }
    }

    val activeOverlayClip by remember(project, uiState.isPlaying) {
        derivedStateOf { findActiveOverlayClip(project, playheadState.longValue, uiState.isPlaying) }
    }

    val activeAudioClip by remember(project, uiState.isPlaying) {
        derivedStateOf { findActiveAudioClip(project, playheadState.longValue, uiState.isPlaying) }
    }

    val activeTextClips by remember(project, uiState.isPlaying) {
        derivedStateOf { findActiveTextClips(project, playheadState.longValue, uiState.isPlaying) }
    }

    val activeVideoClip = activeBaseClip ?: activeOverlayClip

    val latestProject by rememberUpdatedState(project)
    val latestActiveClip by rememberUpdatedState(activeBaseClip)
    val latestActiveOverlayClip by rememberUpdatedState(activeOverlayClip)
    val latestActiveAudioClip by rememberUpdatedState(activeAudioClip)
    val latestIsPlaying by rememberUpdatedState(uiState.isPlaying)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnPlaybackSeek by rememberUpdatedState(onPlaybackSeek)
    val latestOnSetPlaying by rememberUpdatedState(onSetPlaying)

    LaunchedEffect(
        playerAttached,
        activeBaseClip?.id,
        activeBaseClip?.trimStartMs,
        activeBaseClip?.trimEndMs
    ) {
        if (!playerAttached) return@LaunchedEffect
        val player = exoPlayer
        val clip = activeBaseClip
        if (clip == null || clip.kind == MediaKind.IMAGE) {
            player.stop()
            player.clearMediaItems()
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.mediaUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                )
                .build()
            val localOffsetMs = ((playheadState.longValue - clip.startPositionMs) * clip.speed)
                .toLong()
                .coerceIn(0L, clip.sourceSpanMs)
            player.setMediaItem(mediaItem, localOffsetMs)
            player.setPlaybackSpeed(clip.speed)
            val parentMuted = project.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
            player.volume = if (clip.isMuted || parentMuted) 0f else clip.volume.coerceIn(0f, 1f)
            player.prepare()
            player.playWhenReady = latestIsPlaying
        }
    }

    LaunchedEffect(
        playerAttached,
        activeBaseClip?.id,
        activeBaseClip?.trimStartMs,
        activeBaseClip?.trimEndMs,
        activeBaseClip?.audioConfig?.voiceEnhanceEnabled,
        activeBaseClip?.audioConfig?.enhancedAudioPath
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeBaseClip
        val voicePath = clip?.audioConfig?.enhancedAudioPath
        val voiceFile = voicePath?.let { java.io.File(it) }
        if (clip == null || clip.kind == MediaKind.IMAGE || !clip.audioConfig.voiceEnhanceEnabled || voiceFile == null || !voiceFile.exists()) {
            voicePlayer.stop()
            voicePlayer.clearMediaItems()
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(voiceFile))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                )
                .build()
            val localOffsetMs = ((playheadState.longValue - clip.startPositionMs) * clip.speed)
                .toLong()
                .coerceIn(0L, clip.sourceSpanMs)
            voicePlayer.setMediaItem(mediaItem, localOffsetMs)
            voicePlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4f))
            voicePlayer.prepare()
            voicePlayer.playWhenReady = latestIsPlaying
        }
    }

    LaunchedEffect(playerAttached, activeBaseClip?.speed) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeBaseClip ?: return@LaunchedEffect
        val spd = clip.speed.coerceIn(0.25f, 4f)
        exoPlayer.setPlaybackSpeed(spd)
        voicePlayer.setPlaybackSpeed(spd)
    }

    LaunchedEffect(
        playerAttached,
        activeBaseClip?.id,
        activeBaseClip?.volume,
        activeBaseClip?.isMuted,
        activeBaseClip?.keyframes,
        activeBaseClip?.audioConfig?.voiceEnhanceEnabled,
        activeBaseClip?.audioConfig?.voiceEnhanceBypassCompare,
        activeBaseClip?.audioConfig?.enhancedAudioPath,
        project.tracks
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeBaseClip ?: return@LaunchedEffect
        val parentMuted = project.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
        val localMs = (playheadState.longValue - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val evalVol = if (clip.isMuted || parentMuted) 0f else clip.evaluateVolumeAt(localMs).coerceIn(0f, 1f)
        val useVoice = isEnhancedVoiceActive(clip)
        exoPlayer.volume = if (useVoice) 0f else evalVol
        voicePlayer.volume = if (useVoice) evalVol else 0f
    }

    LaunchedEffect(
        playerAttached,
        activeOverlayClip?.id,
        activeOverlayClip?.trimStartMs,
        activeOverlayClip?.trimEndMs
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeOverlayClip
        if (clip == null || clip.kind == MediaKind.IMAGE) {
            overlayPlayer.stop()
            overlayPlayer.clearMediaItems()
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.mediaUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                )
                .build()
            val localOffsetMs = ((playheadState.longValue - clip.startPositionMs) * clip.speed)
                .toLong()
                .coerceIn(0L, clip.sourceSpanMs)
            overlayPlayer.setMediaItem(mediaItem, localOffsetMs)
            overlayPlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4f))
            val parentMuted = project.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
            overlayPlayer.volume = if (clip.isMuted || parentMuted) 0f else clip.volume.coerceIn(0f, 1f)
            overlayPlayer.prepare()
            overlayPlayer.playWhenReady = latestIsPlaying
        }
    }

    LaunchedEffect(playerAttached, activeOverlayClip?.speed) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeOverlayClip ?: return@LaunchedEffect
        overlayPlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4f))
    }

    LaunchedEffect(
        playerAttached,
        activeOverlayClip?.id,
        activeOverlayClip?.volume,
        activeOverlayClip?.isMuted,
        activeOverlayClip?.keyframes,
        project.tracks
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeOverlayClip ?: return@LaunchedEffect
        val parentMuted = project.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
        val localMs = (playheadState.longValue - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val evalVol = clip.evaluateVolumeAt(localMs)
        overlayPlayer.volume = if (clip.isMuted || parentMuted) 0f else evalVol.coerceIn(0f, 1f)
    }

    LaunchedEffect(
        playerAttached,
        activeAudioClip?.id,
        activeAudioClip?.trimStartMs,
        activeAudioClip?.trimEndMs,
        activeAudioClip?.audioConfig?.voiceEnhanceEnabled,
        activeAudioClip?.audioConfig?.voiceEnhanceBypassCompare,
        activeAudioClip?.audioConfig?.enhancedAudioPath
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeAudioClip
        if (clip == null) {
            audioPlayer.stop()
            audioPlayer.clearMediaItems()
        } else {
            val resolvedUri = if (isEnhancedVoiceActive(clip)) {
                Uri.fromFile(java.io.File(clip.audioConfig.enhancedAudioPath!!))
            } else {
                Uri.parse(clip.mediaUri)
            }
            val mediaItem = MediaItem.Builder()
                .setUri(resolvedUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                )
                .build()
            val localOffsetMs = ((playheadState.longValue - clip.startPositionMs) * clip.speed)
                .toLong()
                .coerceIn(0L, clip.sourceSpanMs)
            audioPlayer.setMediaItem(mediaItem, localOffsetMs)
            audioPlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4f))
            audioPlayer.volume = if (clip.isMuted) 0f else clip.volume.coerceIn(0f, 1f)
            audioPlayer.prepare()
            audioPlayer.playWhenReady = latestIsPlaying
        }
    }

    LaunchedEffect(playerAttached, activeAudioClip?.speed, activeAudioClip?.audioConfig?.pitchSemitones) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeAudioClip ?: return@LaunchedEffect
        audioPlayer.playbackParameters = PlaybackParameters(
            clip.speed.coerceIn(0.25f, 4f),
            clip.audioConfig.pitchFactor
        )
    }

    LaunchedEffect(
        playerAttached,
        activeAudioClip?.id,
        activeAudioClip?.volume,
        activeAudioClip?.isMuted,
        activeAudioClip?.audioConfig,
        activeAudioClip?.keyframes,
        project.tracks
    ) {
        if (!playerAttached) return@LaunchedEffect
        val clip = activeAudioClip ?: return@LaunchedEffect
        val parentMuted = project.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
        val cfg = clip.audioConfig
        val muted = clip.isMuted || parentMuted
        val localMs = (playheadState.longValue - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val evalVol = clip.evaluateVolumeAt(localMs)
        liveAudioDsp.updateParameters(
            bassDb = cfg.bassDb,
            midDb = cfg.midDb,
            trebleDb = cfg.trebleDb,
            pan = cfg.pan,
            gain = if (muted) 0f else evalVol
        )
        val fadeEnv = cfg.evaluateFadeEnvelope(localMs, clip.timelineDurationMs)
        audioPlayer.volume = if (muted) 0f else fadeEnv
    }

    LaunchedEffect(uiState.isPlaying, playerAttached) {
        if (!playerAttached) return@LaunchedEffect
        val player = exoPlayer
        if (uiState.isPlaying) {
            player.setSeekParameters(SeekParameters.EXACT)
            overlayPlayer.setSeekParameters(SeekParameters.EXACT)
            val totalDur = latestProject.totalDurationMs
            val startPlayhead = playheadState.longValue
            var clockMs = startPlayhead.toDouble()
            if (totalDur > 0L && startPlayhead >= totalDur - 40L) {
                clockMs = 0.0
                latestOnSeek(0L)
                player.seekTo(0L)
                overlayPlayer.seekTo(0L)
                audioPlayer.seekTo(0L)
                voicePlayer.seekTo(0L)
            } else {
                val aClip = latestActiveAudioClip
                if (aClip != null) {
                    val audioLocal = ((startPlayhead - aClip.startPositionMs) * aClip.speed)
                        .toLong()
                        .coerceIn(0L, aClip.sourceSpanMs)
                    audioPlayer.seekTo(audioLocal)
                }
                val bClip = latestActiveClip
                if (bClip != null && bClip.audioConfig.voiceEnhanceEnabled && !bClip.audioConfig.enhancedAudioPath.isNullOrBlank()) {
                    val voiceLocal = ((startPlayhead - bClip.startPositionMs) * bClip.speed)
                        .toLong()
                        .coerceIn(0L, bClip.sourceSpanMs)
                    voicePlayer.seekTo(voiceLocal)
                }
            }
            player.playWhenReady = latestActiveClip != null && latestActiveClip?.kind != MediaKind.IMAGE
            overlayPlayer.playWhenReady = latestActiveOverlayClip != null && latestActiveOverlayClip?.kind != MediaKind.IMAGE
            audioPlayer.playWhenReady = latestActiveAudioClip != null
            voicePlayer.playWhenReady = latestActiveClip?.let {
                it.kind != MediaKind.IMAGE && it.audioConfig.voiceEnhanceEnabled && !it.audioConfig.enhancedAudioPath.isNullOrBlank()
            } == true

            var lastFrameNs = System.nanoTime()
            var lastOverlaySyncNs = lastFrameNs
            var lastAudioSyncNs = lastFrameNs
            var lastBaseVol = -1f
            var lastOvVol = -1f
            var lastAudioFadeVol = -1f
            var lastAudioKfGain = -1f

            while (isActive && latestIsPlaying) {
                withFrameNanos { frameNs ->
                    val dtMs = ((frameNs - lastFrameNs) / 1_000_000.0).coerceIn(0.0, 64.0)
                    lastFrameNs = frameNs
                    val maxDur = latestProject.totalDurationMs.coerceAtLeast(1000L)
                    val clip = latestActiveClip
                    val oClip = latestActiveOverlayClip
                    val aClip = latestActiveAudioClip

                    clockMs += dtMs

                    val masterPosMs = when {
                        clip != null && clip.kind != MediaKind.IMAGE && player.playbackState == Player.STATE_READY -> {
                            val playerPos = player.currentPosition.coerceAtLeast(0L)
                            (clip.startPositionMs + (playerPos / clip.speed).toLong()).toDouble()
                        }
                        oClip != null && oClip.kind != MediaKind.IMAGE && overlayPlayer.playbackState == Player.STATE_READY -> {
                            val ovPos = overlayPlayer.currentPosition.coerceAtLeast(0L)
                            (oClip.startPositionMs + (ovPos / oClip.speed).toLong()).toDouble()
                        }
                        aClip != null && audioPlayer.playbackState == Player.STATE_READY -> {
                            val audioPos = audioPlayer.currentPosition.coerceAtLeast(0L)
                            (aClip.startPositionMs + (audioPos / aClip.speed).toLong()).toDouble()
                        }
                        else -> null
                    }

                    if (masterPosMs != null) {
                        val drift = masterPosMs - clockMs
                        if (abs(drift) > 450.0) {
                            if (masterPosMs >= clockMs - 40.0) {
                                clockMs = masterPosMs
                            }
                        } else if (abs(drift) > 18.0) {
                            clockMs += drift * 0.14
                        }
                    }

                    if (clip != null && clip.kind != MediaKind.IMAGE && player.playbackState == Player.STATE_ENDED) {
                        if (clockMs < clip.endPositionMs.toDouble()) {
                            clockMs = clip.endPositionMs.toDouble() + 16.0
                        }
                    }

                    val nextPlayheadMs = clockMs.toLong().coerceIn(0L, maxDur)

                    if (clip != null && clip.hasVolumeKeyframes) {
                        val localBaseMs = (nextPlayheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                        val baseParentMuted = latestProject.tracks.firstOrNull { t -> t.clips.any { it.id == clip.id } }?.isMuted ?: false
                        val targetVol = if (clip.isMuted || baseParentMuted) 0f else clip.evaluateVolumeAt(localBaseMs).coerceIn(0f, 1f)
                        if (abs(targetVol - lastBaseVol) > 0.005f) {
                            lastBaseVol = targetVol
                            player.volume = targetVol
                        }
                    }

                    if (oClip != null && oClip.kind != MediaKind.IMAGE) {
                        if (!overlayPlayer.playWhenReady) {
                            overlayPlayer.playWhenReady = true
                        }
                        if (oClip.hasVolumeKeyframes) {
                            val localOvMs = (nextPlayheadMs - oClip.startPositionMs).coerceIn(0L, oClip.timelineDurationMs)
                            val ovParentMuted = latestProject.tracks.firstOrNull { t -> t.clips.any { it.id == oClip.id } }?.isMuted ?: false
                            val targetVol = if (oClip.isMuted || ovParentMuted) 0f else oClip.evaluateVolumeAt(localOvMs).coerceIn(0f, 1f)
                            if (abs(targetVol - lastOvVol) > 0.005f) {
                                lastOvVol = targetVol
                                overlayPlayer.volume = targetVol
                            }
                        }
                        if (clip != null && overlayPlayer.playbackState == Player.STATE_READY && (frameNs - lastOverlaySyncNs) > 900_000_000L) {
                            val expectedOvPos = ((nextPlayheadMs - oClip.startPositionMs) * oClip.speed)
                                .toLong()
                                .coerceIn(0L, oClip.sourceSpanMs)
                            if (abs(overlayPlayer.currentPosition - expectedOvPos) > 360L) {
                                lastOverlaySyncNs = frameNs
                                overlayPlayer.seekTo(expectedOvPos)
                            }
                        }
                    } else if (overlayPlayer.playWhenReady) {
                        overlayPlayer.playWhenReady = false
                    }

                    if (aClip != null) {
                        if (!audioPlayer.playWhenReady) {
                            audioPlayer.playWhenReady = true
                        }
                        val localAudioMs = (nextPlayheadMs - aClip.startPositionMs).coerceIn(0L, aClip.timelineDurationMs)
                        val parentMuted = latestProject.tracks.firstOrNull { t -> t.clips.any { it.id == aClip.id } }?.isMuted ?: false
                        val fadeGain = if (aClip.isMuted || parentMuted) {
                            0f
                        } else {
                            aClip.audioConfig.evaluateFadeEnvelope(localAudioMs, aClip.timelineDurationMs)
                        }
                        if (abs(fadeGain - lastAudioFadeVol) > 0.005f) {
                            lastAudioFadeVol = fadeGain
                            audioPlayer.volume = fadeGain
                        }
                        if (aClip.hasVolumeKeyframes) {
                            val cfg = aClip.audioConfig
                            val evalGain = if (aClip.isMuted || parentMuted) 0f else aClip.evaluateVolumeAt(localAudioMs)
                            if (abs(evalGain - lastAudioKfGain) > 0.005f) {
                                lastAudioKfGain = evalGain
                                liveAudioDsp.updateParameters(
                                    bassDb = cfg.bassDb,
                                    midDb = cfg.midDb,
                                    trebleDb = cfg.trebleDb,
                                    pan = cfg.pan,
                                    gain = evalGain
                                )
                            }
                        }
                        if (clip != null && audioPlayer.playbackState == Player.STATE_READY && (frameNs - lastAudioSyncNs) > 1_500_000_000L) {
                            val expectedAudioPos = ((nextPlayheadMs - aClip.startPositionMs) * aClip.speed)
                                .toLong()
                                .coerceIn(0L, aClip.sourceSpanMs)
                            if (abs(audioPlayer.currentPosition - expectedAudioPos) > 480L) {
                                lastAudioSyncNs = frameNs
                                audioPlayer.seekTo(expectedAudioPos)
                            }
                        }
                    } else if (audioPlayer.playWhenReady) {
                        audioPlayer.playWhenReady = false
                    }

                    if (nextPlayheadMs >= maxDur) {
                        latestOnSeek(maxDur)
                        player.playWhenReady = false
                        overlayPlayer.playWhenReady = false
                        audioPlayer.playWhenReady = false
                        voicePlayer.playWhenReady = false
                        latestOnSetPlaying(false)
                    } else {
                        latestOnPlaybackSeek(nextPlayheadMs)
                    }
                }
            }
        } else {
            player.playWhenReady = false
            overlayPlayer.playWhenReady = false
            audioPlayer.playWhenReady = false
            voicePlayer.playWhenReady = false
        }
    }

    LaunchedEffect(playerAttached, uiState.isPlaying) {
        if (!playerAttached || uiState.isPlaying) return@LaunchedEffect
        var lastScrubSeekNs = 0L
        var usingFastSeek = false
        snapshotFlow { playheadState.longValue to isTimelineScrubbing }
            .distinctUntilChanged()
            .collect { (posMs, scrubbing) ->
                val proj = latestProject
                val bClip = latestActiveClip
                val oClip = latestActiveOverlayClip
                val aClip = latestActiveAudioClip
                if (scrubbing) {
                    if (!usingFastSeek) {
                        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        overlayPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        usingFastSeek = true
                    }
                    val nowNs = System.nanoTime()
                    if (nowNs - lastScrubSeekNs < 65_000_000L) return@collect
                    lastScrubSeekNs = nowNs
                    if (bClip != null && bClip.kind != MediaKind.IMAGE) {
                        val localOffset = ((posMs - bClip.startPositionMs) * bClip.speed)
                            .toLong()
                            .coerceIn(0L, bClip.sourceSpanMs)
                        exoPlayer.seekTo(localOffset)
                    }
                    if (oClip != null && oClip.kind != MediaKind.IMAGE) {
                        val localOffset = ((posMs - oClip.startPositionMs) * oClip.speed)
                            .toLong()
                            .coerceIn(0L, oClip.sourceSpanMs)
                        overlayPlayer.seekTo(localOffset)
                    }
                } else {
                    if (usingFastSeek) {
                        exoPlayer.setSeekParameters(SeekParameters.EXACT)
                        overlayPlayer.setSeekParameters(SeekParameters.EXACT)
                        usingFastSeek = false
                    }
                    lastScrubSeekNs = System.nanoTime()
                    if (bClip != null && bClip.kind != MediaKind.IMAGE) {
                        val localOffset = ((posMs - bClip.startPositionMs) * bClip.speed)
                            .toLong()
                            .coerceIn(0L, bClip.sourceSpanMs)
                        exoPlayer.seekTo(localOffset)
                        if (bClip.audioConfig.voiceEnhanceEnabled && !bClip.audioConfig.enhancedAudioPath.isNullOrBlank()) {
                            voicePlayer.seekTo(localOffset)
                        }
                        if (bClip.hasVolumeKeyframes) {
                            val parentMuted = proj.tracks.firstOrNull { t -> t.clips.any { it.id == bClip.id } }?.isMuted ?: false
                            val localMs = (posMs - bClip.startPositionMs).coerceIn(0L, bClip.timelineDurationMs)
                            val vol = if (bClip.isMuted || parentMuted) 0f else bClip.evaluateVolumeAt(localMs).coerceIn(0f, 1f)
                            val useVoice = isEnhancedVoiceActive(bClip)
                            exoPlayer.volume = if (useVoice) 0f else vol
                            voicePlayer.volume = if (useVoice) vol else 0f
                        }
                    }
                    if (oClip != null && oClip.kind != MediaKind.IMAGE) {
                        val localOffset = ((posMs - oClip.startPositionMs) * oClip.speed)
                            .toLong()
                            .coerceIn(0L, oClip.sourceSpanMs)
                        overlayPlayer.seekTo(localOffset)
                    }
                    if (aClip != null) {
                        val localOffset = ((posMs - aClip.startPositionMs) * aClip.speed)
                            .toLong()
                            .coerceIn(0L, aClip.sourceSpanMs)
                        audioPlayer.seekTo(localOffset)
                        val parentMuted = proj.tracks.firstOrNull { t -> t.clips.any { it.id == aClip.id } }?.isMuted ?: false
                        val localMs = (posMs - aClip.startPositionMs).coerceIn(0L, aClip.timelineDurationMs)
                        val cfg = aClip.audioConfig
                        val muted = aClip.isMuted || parentMuted
                        liveAudioDsp.updateParameters(
                            bassDb = cfg.bassDb,
                            midDb = cfg.midDb,
                            trebleDb = cfg.trebleDb,
                            pan = cfg.pan,
                            gain = if (muted) 0f else aClip.evaluateVolumeAt(localMs)
                        )
                        audioPlayer.volume = if (muted) 0f else cfg.evaluateFadeEnvelope(localMs, aClip.timelineDurationMs)
                    }
                }
            }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isLandscape = maxWidth > maxHeight
            val isWideProject = project.aspectRatio.ratio >= 1.25f
            val isTextStaticEditMode = !uiState.isPlaying && (
                uiState.inspectorTab == InspectorTab.TEXT_EDIT ||
                    uiState.inspectorTab == InspectorTab.TEXT_PRESETS ||
                    uiState.inspectorTab == InspectorTab.TEXT_FONT ||
                    uiState.inspectorTab == InspectorTab.TEXT_STYLE ||
                    uiState.inspectorTab == InspectorTab.TEXT_ANIMATION ||
                    uiState.inspectorTab == InspectorTab.TRANSFORM
                )
            val isPortraitTextComposerOpen = !isLandscape &&
                uiState.inspectorTab == InspectorTab.TEXT_EDIT &&
                uiState.selectedClip?.kind == MediaKind.TEXT

            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopBar(
                    project = project,
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    onBack = onBack,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onToggleAspectMenu = {
                        showAddTrackMenu = false
                        showAspectMenu = !showAspectMenu
                    },
                    onOpenExport = { onShowExport(true) }
                )

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.52f)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val manipClip = uiState.selectedClip?.takeIf { sel ->
                            activeTextClips.any { it.id == sel.id } || sel.id == activeOverlayClip?.id || sel.id == activeBaseClip?.id
                        } ?: activeTextClips.lastOrNull() ?: activeOverlayClip ?: activeBaseClip
                        PreviewStage(
                            exoPlayer = if (playerAttached) exoPlayer else null,
                            overlayPlayer = if (playerAttached) overlayPlayer else null,
                            project = project,
                            playheadMsProvider = playheadProvider,
                            baseClip = activeBaseClip,
                            overlayClip = activeOverlayClip,
                            textClips = activeTextClips,
                            selectedClipId = uiState.selectedClipId,
                            bypassSelectedTextInOut = isTextStaticEditMode,
                            textAnimPreviewLocalMsProvider = textAnimPreviewProvider,
                            manipulatedClip = manipClip,
                            showSafeGuides = prefs.showSafeGuides,
                            showTransformHandles = (uiState.inspectorTab == InspectorTab.TRANSFORM || uiState.inspectorTab == InspectorTab.KEYFRAMES) && manipClip != null,
                            snapEnabled = project.snappingEnabled,
                            isPortraitWideAdaptive = false,
                            onTapClipToAdjust = { clipId ->
                                onSelectAndOpenTransform(clipId)
                            },
                            onDoubleTapTextToEdit = { clipId ->
                                onSelectAndOpenTextEdit(clipId)
                            },
                            onTransformChange = { clipId, commit, updater ->
                                if (uiState.selectedClipId != clipId) {
                                    onSelectClip(clipId)
                                }
                                onUpdateClip(commit, updater)
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight()
                        )
                        ClipInspectorPanel(
                            clip = uiState.selectedClip,
                            tab = if (uiState.inspectorTab == InspectorTab.NONE) {
                                when (uiState.selectedClip?.kind) {
                                    MediaKind.AUDIO -> InspectorTab.FADE
                                    MediaKind.TEXT -> InspectorTab.TEXT_PRESETS
                                    else -> InspectorTab.COLOR
                                }
                            } else {
                                uiState.inspectorTab
                            },
                            playheadMs = if (uiState.inspectorTab == InspectorTab.KEYFRAMES || !uiState.isPlaying) playheadState.longValue else 0L,
                            isPlaying = uiState.isPlaying,
                            hardwareProfile = hardwareProfile,
                            voiceAiProgress = voiceAiProgress,
                            imageAiProgress = imageAiProgress,
                            onUpdateClip = onUpdateClip,
                            onPickCustomFont = { fontPicker.launch(arrayOf("*/*")) },
                            onTriggerTextAnimPreview = { textAnimPreviewNonce++ },
                            onDetectBeats = onDetectBeats,
                            onClearBeats = onClearBeats,
                            onRunVoiceEnhance = onRunVoiceEnhance,
                            onCancelVoiceEnhance = onCancelVoiceEnhance,
                            onDismissVoiceAiStatus = onDismissVoiceAiStatus,
                            onRemasterVoice = onRemasterVoice,
                            onToggleVoiceBeforeAfter = onToggleVoiceBeforeAfter,
                            onDisableVoiceEnhance = onDisableVoiceEnhance,
                            onDeleteVoiceModel = onDeleteVoiceModel,
                            onRunImageEnhance = onRunImageEnhance,
                            onCancelImageEnhance = onCancelImageEnhance,
                            onDismissImageAiStatus = onDismissImageAiStatus,
                            onRemasterImage = onRemasterImage,
                            onToggleImageBeforeAfter = onToggleImageBeforeAfter,
                            onDisableImageEnhance = onDisableImageEnhance,
                            onDeleteImageModel = onDeleteImageModel,
                            onOpenImageCompareViewer = { onSetShowImageCompare(true) },
                            onToggleKeyframe = onToggleKeyframe,
                            onUpdateEasing = onUpdateKeyframeEasing,
                            onClearKeyframes = onClearKeyframes,
                            onJumpPrevKeyframe = onJumpPrevKeyframe,
                            onJumpNextKeyframe = onJumpNextKeyframe,
                            onClose = { onSetInspectorTab(InspectorTab.NONE) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    val previewModifier = if (isWideProject) {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .heightIn(max = 260.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(0.46f)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    }
                    val manipClip = uiState.selectedClip?.takeIf { sel ->
                        activeTextClips.any { it.id == sel.id } || sel.id == activeOverlayClip?.id || sel.id == activeBaseClip?.id
                    } ?: activeTextClips.lastOrNull() ?: activeOverlayClip ?: activeBaseClip
                    PreviewStage(
                        exoPlayer = if (playerAttached) exoPlayer else null,
                        overlayPlayer = if (playerAttached) overlayPlayer else null,
                        project = project,
                        playheadMsProvider = playheadProvider,
                        baseClip = activeBaseClip,
                        overlayClip = activeOverlayClip,
                        textClips = activeTextClips,
                        selectedClipId = uiState.selectedClipId,
                        bypassSelectedTextInOut = isTextStaticEditMode,
                        textAnimPreviewLocalMsProvider = textAnimPreviewProvider,
                        manipulatedClip = manipClip,
                        showSafeGuides = prefs.showSafeGuides,
                        showTransformHandles = (uiState.inspectorTab == InspectorTab.TRANSFORM || uiState.inspectorTab == InspectorTab.KEYFRAMES) && manipClip != null,
                        snapEnabled = project.snappingEnabled,
                        isPortraitWideAdaptive = isWideProject,
                        onTapClipToAdjust = { clipId ->
                            onSelectAndOpenTransform(clipId)
                        },
                        onDoubleTapTextToEdit = { clipId ->
                            onSelectAndOpenTextEdit(clipId)
                        },
                        onTransformChange = { clipId, commit, updater ->
                            if (uiState.selectedClipId != clipId) {
                                onSelectClip(clipId)
                            }
                            onUpdateClip(commit, updater)
                        },
                        modifier = previewModifier
                    )
                }

                TransportStrip(
                    playheadMsProvider = playheadProvider,
                    totalDurationMs = project.totalDurationMs,
                    isPlaying = uiState.isPlaying,
                    selectedClip = uiState.selectedClip,
                    rippleEnabled = project.rippleModeEnabled,
                    snapEnabled = project.snappingEnabled,
                    onTogglePlay = { onSetPlaying(!uiState.isPlaying) },
                    onStepFrame = onStepFrame,
                    onToggleKeyframe = {
                        val sel = uiState.selectedClip
                        if (sel != null) {
                            val localMs = (playheadState.longValue - sel.startPositionMs).coerceIn(0L, sel.timelineDurationMs)
                            val hadKf = sel.hasKeyframeAt(localMs)
                            onToggleKeyframe(null)
                            statusBannerText = if (hadKf) "Keyframe removido" else "Keyframe adicionado"
                            statusBannerNonce++
                        }
                    },
                    onToggleRipple = {
                        val next = !project.rippleModeEnabled
                        statusBannerText = if (next) rippleOnMsg else rippleOffMsg
                        statusBannerNonce++
                        onToggleRipple()
                    },
                    onToggleSnap = {
                        val next = !project.snappingEnabled
                        statusBannerText = if (next) snapOnMsg else snapOffMsg
                        statusBannerNonce++
                        onToggleSnap()
                    }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (isLandscape) 0.48f else if (isWideProject) 1f else 0.54f)
                ) {
                    MultiTrackTimeline(
                        project = project,
                        playheadMsProvider = playheadProvider,
                        externalSeekNonce = uiState.externalSeekNonce,
                        isPlaying = uiState.isPlaying,
                        selectedClipId = uiState.selectedClipId,
                        snapGuideMs = uiState.snapGuideMs,
                        smoothScrollRequest = uiState.smoothScrollRequest,
                        onClearSmoothScroll = onClearSmoothScroll,
                        onClearSnapGuide = onClearSnapGuide,
                        splitEffect = uiState.splitEffect,
                        onSplitEffectFinished = onSplitEffectFinished,
                        deleteEffect = uiState.deleteEffect,
                        onDeleteEffectFinished = onDeleteEffectFinished,
                        audioMorphEffect = uiState.audioMorphEffect,
                        onAudioMorphFinished = onAudioMorphFinished,
                        onRequestConvertVideoToAudio = onRequestConvertToAudio,
                        pixelsPerSecond = uiState.pixelsPerSecond,
                        thumbnailStrips = uiState.thumbnailStrips,
                        waveforms = uiState.waveforms,
                        onScrubPlayhead = onScrub,
                        onScrubActiveChange = { isTimelineScrubbing = it },
                        onSelectClip = onSelectClip,
                        onMoveClip = onMoveClip,
                        onTrimStart = onTrimStart,
                        onTrimEnd = onTrimEnd,
                        onZoomChange = onZoomChange,
                        onToggleTrackMute = onToggleTrackMute,
                        onToggleTrackLock = onToggleTrackLock,
                        onToggleTrackVisibility = onToggleTrackVisibility,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 84.dp)
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = statusBannerText != null,
                        enter = scaleIn(
                            initialScale = 0.86f,
                            animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                        ) + fadeIn(),
                        exit = scaleOut(targetScale = 0.9f) + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 34.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.inverseSurface,
                            tonalElevation = 6.dp,
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = statusBannerText.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                            )
                        }
                    }

                    val showPortraitDock = !isLandscape && uiState.inspectorTab != InspectorTab.NONE && !isPortraitTextComposerOpen

                    AnimatedContent(
                        targetState = showPortraitDock,
                        transitionSpec = {
                            (expandVertically(CalyMotion.spatialSpring(prefs.motionPreference)) + fadeIn()) togetherWith
                                (shrinkVertically(CalyMotion.effectsSpring(prefs.motionPreference)) + fadeOut())
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                        label = "bottomDockSwap"
                    ) { dockOpen ->
                        if (dockOpen) {
                            ClipInspectorPanel(
                                clip = uiState.selectedClip,
                                tab = uiState.inspectorTab,
                                playheadMs = if (uiState.inspectorTab == InspectorTab.KEYFRAMES || !uiState.isPlaying) playheadState.longValue else 0L,
                                isPlaying = uiState.isPlaying,
                                hardwareProfile = hardwareProfile,
                                voiceAiProgress = voiceAiProgress,
                                imageAiProgress = imageAiProgress,
                                onUpdateClip = onUpdateClip,
                                onPickCustomFont = { fontPicker.launch(arrayOf("*/*")) },
                                onTriggerTextAnimPreview = { textAnimPreviewNonce++ },
                                onDetectBeats = onDetectBeats,
                                onClearBeats = onClearBeats,
                                onRunVoiceEnhance = onRunVoiceEnhance,
                                onCancelVoiceEnhance = onCancelVoiceEnhance,
                                onDismissVoiceAiStatus = onDismissVoiceAiStatus,
                                onRemasterVoice = onRemasterVoice,
                                onToggleVoiceBeforeAfter = onToggleVoiceBeforeAfter,
                                onDisableVoiceEnhance = onDisableVoiceEnhance,
                                onDeleteVoiceModel = onDeleteVoiceModel,
                                onRunImageEnhance = onRunImageEnhance,
                                onCancelImageEnhance = onCancelImageEnhance,
                                onDismissImageAiStatus = onDismissImageAiStatus,
                                onRemasterImage = onRemasterImage,
                                onToggleImageBeforeAfter = onToggleImageBeforeAfter,
                                onDisableImageEnhance = onDisableImageEnhance,
                                onDeleteImageModel = onDeleteImageModel,
                                onOpenImageCompareViewer = { onSetShowImageCompare(true) },
                                onToggleKeyframe = onToggleKeyframe,
                                onUpdateEasing = onUpdateKeyframeEasing,
                                onClearKeyframes = onClearKeyframes,
                                onJumpPrevKeyframe = onJumpPrevKeyframe,
                                onJumpNextKeyframe = onJumpNextKeyframe,
                                onClose = { onSetInspectorTab(InspectorTab.NONE) }
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                shadowElevation = 10.dp,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                val toolbarModeKey = when (uiState.selectedClip?.kind) {
                                    MediaKind.AUDIO -> "AUDIO"
                                    MediaKind.TEXT -> "TEXT"
                                    MediaKind.VIDEO -> "VIDEO"
                                    MediaKind.IMAGE -> "IMAGE"
                                    null -> "PROJECT"
                                }
                                AnimatedContent(
                                    targetState = toolbarModeKey,
                                    transitionSpec = {
                                        (scaleIn(
                                            initialScale = 0.92f,
                                            animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                                        ) + fadeIn()) togetherWith (scaleOut(
                                            targetScale = 0.92f,
                                            animationSpec = CalyMotion.effectsSpring(prefs.motionPreference)
                                        ) + fadeOut())
                                    },
                                    label = "toolbarMode"
                                ) { mode ->
                                    Row(
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        when (mode) {
                                            "AUDIO" -> {
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = stringResource(R.string.editor_split),
                                                    active = false,
                                                    emphasized = true,
                                                    onClick = onSplit
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = CalyIcons.VoiceAi,
                                                    label = "Voz IA",
                                                    active = uiState.inspectorTab == InspectorTab.VOICE_AI,
                                                    onClick = { onSetInspectorTab(InspectorTab.VOICE_AI) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    label = stringResource(R.string.editor_volume_tab),
                                                    active = uiState.inspectorTab == InspectorTab.AUDIO,
                                                    onClick = { onSetInspectorTab(InspectorTab.AUDIO) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoGraph,
                                                    label = stringResource(R.string.editor_keyframes_tab),
                                                    active = uiState.inspectorTab == InspectorTab.KEYFRAMES,
                                                    onClick = { onSetInspectorTab(InspectorTab.KEYFRAMES) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.TrendingUp,
                                                    label = stringResource(R.string.editor_fade_tab),
                                                    active = uiState.inspectorTab == InspectorTab.FADE,
                                                    onClick = { onSetInspectorTab(InspectorTab.FADE) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.MusicNote,
                                                    label = stringResource(R.string.editor_pitch_tab),
                                                    active = uiState.inspectorTab == InspectorTab.PITCH_SPEED,
                                                    onClick = { onSetInspectorTab(InspectorTab.PITCH_SPEED) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Equalizer,
                                                    label = stringResource(R.string.editor_eq_tab),
                                                    active = uiState.inspectorTab == InspectorTab.AUDIO_EQ,
                                                    onClick = { onSetInspectorTab(InspectorTab.AUDIO_EQ) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoAwesome,
                                                    label = stringResource(R.string.editor_beats_tab),
                                                    active = uiState.inspectorTab == InspectorTab.BEATS,
                                                    onClick = { onSetInspectorTab(InspectorTab.BEATS) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCopy,
                                                    label = stringResource(R.string.editor_duplicate),
                                                    active = false,
                                                    onClick = onDuplicate
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Delete,
                                                    label = stringResource(R.string.editor_delete),
                                                    active = false,
                                                    destructive = true,
                                                    onClick = onDelete
                                                )
                                            }
                                            "TEXT" -> {
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Edit,
                                                    label = "Editar",
                                                    active = uiState.inspectorTab == InspectorTab.TEXT_EDIT,
                                                    emphasized = true,
                                                    onClick = { onSetInspectorTab(InspectorTab.TEXT_EDIT) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoAwesome,
                                                    label = "Estilos",
                                                    active = uiState.inspectorTab == InspectorTab.TEXT_PRESETS,
                                                    onClick = { onSetInspectorTab(InspectorTab.TEXT_PRESETS) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.FontDownload,
                                                    label = "Fonte",
                                                    active = uiState.inspectorTab == InspectorTab.TEXT_FONT,
                                                    onClick = { onSetInspectorTab(InspectorTab.TEXT_FONT) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.FormatColorText,
                                                    label = "Visual",
                                                    active = uiState.inspectorTab == InspectorTab.TEXT_STYLE,
                                                    onClick = { onSetInspectorTab(InspectorTab.TEXT_STYLE) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Animation,
                                                    label = "Animação",
                                                    active = uiState.inspectorTab == InspectorTab.TEXT_ANIMATION,
                                                    onClick = { onSetInspectorTab(InspectorTab.TEXT_ANIMATION) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Tune,
                                                    label = stringResource(R.string.editor_transform),
                                                    active = uiState.inspectorTab == InspectorTab.TRANSFORM,
                                                    onClick = { onSetInspectorTab(InspectorTab.TRANSFORM) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoGraph,
                                                    label = stringResource(R.string.editor_keyframes_tab),
                                                    active = uiState.inspectorTab == InspectorTab.KEYFRAMES,
                                                    onClick = { onSetInspectorTab(InspectorTab.KEYFRAMES) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = stringResource(R.string.editor_split),
                                                    active = false,
                                                    onClick = onSplit
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCopy,
                                                    label = stringResource(R.string.editor_duplicate),
                                                    active = false,
                                                    onClick = onDuplicate
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Delete,
                                                    label = stringResource(R.string.editor_delete),
                                                    active = false,
                                                    destructive = true,
                                                    onClick = onDelete
                                                )
                                            }
                                            "VIDEO" -> {
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = stringResource(R.string.editor_split),
                                                    active = false,
                                                    emphasized = true,
                                                    onClick = onSplit
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = CalyIcons.VoiceAi,
                                                    label = "Voz IA",
                                                    active = uiState.inspectorTab == InspectorTab.VOICE_AI,
                                                    onClick = { onSetInspectorTab(InspectorTab.VOICE_AI) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Speed,
                                                    label = stringResource(R.string.editor_speed_tab),
                                                    active = uiState.inspectorTab == InspectorTab.SPEED,
                                                    onClick = { onSetInspectorTab(InspectorTab.SPEED) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Tune,
                                                    label = stringResource(R.string.editor_transform),
                                                    active = uiState.inspectorTab == InspectorTab.TRANSFORM,
                                                    onClick = { onSetInspectorTab(InspectorTab.TRANSFORM) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoGraph,
                                                    label = stringResource(R.string.editor_keyframes_tab),
                                                    active = uiState.inspectorTab == InspectorTab.KEYFRAMES,
                                                    onClick = { onSetInspectorTab(InspectorTab.KEYFRAMES) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.MovieFilter,
                                                    label = stringResource(R.string.editor_color),
                                                    active = uiState.inspectorTab == InspectorTab.COLOR,
                                                    onClick = { onSetInspectorTab(InspectorTab.COLOR) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    label = stringResource(R.string.editor_audio_tab),
                                                    active = uiState.inspectorTab == InspectorTab.AUDIO,
                                                    onClick = { onSetInspectorTab(InspectorTab.AUDIO) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCopy,
                                                    label = stringResource(R.string.editor_duplicate),
                                                    active = false,
                                                    onClick = onDuplicate
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Delete,
                                                    label = stringResource(R.string.editor_delete),
                                                    active = false,
                                                    destructive = true,
                                                    onClick = onDelete
                                                )
                                            }
                                            "IMAGE" -> {
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = stringResource(R.string.editor_split),
                                                    active = false,
                                                    emphasized = true,
                                                    onClick = onSplit
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = CalyIcons.ImageUpscaleAi,
                                                    label = "Melhorar IA",
                                                    active = uiState.inspectorTab == InspectorTab.IMAGE_AI,
                                                    emphasized = uiState.selectedClip?.imageConfig?.enhanceEnabled != true,
                                                    onClick = { onSetInspectorTab(InspectorTab.IMAGE_AI) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Tune,
                                                    label = stringResource(R.string.editor_transform),
                                                    active = uiState.inspectorTab == InspectorTab.TRANSFORM,
                                                    onClick = { onSetInspectorTab(InspectorTab.TRANSFORM) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AutoGraph,
                                                    label = stringResource(R.string.editor_keyframes_tab),
                                                    active = uiState.inspectorTab == InspectorTab.KEYFRAMES,
                                                    onClick = { onSetInspectorTab(InspectorTab.KEYFRAMES) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.MovieFilter,
                                                    label = stringResource(R.string.editor_color),
                                                    active = uiState.inspectorTab == InspectorTab.COLOR,
                                                    onClick = { onSetInspectorTab(InspectorTab.COLOR) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCopy,
                                                    label = stringResource(R.string.editor_duplicate),
                                                    active = false,
                                                    onClick = onDuplicate
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Delete,
                                                    label = stringResource(R.string.editor_delete),
                                                    active = false,
                                                    destructive = true,
                                                    onClick = onDelete
                                                )
                                            }
                                            else -> {
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.AddPhotoAlternate,
                                                    label = stringResource(R.string.editor_add_media),
                                                    active = false,
                                                    emphasized = true,
                                                    onClick = {
                                                        visualMediaPicker.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                                        )
                                                    }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.PictureInPictureAlt,
                                                    label = stringResource(R.string.editor_add_overlay),
                                                    active = false,
                                                    onClick = {
                                                        overlayMediaPicker.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                                        )
                                                    }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Title,
                                                    label = "Texto",
                                                    active = false,
                                                    onClick = onAddText
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.GraphicEq,
                                                    label = stringResource(R.string.editor_add_audio),
                                                    active = false,
                                                    onClick = { audioPicker.launch(arrayOf("audio/*")) }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.ContentCut,
                                                    label = stringResource(R.string.editor_split),
                                                    active = false,
                                                    onClick = onSplit
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Layers,
                                                    label = stringResource(R.string.editor_add_track),
                                                    active = showAddTrackMenu,
                                                    onClick = {
                                                        showAspectMenu = false
                                                        showAddTrackMenu = !showAddTrackMenu
                                                    }
                                                )
                                                ExpressiveToolbarItem(
                                                    icon = Icons.Rounded.Palette,
                                                    label = "Tema",
                                                    active = false,
                                                    onClick = onOpenSettings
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

            androidx.compose.animation.AnimatedVisibility(
                visible = isPortraitTextComposerOpen,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                ) + fadeIn(tween(150)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = CalyMotion.effectsSpring(prefs.motionPreference)
                ) + fadeOut(tween(120)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val activeText = uiState.selectedClip
                if (activeText != null && activeText.kind == MediaKind.TEXT) {
                    ExpressiveTextComposerBar(
                        clip = activeText,
                        onUpdateClip = onUpdateClip,
                        onSwitchTab = { nextTab -> onSetInspectorTab(nextTab) },
                        onDone = { onSetInspectorTab(InspectorTab.NONE) }
                    )
                }
            }

            if (showAspectMenu || showAddTrackMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(showAspectMenu, showAddTrackMenu) {
                            detectTapGestures {
                                showAspectMenu = false
                                showAddTrackMenu = false
                            }
                        }
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showAspectMenu,
                enter = scaleIn(
                    initialScale = 0.88f,
                    animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                ) + fadeIn(tween(140)),
                exit = scaleOut(targetScale = 0.90f) + fadeOut(tween(110)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 52.dp, top = 52.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 10.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AspectRatio.entries.forEach { ratio ->
                            val selected = ratio == project.aspectRatio
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        showAspectMenu = false
                                        onSetAspectRatio(ratio)
                                    }
                            ) {
                                Text(
                                    text = ratio.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showAddTrackMenu,
                enter = scaleIn(
                    initialScale = 0.88f,
                    animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                ) + fadeIn(tween(140)),
                exit = scaleOut(targetScale = 0.90f) + fadeOut(tween(110)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 10.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            TrackType.VIDEO to "+ Vídeo",
                            TrackType.OVERLAY to "+ Overlay",
                            TrackType.TEXT to "+ Texto",
                            TrackType.AUDIO to "+ Áudio"
                        ).forEach { (type, label) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        showAddTrackMenu = false
                                        onAddTrack(type)
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val exportCoverBitmap = remember(project, uiState.thumbnailStrips) {
        val firstVisual = project.tracks
            .asSequence()
            .filter { it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY }
            .flatMap { it.clips.asSequence() }
            .firstOrNull()
        firstVisual?.let { uiState.thumbnailStrips[it.id]?.firstOrNull() }
    }

    androidx.compose.animation.AnimatedVisibility(
        visible = uiState.showExportSheet,
        enter = fadeIn(tween(240)) +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
            ) +
            slideInVertically(
                initialOffsetY = { it / 12 },
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
            ),
        exit = fadeOut(tween(180)) +
            scaleOut(targetScale = 0.96f) +
            slideOutVertically(targetOffsetY = { it / 14 })
    ) {
        ExportStudioOverlay(
            project = project,
            coverBitmap = exportCoverBitmap,
            hardwareProfile = hardwareProfile,
            exportState = exportState,
            onUpdateSettings = onUpdateExportSettings,
            onStartExport = onStartExport,
            onCancelExport = onCancelExport,
            onDismiss = { onShowExport(false) }
        )
    }

    val compareTargetClip = uiState.selectedClip?.takeIf {
        it.kind == MediaKind.IMAGE && it.imageConfig.enhanceEnabled && !it.imageConfig.enhancedImagePath.isNullOrBlank()
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = uiState.showImageCompareViewer && compareTargetClip != null,
        enter = fadeIn(tween(240)) +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
            ),
        exit = fadeOut(tween(180)) +
            scaleOut(targetScale = 0.96f)
    ) {
        if (compareTargetClip != null) {
            ImageAiCompareOverlay(
                clip = compareTargetClip,
                onStrengthChange = { v -> onRemasterImage(compareTargetClip.imageConfig.enhancePreset, v, false) },
                onStrengthFinished = { onRemasterImage(compareTargetClip.imageConfig.enhancePreset, compareTargetClip.imageConfig.enhanceStrength, true) },
                onDismiss = { onSetShowImageCompare(false) }
            )
        }
    }

    val pendingConvert = uiState.pendingAudioConversion
    if (pendingConvert != null) {
        ConvertVideoToAudioDialog(
            pending = pendingConvert,
            onConvertOnlyAudio = { onConfirmConvertToAudio(false) },
            onExtractCopy = { onConfirmConvertToAudio(true) },
            onDismiss = onDismissConvertToAudio
        )
    }
}

@Composable
private fun EditorTopBar(
    project: CalyProject,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleAspectMenu: () -> Unit,
    onOpenExport: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleAspectMenu)
            ) {
                Text(
                    text = "${project.aspectRatio.label}  •  ${project.frameRate}fps",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.editor_undo),
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.Redo,
                contentDescription = stringResource(R.string.editor_redo),
                modifier = Modifier.size(20.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(100.dp))
                .clickable(onClick = onOpenExport)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Upload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.editor_export),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@UnstableApi
@Composable
private fun PreviewStage(
    exoPlayer: ExoPlayer?,
    overlayPlayer: ExoPlayer?,
    project: CalyProject,
    playheadMsProvider: () -> Long,
    baseClip: Clip?,
    overlayClip: Clip?,
    textClips: List<Clip>,
    selectedClipId: String?,
    bypassSelectedTextInOut: Boolean,
    textAnimPreviewLocalMsProvider: () -> Long,
    manipulatedClip: Clip?,
    showSafeGuides: Boolean,
    showTransformHandles: Boolean,
    snapEnabled: Boolean,
    isPortraitWideAdaptive: Boolean,
    onTapClipToAdjust: (String) -> Unit,
    onDoubleTapTextToEdit: (String) -> Unit,
    onTransformChange: (clipId: String, commit: Boolean, (Clip) -> Clip) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val animatedRatio by animateFloatAsState(
        targetValue = project.aspectRatio.ratio,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "previewRatio"
    )

    if (isPortraitWideAdaptive) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(animatedRatio)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                    RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            PreviewCanvasContent(
                exoPlayer = exoPlayer,
                overlayPlayer = overlayPlayer,
                playheadMsProvider = playheadMsProvider,
                baseClip = baseClip,
                overlayClip = overlayClip,
                textClips = textClips,
                selectedClipId = selectedClipId,
                bypassSelectedTextInOut = bypassSelectedTextInOut,
                textAnimPreviewLocalMsProvider = textAnimPreviewLocalMsProvider,
                manipulatedClip = manipulatedClip,
                showSafeGuides = showSafeGuides,
                showTransformHandles = showTransformHandles,
                snapEnabled = snapEnabled,
                onTapClipToAdjust = onTapClipToAdjust,
                onDoubleTapTextToEdit = onDoubleTapTextToEdit,
                onTransformChange = onTransformChange
            )
        }
    } else {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val containerRatio = if (availH > 0.dp) availW / availH else 1f
            val frameW = if (animatedRatio >= containerRatio) availW else availH * animatedRatio
            val frameH = if (animatedRatio >= containerRatio) availW / animatedRatio else availH

            Box(
                modifier = Modifier
                    .width(frameW)
                    .height(frameH)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                        RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                PreviewCanvasContent(
                    exoPlayer = exoPlayer,
                    overlayPlayer = overlayPlayer,
                    playheadMsProvider = playheadMsProvider,
                    baseClip = baseClip,
                    overlayClip = overlayClip,
                    textClips = textClips,
                    selectedClipId = selectedClipId,
                    bypassSelectedTextInOut = bypassSelectedTextInOut,
                    textAnimPreviewLocalMsProvider = textAnimPreviewLocalMsProvider,
                    manipulatedClip = manipulatedClip,
                    showSafeGuides = showSafeGuides,
                    showTransformHandles = showTransformHandles,
                    snapEnabled = snapEnabled,
                    onTapClipToAdjust = onTapClipToAdjust,
                    onDoubleTapTextToEdit = onDoubleTapTextToEdit,
                    onTransformChange = onTransformChange
                )
            }
        }
    }
}

private fun computeFittedMediaSize(
    canvasSize: IntSize,
    mediaRatio: Float,
    fillCanvas: Boolean
): Pair<Float, Float> {
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    if (fillCanvas) return cw to ch
    val safeRatio = mediaRatio.coerceIn(0.15f, 6f)
    val canvasRatio = cw / ch
    return if (safeRatio >= canvasRatio) {
        cw to (cw / safeRatio)
    } else {
        (ch * safeRatio) to ch
    }
}

private fun isPointInsideFittedClip(
    point: Offset,
    clip: Clip,
    playheadMs: Long,
    mediaRatio: Float,
    canvasSize: IntSize,
    isOverlay: Boolean,
    marginPx: Float
): Boolean {
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val t = clip.evaluateTransformAt(localMs)
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    val fillCanvas = !isOverlay && t.scaleMode == VideoScaleMode.FILL
    val (fitW, fitH) = computeFittedMediaSize(canvasSize, mediaRatio, fillCanvas)
    val cx = cw * (0.5f + t.translationX)
    val cy = ch * (0.5f + t.translationY)
    val dx = point.x - cx
    val dy = point.y - cy
    val rad = Math.toRadians(-t.rotationDegrees.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val localX = dx * cosA - dy * sinA
    val localY = dx * sinA + dy * cosA
    val halfW = fitW * 0.5f * t.scale + marginPx
    val halfH = fitH * 0.5f * t.scale + marginPx
    return abs(localX) <= halfW && abs(localY) <= halfH
}

private fun isPointInsideTextClip(
    point: Offset,
    clip: Clip,
    playheadMs: Long,
    canvasSize: IntSize,
    marginPx: Float
): Boolean {
    val cfg = clip.textConfig ?: return false
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val t = clip.evaluateTransformAt(localMs)
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    val metrics = CalyTextRenderer.measureTextBounds(cfg, cw, ch)
    val cx = cw * (0.5f + t.translationX)
    val cy = ch * (0.5f + t.translationY)
    val dx = point.x - cx
    val dy = point.y - cy
    val rad = Math.toRadians(-t.rotationDegrees.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val localX = dx * cosA - dy * sinA
    val localY = dx * sinA + dy * cosA
    val halfW = metrics.boxWidthPx * 0.5f * t.scale + marginPx
    val halfH = metrics.boxHeightPx * 0.5f * t.scale + marginPx
    return abs(localX) <= halfW && abs(localY) <= halfH
}

@UnstableApi
@Composable
private fun PreviewCanvasContent(
    exoPlayer: ExoPlayer?,
    overlayPlayer: ExoPlayer?,
    playheadMsProvider: () -> Long,
    baseClip: Clip?,
    overlayClip: Clip?,
    textClips: List<Clip>,
    selectedClipId: String?,
    bypassSelectedTextInOut: Boolean,
    textAnimPreviewLocalMsProvider: () -> Long,
    manipulatedClip: Clip?,
    showSafeGuides: Boolean,
    showTransformHandles: Boolean,
    snapEnabled: Boolean,
    onTapClipToAdjust: (String) -> Unit,
    onDoubleTapTextToEdit: (String) -> Unit,
    onTransformChange: (clipId: String, commit: Boolean, (Clip) -> Clip) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isGesturing by remember { mutableStateOf(false) }
    val measuredRatios = remember { mutableStateMapOf<String, Float>() }

    fun ratioForClip(clip: Clip): Float {
        measuredRatios[clip.mediaUri]?.let { return it }
        return if (clip.width > 0 && clip.height > 0) {
            clip.width.toFloat() / clip.height.toFloat()
        } else {
            16f / 9f
        }
    }

    val hitMarginPx = with(density) { 14.dp.toPx() }
    val latestBaseClip by rememberUpdatedState(baseClip)
    val latestOverlayClip by rememberUpdatedState(overlayClip)
    val latestTextClips by rememberUpdatedState(textClips)
    val latestManipClip by rememberUpdatedState(manipulatedClip)
    val latestSnapEnabled by rememberUpdatedState(snapEnabled)
    val latestOnTapAdjust by rememberUpdatedState(onTapClipToAdjust)
    val latestOnDoubleTapText by rememberUpdatedState(onDoubleTapTextToEdit)
    val latestOnTransform by rememberUpdatedState(onTransformChange)

    fun resolveHitClip(position: Offset): Clip? {
        val posMs = playheadMsProvider()
        for (txt in latestTextClips.asReversed()) {
            if (isPointInsideTextClip(position, txt, posMs, canvasSize, hitMarginPx)) {
                return txt
            }
        }
        val ov = latestOverlayClip
        if (ov != null && isPointInsideFittedClip(position, ov, posMs, ratioForClip(ov), canvasSize, isOverlay = true, marginPx = hitMarginPx)) {
            return ov
        }
        return latestBaseClip ?: ov ?: latestTextClips.lastOrNull()
    }

    val textIdsKey = remember(textClips) { textClips.map { it.id } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(baseClip?.id, overlayClip?.id, textIdsKey) {
                if (baseClip == null && overlayClip == null && textClips.isEmpty()) return@pointerInput
                detectTapGestures(
                    onTap = { tapPos ->
                        val hit = resolveHitClip(tapPos) ?: return@detectTapGestures
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnTapAdjust(hit.id)
                    },
                    onDoubleTap = { tapPos ->
                        val hit = resolveHitClip(tapPos) ?: return@detectTapGestures
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        if (hit.kind == MediaKind.TEXT) {
                            latestOnDoubleTapText(hit.id)
                            return@detectTapGestures
                        }
                        val resetScale = if (hit.id == latestOverlayClip?.id) 0.58f else 1f
                        latestOnTransform(hit.id, true) {
                            val localMs = (playheadMsProvider() - it.startPositionMs).coerceIn(0L, it.timelineDurationMs)
                            it.copy(
                                transform = it.evaluateTransformAt(localMs).copy(
                                    scale = resetScale,
                                    translationX = 0f,
                                    translationY = 0f,
                                    rotationDegrees = 0f
                                )
                            )
                        }
                    }
                )
            }
            .pointerInput(baseClip?.id, overlayClip?.id, textIdsKey) {
                if (baseClip == null && overlayClip == null && textClips.isEmpty()) return@pointerInput
                awaitEachGesture {
                    val touchSlop = viewConfiguration.touchSlop
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val targetClip = resolveHitClip(firstDown.position) ?: latestManipClip ?: return@awaitEachGesture
                    val targetId = targetClip.id
                    val startLocalMs = (playheadMsProvider() - targetClip.startPositionMs).coerceIn(0L, targetClip.timelineDurationMs)
                    val startTransform = targetClip.evaluateTransformAt(startLocalMs)
                    var rawScale = startTransform.scale
                    var rawRot = startTransform.rotationDegrees
                    var rawX = startTransform.translationX
                    var rawY = startTransform.translationY
                    var pastTouchSlop = false
                    var zoomAcc = 1f
                    var rotAcc = 0f
                    var panAcc = Offset.Zero
                    var didMutate = false
                    var wasSnappedX = abs(rawX) < 0.001f
                    var wasSnappedY = abs(rawY) < 0.001f

                    try {
                        do {
                            val event = awaitPointerEvent()
                            val canceled = event.changes.any { it.isConsumed }
                            if (!canceled) {
                                val zoomChange = event.calculateZoom()
                                val rotationChange = event.calculateRotation()
                                val panChange = event.calculatePan()

                                if (!pastTouchSlop) {
                                    zoomAcc *= zoomChange
                                    rotAcc += rotationChange
                                    panAcc += panChange
                                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                    val zoomMotion = abs(1f - zoomAcc) * centroidSize
                                    val rotMotion = abs(rotAcc * Math.PI.toFloat() * centroidSize / 180f)
                                    val panMotion = panAcc.getDistance()
                                    if (zoomMotion > touchSlop || rotMotion > touchSlop || panMotion > touchSlop) {
                                        pastTouchSlop = true
                                        isGesturing = true
                                    }
                                }

                                if (pastTouchSlop) {
                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                    if (zoomChange != 1f || rotationChange != 0f || panChange != Offset.Zero) {
                                        rawScale = (rawScale * zoomChange).coerceIn(0.20f, 3f)
                                        rawRot = ((rawRot + rotationChange + 180f) % 360f + 360f) % 360f - 180f
                                        rawX = (rawX + panChange.x / w).coerceIn(-0.92f, 0.92f)
                                        rawY = (rawY + panChange.y / h).coerceIn(-0.92f, 0.92f)

                                        val snapOn = latestSnapEnabled
                                        val outX = if (snapOn && abs(rawX) < 0.014f) 0f else rawX
                                        val outY = if (snapOn && abs(rawY) < 0.014f) 0f else rawY
                                        val outRot = if (snapOn) {
                                            when {
                                                abs(rawRot) < 2.0f -> 0f
                                                abs(rawRot - 90f) < 2.0f -> 90f
                                                abs(rawRot + 90f) < 2.0f -> -90f
                                                else -> rawRot
                                            }
                                        } else {
                                            rawRot
                                        }

                                        val nowSnappedX = snapOn && outX == 0f
                                        val nowSnappedY = snapOn && outY == 0f
                                        if (prefs.hapticFeedbackEnabled && ((nowSnappedX && !wasSnappedX) || (nowSnappedY && !wasSnappedY))) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        wasSnappedX = nowSnappedX
                                        wasSnappedY = nowSnappedY

                                        didMutate = true
                                        latestOnTransform(targetId, false) {
                                            val localMs = (playheadMsProvider() - it.startPositionMs).coerceIn(0L, it.timelineDurationMs)
                                            it.copy(
                                                transform = it.evaluateTransformAt(localMs).copy(
                                                    scale = rawScale,
                                                    rotationDegrees = outRot,
                                                    translationX = outX,
                                                    translationY = outY
                                                )
                                            )
                                        }
                                    }
                                    event.changes.forEach { change ->
                                        if (change.position != change.previousPosition) {
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        } while (!canceled && event.changes.any { it.pressed })
                    } finally {
                        isGesturing = false
                        if (didMutate) {
                            latestOnTransform(targetId, true) { it }
                        }
                    }
                }
            }
    ) {
        val hasVisual = baseClip != null || overlayClip != null || textClips.isNotEmpty()

        if (baseClip != null) {
            ClipPreviewLayer(
                clip = baseClip,
                playheadMsProvider = playheadMsProvider,
                player = exoPlayer,
                canvasSize = canvasSize,
                mediaRatio = ratioForClip(baseClip),
                isOverlay = false,
                onMeasuredRatio = { measuredRatios[baseClip.mediaUri] = it },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (overlayClip != null) {
            ClipPreviewLayer(
                clip = overlayClip,
                playheadMsProvider = playheadMsProvider,
                player = overlayPlayer,
                canvasSize = canvasSize,
                mediaRatio = ratioForClip(overlayClip),
                isOverlay = true,
                onMeasuredRatio = { measuredRatios[overlayClip.mediaUri] = it },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (textClips.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val posMs = playheadMsProvider()
                val animOverrideMs = textAnimPreviewLocalMsProvider()
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    for (txt in textClips) {
                        val isAnimDemo = animOverrideMs >= 0L && txt.id == selectedClipId
                        val localMs = if (isAnimDemo) {
                            animOverrideMs.coerceIn(0L, txt.timelineDurationMs)
                        } else {
                            (posMs - txt.startPositionMs).coerceIn(0L, txt.timelineDurationMs)
                        }
                        val bypassInOut = !isAnimDemo && bypassSelectedTextInOut && txt.id == selectedClipId
                        CalyTextRenderer.drawTextClip(
                            canvas = native,
                            clip = txt,
                            localMs = localMs,
                            canvasWidth = size.width,
                            canvasHeight = size.height,
                            bypassInOutAnimation = bypassInOut
                        )
                    }
                }
            }
        }

        if (manipulatedClip != null && (showTransformHandles || isGesturing)) {
            val isManipOverlay = manipulatedClip.id == overlayClip?.id
            InteractiveTransformHandlesOverlay(
                clip = manipulatedClip,
                playheadMs = playheadMsProvider(),
                canvasSize = canvasSize,
                mediaRatio = ratioForClip(manipulatedClip),
                isOverlay = isManipOverlay,
                accentColor = primaryColor,
                snapEnabled = snapEnabled,
                externalGesturing = isGesturing,
                onDragStateChanged = { isGesturing = it },
                onTransformChange = { commit, updater ->
                    onTransformChange(manipulatedClip.id, commit, updater)
                }
            )
        }

        if (!hasVisual) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = stringResource(R.string.editor_empty_preview),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (showSafeGuides) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val guideColor = Color.White.copy(alpha = 0.25f)
                val w = size.width
                val h = size.height
                drawLine(guideColor, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.5f)
                drawLine(guideColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), 1.5f)
                drawLine(guideColor, Offset(0f, h / 3f), Offset(w, h / 3f), 1.5f)
                drawLine(guideColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), 1.5f)
            }
        }
    }
}

@UnstableApi
@Composable
private fun ClipPreviewLayer(
    clip: Clip,
    playheadMsProvider: () -> Long,
    player: ExoPlayer?,
    canvasSize: IntSize,
    mediaRatio: Float,
    isOverlay: Boolean,
    onMeasuredRatio: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val grade = if (clip.hasColorKeyframes) {
        val localMs = (playheadMsProvider() - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        clip.evaluateColorGradeAt(localMs)
    } else {
        clip.colorGrade
    }
    val baseScaleMode = clip.transform.scaleMode
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    val (fitW, fitH) = computeFittedMediaSize(
        canvasSize = canvasSize,
        mediaRatio = mediaRatio,
        fillCanvas = !isOverlay && baseScaleMode == VideoScaleMode.FILL
    )
    val fitWDp = with(density) { fitW.toDp() }
    val fitHDp = with(density) { fitH.toDp() }

    val resizeMode = if (isOverlay) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    } else when (baseScaleMode) {
        VideoScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    val sizeModifier = if (isOverlay && canvasSize.width > 1 && canvasSize.height > 1) {
        modifier.requiredSize(fitWDp, fitHDp)
    } else {
        modifier.fillMaxSize()
    }

    val latestClip by rememberUpdatedState(clip)
    val latestPlayheadProvider by rememberUpdatedState(playheadMsProvider)
    val layerModifier = sizeModifier
        .graphicsLayer {
            val c = latestClip
            val t = if (c.hasTransformKeyframes) {
                val localMs = (latestPlayheadProvider() - c.startPositionMs).coerceIn(0L, c.timelineDurationMs)
                c.evaluateTransformAt(localMs)
            } else {
                c.transform
            }
            scaleX = t.scale.coerceIn(0.20f, 3f)
            scaleY = t.scale.coerceIn(0.20f, 3f)
            translationX = t.translationX * cw
            translationY = t.translationY * ch
            rotationZ = t.rotationDegrees
            alpha = t.opacity.coerceIn(0f, 1f)
            if (isOverlay && t.scale < 0.99f) {
                shape = RoundedCornerShape(12.dp)
                this.clip = true
            }
        }

    if (clip.kind == MediaKind.IMAGE) {
        val imgCfg = clip.imageConfig
        val activeEnhancedPath = imgCfg.enhancedImagePath?.takeIf {
            imgCfg.enhanceEnabled && !imgCfg.bypassCompare && java.io.File(it).exists()
        }
        var imageBitmap by remember(clip.id) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(clip.mediaUri, activeEnhancedPath) {
            val loaded = withContext(Dispatchers.IO) {
                if (activeEnhancedPath != null) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply {
                            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                        }
                        BitmapFactory.decodeFile(activeEnhancedPath, opts)?.asImageBitmap()
                    }.getOrNull()
                } else {
                    CalyImageAiEngine.decodeOrientedBitmap(context, clip.mediaUri, maxInputEdge = 1920)?.asImageBitmap()
                }
            }
            if (loaded != null) {
                imageBitmap = loaded
            }
        }
        LaunchedEffect(imageBitmap) {
            val bmp = imageBitmap ?: return@LaunchedEffect
            if (bmp.width > 0 && bmp.height > 0) {
                onMeasuredRatio(bmp.width.toFloat() / bmp.height.toFloat())
            }
        }
        val composeColorFilter = remember(grade) {
            if (grade.isNeutral) null
            else {
                val cm = buildPreviewColorMatrix(
                    exposure = grade.exposure,
                    contrast = grade.contrast,
                    saturation = grade.saturation,
                    temperature = grade.temperature
                )
                ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(cm.array))
            }
        }
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap!!,
                contentDescription = clip.displayName,
                contentScale = if (isOverlay || baseScaleMode == VideoScaleMode.FILL) ContentScale.Crop else ContentScale.Fit,
                colorFilter = composeColorFilter,
                modifier = layerModifier
            )
        }
    } else if (player != null) {
        AndroidView(
            factory = { ctx ->
                (android.view.LayoutInflater.from(ctx).inflate(R.layout.view_caly_player, null) as PlayerView).apply {
                    this.resizeMode = resizeMode
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && view.tag != grade) {
                    view.tag = grade
                    if (grade.isNeutral) {
                        view.setRenderEffect(null)
                    } else {
                        val cm = buildPreviewColorMatrix(
                            exposure = grade.exposure,
                            contrast = grade.contrast,
                            saturation = grade.saturation,
                            temperature = grade.temperature
                        )
                        view.setRenderEffect(
                            RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                        )
                    }
                }
            },
            onRelease = { view ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    view.setRenderEffect(null)
                }
                view.player = null
            },
            modifier = layerModifier
        )
    }

    if (grade.vignette > 0.01f) {
        Canvas(modifier = layerModifier) {
            val radius = (size.maxDimension * (0.95f - grade.vignette * 0.28f)).coerceAtLeast(1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = (grade.vignette * 0.85f).coerceIn(0f, 0.88f))
                    ),
                    center = center,
                    radius = radius
                )
            )
        }
    }
}

@Composable
private fun InteractiveTransformHandlesOverlay(
    clip: Clip,
    playheadMs: Long,
    canvasSize: IntSize,
    mediaRatio: Float,
    isOverlay: Boolean,
    accentColor: Color,
    snapEnabled: Boolean,
    externalGesturing: Boolean,
    onDragStateChanged: (Boolean) -> Unit,
    onTransformChange: (Boolean, (Clip) -> Clip) -> Unit
) {
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val t = clip.evaluateTransformAt(localMs)
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    val (fitW, fitH) = if (clip.kind == MediaKind.TEXT && clip.textConfig != null) {
        val m = CalyTextRenderer.measureTextBounds(clip.textConfig!!, cw, ch)
        m.boxWidthPx to m.boxHeightPx
    } else {
        computeFittedMediaSize(
            canvasSize = canvasSize,
            mediaRatio = mediaRatio,
            fillCanvas = !isOverlay && t.scaleMode == VideoScaleMode.FILL
        )
    }
    val cx = cw * (0.5f + t.translationX)
    val cy = ch * (0.5f + t.translationY)
    val halfW = (fitW * 0.50f * t.scale).coerceIn(24f, cw * 0.485f)
    val halfH = (fitH * 0.50f * t.scale).coerceIn(20f, ch * 0.485f)
    val rad = Math.toRadians(t.rotationDegrees.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    fun rotateLocal(lx: Float, ly: Float): Offset = Offset(
        x = cx + lx * cosA - ly * sinA,
        y = cy + lx * sinA + ly * cosA
    )

    val tl = rotateLocal(-halfW, -halfH)
    val tr = rotateLocal(halfW, -halfH)
    val br = rotateLocal(halfW, halfH)
    val bl = rotateLocal(-halfW, halfH)
    val rotKnob = rotateLocal(0f, -(halfH + 26f).coerceAtMost(ch * 0.46f))
    val topMid = rotateLocal(0f, -halfH)

    val latestClip by rememberUpdatedState(clip)
    val latestLocalMs by rememberUpdatedState(localMs)
    val latestCx by rememberUpdatedState(cx)
    val latestCy by rememberUpdatedState(cy)
    val latestRotKnob by rememberUpdatedState(rotKnob)
    val latestSnapEnabled by rememberUpdatedState(snapEnabled)
    val latestOnChange by rememberUpdatedState(onTransformChange)
    var handleDragging by remember { mutableStateOf(false) }
    val showLiveOverlay = handleDragging || externalGesturing

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val guideColor = Color(0xFF00E5FF).copy(alpha = 0.72f)
            if (snapEnabled && abs(t.translationX) < 0.002f && showLiveOverlay) {
                drawLine(
                    color = guideColor,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 1.6f
                )
            }
            if (snapEnabled && abs(t.translationY) < 0.002f && showLiveOverlay) {
                drawLine(
                    color = guideColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.6f
                )
            }

            val boxPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(boxPath, color = Color.Black.copy(alpha = 0.4f), style = Stroke(width = 4.5f))
            drawPath(boxPath, color = Color.White.copy(alpha = 0.92f), style = Stroke(width = 2.2f))

            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = topMid,
                end = rotKnob,
                strokeWidth = 2.2f
            )
        }

        val corners = listOf(tl, tr, br, bl)
        corners.forEachIndexed { idx, cornerPos ->
            val latestCorner by rememberUpdatedState(cornerPos)
            var startDist by remember(idx) { mutableFloatStateOf(1f) }
            var startScale by remember(idx) { mutableFloatStateOf(1f) }
            var dragPos by remember(idx) { mutableStateOf(cornerPos) }

            Box(
                modifier = Modifier
                    .offset { IntOffset((cornerPos.x - 20.dp.toPx()).roundToInt(), (cornerPos.y - 20.dp.toPx()).roundToInt()) }
                    .size(40.dp)
                    .pointerInput(clip.id, idx) {
                        detectDragGestures(
                            onDragStart = {
                                handleDragging = true
                                onDragStateChanged(true)
                                val startCorner = latestCorner
                                dragPos = startCorner
                                startDist = hypot(startCorner.x - latestCx, startCorner.y - latestCy).coerceAtLeast(24f)
                                startScale = latestClip.evaluateTransformAt(latestLocalMs).scale
                            },
                            onDragCancel = {
                                handleDragging = false
                                onDragStateChanged(false)
                            },
                            onDragEnd = {
                                handleDragging = false
                                onDragStateChanged(false)
                                latestOnChange(true) { it }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragPos = Offset(dragPos.x + dragAmount.x, dragPos.y + dragAmount.y)
                                val currentDist = hypot(dragPos.x - latestCx, dragPos.y - latestCy).coerceAtLeast(16f)
                                val ratio = currentDist / startDist
                                val nextScale = (startScale * ratio).coerceIn(0.20f, 3f)
                                latestOnChange(false) {
                                    it.copy(transform = it.evaluateTransformAt(latestLocalMs).copy(scale = nextScale))
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.5.dp, accentColor, CircleShape)
                )
            }
        }

        var rotDragPos by remember { mutableStateOf(rotKnob) }
        Box(
            modifier = Modifier
                .offset { IntOffset((rotKnob.x - 20.dp.toPx()).roundToInt(), (rotKnob.y - 20.dp.toPx()).roundToInt()) }
                .size(40.dp)
                .pointerInput(clip.id) {
                    detectDragGestures(
                        onDragStart = {
                            handleDragging = true
                            onDragStateChanged(true)
                            rotDragPos = latestRotKnob
                        },
                        onDragCancel = {
                            handleDragging = false
                            onDragStateChanged(false)
                        },
                        onDragEnd = {
                            handleDragging = false
                            onDragStateChanged(false)
                            latestOnChange(true) { it }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            rotDragPos = Offset(rotDragPos.x + dragAmount.x, rotDragPos.y + dragAmount.y)
                            val rawDeg = Math.toDegrees(
                                atan2((rotDragPos.y - latestCy).toDouble(), (rotDragPos.x - latestCx).toDouble())
                            ).toFloat() + 90f
                            val normalized = ((rawDeg + 180f) % 360f + 360f) % 360f - 180f
                            val snapped = if (latestSnapEnabled) {
                                when {
                                    abs(normalized) < 2.5f -> 0f
                                    abs(normalized - 90f) < 2.5f -> 90f
                                    abs(normalized + 90f) < 2.5f -> -90f
                                    else -> normalized
                                }
                            } else {
                                normalized
                            }
                            latestOnChange(false) {
                                it.copy(transform = it.evaluateTransformAt(latestLocalMs).copy(rotationDegrees = snapped))
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(2.dp, Color.White, CircleShape)
            )
        }

        if (showLiveOverlay) {
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = "${(t.scale * 100).roundToInt()}%  •  ${t.rotationDegrees.roundToInt()}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun TransportStrip(
    playheadMsProvider: () -> Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    selectedClip: Clip?,
    rippleEnabled: Boolean,
    snapEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onStepFrame: (Int) -> Unit,
    onToggleKeyframe: () -> Unit,
    onToggleRipple: () -> Unit,
    onToggleSnap: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()

    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.88f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "playScale"
    )
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 14.dp else 24.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "playCorner"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        TimecodeLabel(
            playheadMsProvider = playheadMsProvider,
            totalDurationMs = totalDurationMs,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { onStepFrame(-1) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(19.dp))
            }

            Surface(
                shape = RoundedCornerShape(playCorner),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .clip(RoundedCornerShape(playCorner))
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null
                    ) {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTogglePlay()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (scaleIn(CalyMotion.spatialSpring(prefs.motionPreference)) + fadeIn()) togetherWith
                                (scaleOut() + fadeOut())
                        },
                        label = "playIconAnim"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            IconButton(onClick = { onStepFrame(1) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(19.dp))
            }
        }

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedClip != null) {
                KeyframeQuickPillSlot(
                    selectedClip = selectedClip,
                    playheadMsProvider = playheadMsProvider,
                    onClick = onToggleKeyframe
                )
            }
            MorphingTogglePill(
                checked = rippleEnabled,
                icon = Icons.Rounded.Link,
                label = null,
                onCheckedChange = { onToggleRipple() }
            )
            MorphingTogglePill(
                checked = snapEnabled,
                icon = Icons.Rounded.GridOn,
                label = null,
                onCheckedChange = { onToggleSnap() }
            )
        }
    }
}

@Composable
private fun TimecodeLabel(
    playheadMsProvider: () -> Long,
    totalDurationMs: Long,
    modifier: Modifier = Modifier
) {
    val formattedTotal = remember(totalDurationMs) { formatTimecodeShort(totalDurationMs) }
    Text(
        text = "${formatTimecodeShort(playheadMsProvider())} / $formattedTotal",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

@Composable
private fun KeyframeQuickPillSlot(
    selectedClip: Clip,
    playheadMsProvider: () -> Long,
    onClick: () -> Unit
) {
    val hasAtPlayhead by remember(selectedClip) {
        derivedStateOf {
            val localMs = (playheadMsProvider() - selectedClip.startPositionMs)
                .coerceIn(0L, selectedClip.timelineDurationMs)
            selectedClip.hasKeyframeAt(localMs)
        }
    }
    KeyframeQuickPill(
        active = hasAtPlayhead,
        clipHasKeyframes = selectedClip.hasAnyKeyframes,
        onClick = onClick
    )
}

@Composable
private fun KeyframeQuickPill(
    active: Boolean,
    clipHasKeyframes: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "kfPillScale"
    )
    val corner by animateDpAsState(
        targetValue = if (active) 11.dp else 18.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "kfPillCorner"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            active -> Color(0xFF00E5FF)
            clipHasKeyframes -> Color(0xFF00E5FF).copy(alpha = 0.16f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "kfPillBg"
    )
    val diamondColor by animateColorAsState(
        targetValue = when {
            active -> Color.Black
            clipHasKeyframes -> Color(0xFF00E5FF)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "kfDiamondColor"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bgColor,
        border = if (clipHasKeyframes && !active) {
            BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.45f))
        } else null,
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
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
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.44f
                val diamond = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r, cy)
                    close()
                }
                if (active) {
                    drawPath(diamond, color = diamondColor)
                } else {
                    drawPath(diamond, color = diamondColor, style = Stroke(width = 2.dp.toPx()))
                    val plusR = r * 0.34f
                    drawLine(
                        color = diamondColor,
                        start = Offset(cx - plusR, cy),
                        end = Offset(cx + plusR, cy),
                        strokeWidth = 1.6.dp.toPx()
                    )
                    drawLine(
                        color = diamondColor,
                        start = Offset(cx, cy - plusR),
                        end = Offset(cx, cy + plusR),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveToolbarItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "tbScale"
    )
    val corner by animateDpAsState(
        targetValue = if (active || emphasized) 16.dp else 22.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "tbCorner"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            active -> MaterialTheme.colorScheme.primary
            emphasized -> MaterialTheme.colorScheme.primaryContainer
            destructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            else -> Color.Transparent
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "tbBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            active -> MaterialTheme.colorScheme.onPrimary
            emphasized -> MaterialTheme.colorScheme.onPrimaryContainer
            destructive -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "tbFg"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bgColor,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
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
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun buildPreviewColorMatrix(
    exposure: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float
): ColorMatrix {
    val result = ColorMatrix()

    if (saturation != 0f) {
        val satMatrix = ColorMatrix().apply {
            setSaturation((1f + saturation).coerceIn(0f, 2f))
        }
        result.postConcat(satMatrix)
    }

    val expScale = 2f.pow(exposure * 1.4f)
    val cScale = 1f + contrast * 0.85f
    val totalScale = expScale * cScale
    val translate = (0.5f * (1f - cScale)) * 255f
    val tempShift = temperature * 30f

    val toneMatrix = ColorMatrix(
        floatArrayOf(
            totalScale, 0f, 0f, 0f, translate + tempShift,
            0f, totalScale, 0f, 0f, translate,
            0f, 0f, totalScale, 0f, translate - tempShift,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result.postConcat(toneMatrix)
    return result
}

private fun findActiveBaseVideoClip(project: CalyProject, playheadMs: Long, isPlaying: Boolean): Clip? {
    val videoTracks = project.tracks.filter {
        it.type == TrackType.VIDEO && it.isVisible
    }
    for (track in videoTracks) {
        val strict = track.clips.firstOrNull { playheadMs >= it.startPositionMs && playheadMs < it.endPositionMs }
        if (strict != null) return strict
        if (!isPlaying) {
            val edge = track.clips.firstOrNull { playheadMs == it.endPositionMs }
            if (edge != null) return edge
        }
    }
    return null
}

private fun findActiveOverlayClip(project: CalyProject, playheadMs: Long, isPlaying: Boolean): Clip? {
    val overlayTracks = project.tracks.filter {
        it.type == TrackType.OVERLAY && it.isVisible
    }
    for (track in overlayTracks) {
        val strict = track.clips.firstOrNull { playheadMs >= it.startPositionMs && playheadMs < it.endPositionMs }
        if (strict != null) return strict
        if (!isPlaying) {
            val edge = track.clips.firstOrNull { playheadMs == it.endPositionMs }
            if (edge != null) return edge
        }
    }
    return null
}

private fun findActiveAudioClip(project: CalyProject, playheadMs: Long, isPlaying: Boolean): Clip? {
    val audioTracks = project.tracks.filter { it.type == TrackType.AUDIO && !it.isMuted }
    for (track in audioTracks) {
        val strict = track.clips.firstOrNull { playheadMs >= it.startPositionMs && playheadMs < it.endPositionMs }
        if (strict != null) return strict
        if (!isPlaying) {
            val edge = track.clips.firstOrNull { playheadMs == it.endPositionMs }
            if (edge != null) return edge
        }
    }
    return null
}

private fun isEnhancedVoiceActive(clip: Clip?): Boolean {
    if (clip == null) return false
    val cfg = clip.audioConfig
    if (!cfg.voiceEnhanceEnabled || cfg.voiceEnhanceBypassCompare) return false
    val path = cfg.enhancedAudioPath ?: return false
    return java.io.File(path).let { it.exists() && it.length() > 44L }
}

private fun findActiveTextClips(project: CalyProject, playheadMs: Long, isPlaying: Boolean): List<Clip> {
    val textTracks = project.tracks.filter { it.type == TrackType.TEXT && it.isVisible }
    if (textTracks.isEmpty()) return emptyList()
    val active = mutableListOf<Clip>()
    for (track in textTracks) {
        for (clip in track.clips) {
            if (clip.kind != MediaKind.TEXT || clip.textConfig == null) continue
            val inRange = if (isPlaying) {
                playheadMs >= clip.startPositionMs && playheadMs < clip.endPositionMs
            } else {
                playheadMs in clip.startPositionMs..clip.endPositionMs
            }
            if (inRange) active += clip
        }
    }
    return active
}
