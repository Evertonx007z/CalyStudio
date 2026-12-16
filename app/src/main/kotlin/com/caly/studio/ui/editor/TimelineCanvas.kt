package com.caly.studio.ui.editor

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.caly.studio.AudioMorphEffectEvent
import com.caly.studio.DeleteEffectEvent
import com.caly.studio.R
import com.caly.studio.SmoothScrollRequest
import com.caly.studio.SplitEffectEvent
import com.caly.studio.core.model.MotionPreference
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import java.util.Locale
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt

private class ClipDragController {
    var activeClipId by mutableStateOf<String?>(null)
    var originStartMs: Long = 0L
    var originScrollPx: Int = 0
    var originTrackIndex: Int = 0
    var targetTrackId: String = ""
    var fingerAccumX: Float = 0f
    var fingerAccumY: Float = 0f
    var fingerViewportX: Float = 0f
    var autoScrollEdge by mutableIntStateOf(0)
    var hoveredAudioTrackId by mutableStateOf<String?>(null)
}

@Composable
fun MultiTrackTimeline(
    project: CalyProject,
    playheadMsProvider: () -> Long,
    externalSeekNonce: Long,
    isPlaying: Boolean,
    selectedClipId: String?,
    snapGuideMs: Long?,
    smoothScrollRequest: SmoothScrollRequest?,
    onClearSmoothScroll: () -> Unit,
    onClearSnapGuide: () -> Unit,
    splitEffect: SplitEffectEvent?,
    onSplitEffectFinished: () -> Unit,
    deleteEffect: DeleteEffectEvent?,
    onDeleteEffectFinished: () -> Unit,
    audioMorphEffect: AudioMorphEffectEvent?,
    onAudioMorphFinished: () -> Unit,
    onRequestConvertVideoToAudio: (clipId: String, targetAudioTrackId: String, desiredStartMs: Long) -> Unit,
    pixelsPerSecond: Float,
    thumbnailStrips: Map<String, List<Bitmap>>,
    waveforms: Map<String, FloatArray>,
    onScrubPlayhead: (Long) -> Unit,
    onScrubActiveChange: (Boolean) -> Unit,
    onSelectClip: (String?) -> Unit,
    onMoveClip: (clipId: String, targetTrackId: String, newStartMs: Long, commit: Boolean) -> Unit,
    onTrimStart: (deltaMs: Long, commit: Boolean) -> Unit,
    onTrimEnd: (deltaMs: Long, commit: Boolean) -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onToggleTrackVisibility: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    val density = LocalDensity.current
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val dragController = remember { ClipDragController() }

    val trackHeight by animateDpAsState(
        targetValue = prefs.timelineTrackHeightDp.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "timelineTrackH"
    )
    val trackHeightPx = with(density) { trackHeight.toPx() }
    val trackSpacingPx = with(density) { 8.dp.toPx() }
    val edgeZonePx = with(density) { 74.dp.toPx() }
    val rulerHeightDp = 26.dp
    val headerWidthDp = 50.dp

    val dragExtraMs = if (dragController.activeClipId != null) 6_000L else 0L
    val deleteEndMs = deleteEffect?.let { it.startPositionMs + it.durationMs } ?: 0L
    val baseDurationMs = if (project.clipCount == 0) {
        4_000L
    } else {
        project.totalDurationMs.coerceAtLeast(1_000L)
    }
    val totalDurationMs = maxOf(baseDurationMs + dragExtraMs, deleteEndMs)
    val timelineContentWidthPx = (totalDurationMs / 1000f) * pixelsPerSecond
    val timelineContentWidthDp = with(density) { timelineContentWidthPx.toDp() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestPps by rememberUpdatedState(pixelsPerSecond)
    val latestPlayheadProvider by rememberUpdatedState(playheadMsProvider)
    val latestTotalDurationMs by rememberUpdatedState(totalDurationMs)
    val latestOnScrub by rememberUpdatedState(onScrubPlayhead)
    val latestOnScrubActiveChange by rememberUpdatedState(onScrubActiveChange)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnMoveClip by rememberUpdatedState(onMoveClip)
    val latestTracks by rememberUpdatedState(project.tracks)
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var viewportWindowLeft by remember { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableFloatStateOf(1f) }
    var timelineBoxHeightPx by remember { mutableFloatStateOf(600f) }
    var openTrackMenuId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hScroll) {
        var wasUserScrolling = false
        snapshotFlow { Triple(hScroll.value, hScroll.isScrollInProgress, hScroll.maxValue) }
            .distinctUntilChanged()
            .collect { (scrollPx, scrolling, maxScrollPx) ->
                if (isProgrammaticScroll || dragController.activeClipId != null) {
                    if (wasUserScrolling) {
                        wasUserScrolling = false
                        latestOnScrubActiveChange(false)
                    }
                    return@collect
                }
                if (scrolling) {
                    if (!wasUserScrolling) {
                        wasUserScrolling = true
                        latestOnScrubActiveChange(true)
                    }
                    val ms = scrollPxToTimelineMs(scrollPx, maxScrollPx, latestPps, latestTotalDurationMs)
                    if (ms != latestPlayheadProvider() || latestPlaying) {
                        latestOnScrub(ms)
                    }
                } else if (wasUserScrolling) {
                    wasUserScrolling = false
                    val ms = scrollPxToTimelineMs(scrollPx, maxScrollPx, latestPps, latestTotalDurationMs)
                    if (ms != latestPlayheadProvider()) {
                        latestOnScrub(ms)
                    }
                    latestOnScrubActiveChange(false)
                }
            }
    }

    LaunchedEffect(smoothScrollRequest?.id) {
        val req = smoothScrollRequest ?: return@LaunchedEffect
        isProgrammaticScroll = true
        try {
            withFrameNanos {}
            withFrameNanos {}
            val rawTargetPx = ((req.targetMs / 1000f) * latestPps).roundToInt().coerceAtLeast(0)
            val maxScroll = hScroll.maxValue.coerceAtLeast(0)
            val targetPx = if (maxScroll > 0) rawTargetPx.coerceIn(0, maxScroll) else rawTargetPx
            hScroll.animateScrollTo(
                value = targetPx,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            latestOnScrub(req.targetMs)
        } finally {
            isProgrammaticScroll = false
            onClearSmoothScroll()
        }
    }

    LaunchedEffect(isPlaying, dragController.activeClipId, smoothScrollRequest?.id) {
        if (!isPlaying || dragController.activeClipId != null || smoothScrollRequest != null) return@LaunchedEffect
        snapshotFlow { latestPlayheadProvider() }
            .distinctUntilChanged()
            .collect { posMs ->
                if (hScroll.isScrollInProgress) return@collect
                val maxScroll = hScroll.maxValue.coerceAtLeast(0)
                val targetPx = ((posMs / 1000f) * latestPps).roundToInt().coerceIn(0, maxScroll)
                if (abs(hScroll.value - targetPx) >= 1) {
                    isProgrammaticScroll = true
                    try {
                        hScroll.scrollTo(targetPx)
                    } finally {
                        isProgrammaticScroll = false
                    }
                }
            }
    }

    LaunchedEffect(externalSeekNonce, pixelsPerSecond, project.totalDurationMs) {
        if (dragController.activeClipId != null || smoothScrollRequest != null) return@LaunchedEffect
        if (hScroll.isScrollInProgress) return@LaunchedEffect
        var maxScroll = hScroll.maxValue.coerceAtLeast(0)
        val rawTargetPx = ((latestPlayheadProvider() / 1000f) * pixelsPerSecond).roundToInt().coerceAtLeast(0)
        if (rawTargetPx > maxScroll) {
            withFrameNanos {}
            maxScroll = hScroll.maxValue.coerceAtLeast(0)
        }
        val targetPx = rawTargetPx.coerceIn(0, maxScroll)
        if (abs(hScroll.value - targetPx) >= 1) {
            isProgrammaticScroll = true
            try {
                hScroll.scrollTo(targetPx)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(dragController.activeClipId) {
        val clipId = dragController.activeClipId
        if (clipId == null) {
            dragController.autoScrollEdge = 0
            return@LaunchedEffect
        }
        var lastNs = System.nanoTime()
        var fractionalScroll = 0f
        try {
            while (isActive && dragController.activeClipId == clipId) {
                withFrameNanos { frameNs ->
                    val dtSec = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNs = frameNs
                    val fx = dragController.fingerViewportX
                    val vw = viewportWidthPx.coerceAtLeast(1f)
                    val velocityPxPerSec = when {
                        fx < edgeZonePx -> {
                            val intensity = ((edgeZonePx - fx) / edgeZonePx).coerceIn(0f, 1f)
                            dragController.autoScrollEdge = -1
                            -(200f + 860f * intensity * intensity)
                        }
                        fx > vw - edgeZonePx -> {
                            val intensity = ((fx - (vw - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                            dragController.autoScrollEdge = 1
                            +(200f + 860f * intensity * intensity)
                        }
                        else -> {
                            dragController.autoScrollEdge = 0
                            0f
                        }
                    }

                    if (velocityPxPerSec != 0f) {
                        fractionalScroll += velocityPxPerSec * dtSec
                        val stepPx = fractionalScroll.toInt()
                        if (stepPx != 0) {
                            fractionalScroll -= stepPx
                            val nextScroll = (hScroll.value + stepPx).coerceIn(0, hScroll.maxValue)
                            if (nextScroll != hScroll.value) {
                                isProgrammaticScroll = true
                                hScroll.dispatchRawDelta((nextScroll - hScroll.value).toFloat())
                                isProgrammaticScroll = false

                                val totalShiftPx = dragController.fingerAccumX + (hScroll.value - dragController.originScrollPx)
                                val desiredStartMs = (dragController.originStartMs + (totalShiftPx / latestPps * 1000f).toLong())
                                    .coerceAtLeast(0L)
                                latestOnMoveClip(clipId, dragController.targetTrackId, desiredStartMs, false)
                            }
                        }
                    } else {
                        fractionalScroll = 0f
                    }
                }
            }
        } finally {
            dragController.autoScrollEdge = 0
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .onSizeChanged { timelineBoxHeightPx = it.height.toFloat().coerceAtLeast(1f) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zooming = false
                        var prevSpan = 0f
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2 && dragController.activeClipId == null) {
                                val p0 = pressed[0].position
                                val p1 = pressed[1].position
                                val span = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()).toFloat()
                                if (!zooming) {
                                    if (prevSpan > 0f && abs(span - prevSpan) > viewConfiguration.touchSlop * 0.5f) {
                                        zooming = true
                                    } else if (prevSpan == 0f) {
                                        prevSpan = span
                                    }
                                }
                                if (zooming && prevSpan > 1f && span > 1f) {
                                    val factor = (span / prevSpan).coerceIn(0.85f, 1.18f)
                                    if (abs(factor - 1f) > 0.004f) {
                                        latestOnZoomChange(latestPps * factor)
                                    }
                                    prevSpan = span
                                    pressed.forEach { it.consume() }
                                }
                            } else {
                                zooming = false
                                prevSpan = 0f
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            if (!prefs.leftHandedMode) {
                ExpressiveTrackRail(
                    tracks = project.tracks,
                    rulerHeightDp = rulerHeightDp,
                    trackHeight = trackHeight,
                    railWidthDp = headerWidthDp,
                    vScroll = vScroll,
                    openTrackMenuId = openTrackMenuId,
                    onToggleTrackMenu = { id ->
                        openTrackMenuId = if (openTrackMenuId == id) null else id
                    }
                )
            }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { coords ->
                    viewportWindowLeft = coords.positionInWindow().x
                    viewportWidthPx = coords.size.width.toFloat()
                }
        ) {
            val halfViewportDp = maxWidth / 2f
            val halfViewportPx = with(density) { halfViewportDp.toPx() }
            val trimHandleW = 16.dp
            val trimHandleWPx = with(density) { trimHandleW.toPx() }
            val edgeSpacerDp = (halfViewportDp - trimHandleW).coerceAtLeast(0.dp)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll, enabled = dragController.activeClipId == null)
            ) {
                Row(modifier = Modifier.fillMaxHeight()) {
                    Spacer(modifier = Modifier.width(edgeSpacerDp))

                    Box(modifier = Modifier.width(timelineContentWidthDp + trimHandleW * 2).fillMaxHeight()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Spacer(modifier = Modifier.fillMaxWidth().height(rulerHeightDp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(vScroll)
                                    .padding(vertical = 8.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures { onSelectClip(null) }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = trimHandleW),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    project.tracks.forEach { track ->
                                        val isAudioDropHover = dragController.hoveredAudioTrackId == track.id
                                        val trackBg by animateColorAsState(
                                            targetValue = when {
                                                isAudioDropHover -> Color(track.accentColorArgb).copy(alpha = 0.24f)
                                                track.isLocked -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.32f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.48f)
                                            },
                                            animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                                            label = "trackDropBg"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(trackHeight)
                                                .background(
                                                    color = trackBg,
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .then(
                                                    if (isAudioDropHover) {
                                                        Modifier.border(
                                                            2.dp,
                                                            Color(track.accentColorArgb),
                                                            RoundedCornerShape(16.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        )
                                    }
                                }

                                val positionedClips = remember(project.tracks) {
                                    buildList {
                                        project.tracks.forEachIndexed { idx, track ->
                                            track.clips.forEach { clip ->
                                                add(Triple(clip, track, idx))
                                            }
                                        }
                                    }
                                }

                                positionedClips.forEach { (clip, track, trackIndex) ->
                                    androidx.compose.runtime.key(clip.id) {
                                        val isSelected = clip.id == selectedClipId
                                        TimelineClipBlock(
                                            clip = clip,
                                            track = track,
                                            trackIndex = trackIndex,
                                            trackHeight = trackHeight,
                                            allTracks = latestTracks,
                                            trackStridePx = trackHeightPx + trackSpacingPx,
                                            pixelsPerSecond = pixelsPerSecond,
                                            playheadMsProvider = playheadMsProvider,
                                            isSelected = isSelected,
                                            thumbnails = thumbnailStrips[clip.id].orEmpty(),
                                            waveform = waveforms[clip.id],
                                            dragController = dragController,
                                            viewportWindowLeft = viewportWindowLeft,
                                            viewportWidthPx = viewportWidthPx,
                                            halfViewportPx = halfViewportPx,
                                            currentScrollPxProvider = { hScroll.value },
                                            onSelect = { onSelectClip(clip.id) },
                                            onMove = { targetTrackId, newStartMs, commit ->
                                                onMoveClip(clip.id, targetTrackId, newStartMs, commit)
                                                if (commit) {
                                                    val landedMs = ((hScroll.value / latestPps) * 1000f).toLong().coerceAtLeast(0L)
                                                    latestOnScrub(landedMs)
                                                }
                                            },
                                            onRequestConvertToAudio = { targetAudioId, desiredStartMs ->
                                                onClearSnapGuide()
                                                onRequestConvertVideoToAudio(clip.id, targetAudioId, desiredStartMs)
                                            },
                                            onDragEndedWithoutMove = onClearSnapGuide,
                                            onTrimStart = onTrimStart,
                                            onTrimEnd = onTrimEnd
                                        )
                                    }
                                }
                            }
                        }

                        if (snapGuideMs != null && dragController.activeClipId != null) {
                            val snapX = trimHandleWPx + (snapGuideMs / 1000f) * pixelsPerSecond
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val dashLen = 6.dp.toPx()
                                val gapLen = 4.dp.toPx()
                                var y = 0f
                                while (y < size.height) {
                                    drawLine(
                                        color = Color(0xFF00E5FF),
                                        start = Offset(snapX, y),
                                        end = Offset(snapX, (y + dashLen).coerceAtMost(size.height)),
                                        strokeWidth = 2.4f,
                                        cap = StrokeCap.Round
                                    )
                                    y += dashLen + gapLen
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(edgeSpacerDp))
                }
            }

            TimelineRuler(
                totalDurationMs = totalDurationMs,
                pixelsPerSecond = pixelsPerSecond,
                rulerHeightDp = rulerHeightDp,
                halfViewportPx = halfViewportPx,
                scrollPxProvider = { hScroll.value },
                outlineColor = outlineColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
            )

            val showLeftEdge = dragController.activeClipId != null && dragController.autoScrollEdge == -1
            val showRightEdge = dragController.activeClipId != null && dragController.autoScrollEdge == 1

            EdgeAutoScrollIndicator(
                visible = showLeftEdge,
                isLeft = true,
                accentColor = primaryColor,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            EdgeAutoScrollIndicator(
                visible = showRightEdge,
                isLeft = false,
                accentColor = primaryColor,
                modifier = Modifier.align(Alignment.CenterEnd)
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = halfViewportPx
                drawLine(
                    color = primaryColor.copy(alpha = 0.25f),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, size.height),
                    strokeWidth = 9f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = primaryColor,
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, size.height),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = primaryColor,
                    radius = 7.5f,
                    center = Offset(centerX, 11f)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3f,
                    center = Offset(centerX, 11f)
                )
            }

            if (splitEffect != null) {
                val rulerHeightPx = with(density) { rulerHeightDp.toPx() }
                val topPadPx = with(density) { 8.dp.toPx() }
                val trackTopY = rulerHeightPx + topPadPx + (splitEffect.trackIndex * (trackHeightPx + trackSpacingPx)) - vScroll.value
                SplitScissorOverlay(
                    event = splitEffect,
                    centerX = halfViewportPx,
                    trackTopY = trackTopY,
                    trackHeightPx = trackHeightPx,
                    accentColor = primaryColor,
                    sparkColor = tertiaryColor,
                    onFinished = onSplitEffectFinished
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = dragController.hoveredAudioTrackId != null,
                enter = scaleIn(
                    initialScale = 0.84f,
                    animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
                ) + fadeIn(),
                exit = scaleOut(targetScale = 0.88f) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = Color(0xFFFF6D00),
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.editor_drop_to_audio_hint),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (audioMorphEffect != null) {
                val rulerHeightPx = with(density) { rulerHeightDp.toPx() }
                val topPadPx = with(density) { 8.dp.toPx() }
                val trackTopY = rulerHeightPx + topPadPx + (audioMorphEffect.trackIndex * (trackHeightPx + trackSpacingPx)) - vScroll.value
                val clipLeftInViewport = halfViewportPx + ((audioMorphEffect.startPositionMs / 1000f) * pixelsPerSecond) - hScroll.value
                val clipWidthPx = ((audioMorphEffect.durationMs / 1000f) * pixelsPerSecond).coerceAtLeast(with(density) { 42.dp.toPx() })
                AudioMorphOverlay(
                    event = audioMorphEffect,
                    clipLeftX = clipLeftInViewport,
                    clipWidthPx = clipWidthPx,
                    trackTopY = trackTopY,
                    trackHeightPx = trackHeightPx,
                    onFinished = onAudioMorphFinished
                )
            }

            if (deleteEffect != null) {
                val rulerHeightPx = with(density) { rulerHeightDp.toPx() }
                val topPadPx = with(density) { 8.dp.toPx() }
                val trackTopY = rulerHeightPx + topPadPx + (deleteEffect.trackIndex * (trackHeightPx + trackSpacingPx)) - vScroll.value
                val clipLeftInViewport = halfViewportPx + ((deleteEffect.startPositionMs / 1000f) * pixelsPerSecond) - hScroll.value
                val clipWidthPx = ((deleteEffect.durationMs / 1000f) * pixelsPerSecond).coerceAtLeast(with(density) { 42.dp.toPx() })
                DeleteDissolveOverlay(
                    event = deleteEffect,
                    clipLeftX = clipLeftInViewport,
                    clipWidthPx = clipWidthPx,
                    trackTopY = trackTopY,
                    trackHeightPx = trackHeightPx,
                    errorColor = MaterialTheme.colorScheme.error,
                    onFinished = onDeleteEffectFinished
                )
            }
        }

            if (prefs.leftHandedMode) {
                ExpressiveTrackRail(
                    tracks = project.tracks,
                    rulerHeightDp = rulerHeightDp,
                    trackHeight = trackHeight,
                    railWidthDp = headerWidthDp,
                    vScroll = vScroll,
                    openTrackMenuId = openTrackMenuId,
                    onToggleTrackMenu = { id ->
                        openTrackMenuId = if (openTrackMenuId == id) null else id
                    }
                )
            }
        }

        val activeMenuTrackIdx = remember(project.tracks, openTrackMenuId) {
            if (openTrackMenuId == null) -1 else project.tracks.indexOfFirst { it.id == openTrackMenuId }
        }
        val activeMenuTrack = project.tracks.getOrNull(activeMenuTrackIdx)

        if (activeMenuTrack != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(40f)
                    .pointerInput(activeMenuTrack.id) {
                        detectTapGestures { openTrackMenuId = null }
                    }
            )
        }

        val menuStartPadPx = with(density) { (headerWidthDp + 8.dp).toPx() }
        val rulerTopPx = with(density) { (rulerHeightDp + 8.dp).toPx() }
        val estimatedCardH = with(density) {
            if (activeMenuTrack?.type == TrackType.AUDIO) 144.dp.toPx() else 188.dp.toPx()
        }
        val rawMenuY = if (activeMenuTrackIdx >= 0) {
            rulerTopPx + activeMenuTrackIdx * (trackHeightPx + trackSpacingPx) - vScroll.value
        } else {
            rulerTopPx
        }
        val maxMenuY = (timelineBoxHeightPx - estimatedCardH - with(density) { 8.dp.toPx() })
            .coerceAtLeast(rulerTopPx)
        val clampedMenuY = rawMenuY.coerceIn(rulerTopPx, maxMenuY)
        var lastMenuY by remember { mutableFloatStateOf(rulerTopPx) }
        if (activeMenuTrack != null) {
            lastMenuY = clampedMenuY
        }

        AnimatedVisibility(
            visible = activeMenuTrack != null,
            enter = scaleIn(
                initialScale = 0.86f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    if (prefs.leftHandedMode) 1f else 0f,
                    0.2f
                ),
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)
            ) + fadeIn(tween(140)),
            exit = scaleOut(
                targetScale = 0.88f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    if (prefs.leftHandedMode) 1f else 0f,
                    0.2f
                ),
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference)
            ) + fadeOut(tween(110)),
            modifier = Modifier
                .zIndex(50f)
                .align(if (prefs.leftHandedMode) Alignment.TopEnd else Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = if (prefs.leftHandedMode) -menuStartPadPx.roundToInt() else menuStartPadPx.roundToInt(),
                        y = lastMenuY.roundToInt()
                    )
                }
        ) {
            val menuTrack = activeMenuTrack ?: return@AnimatedVisibility
            val menuAccent = Color(menuTrack.accentColorArgb)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 10.dp,
                shadowElevation = 12.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    menuAccent.copy(alpha = 0.35f)
                ),
                modifier = Modifier.width(204.dp)
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(menuAccent)
                        )
                        Text(
                            text = menuTrack.name,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TrackMenuOptionRow(
                        icon = if (menuTrack.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        label = if (menuTrack.isMuted) "Ativar áudio" else "Mutar trilha",
                        active = menuTrack.isMuted,
                        onClick = {
                            openTrackMenuId = null
                            onToggleTrackMute(menuTrack.id)
                        }
                    )
                    if (menuTrack.type != TrackType.AUDIO) {
                        TrackMenuOptionRow(
                            icon = if (menuTrack.isVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            label = if (menuTrack.isVisible) "Ocultar trilha" else "Mostrar trilha",
                            active = !menuTrack.isVisible,
                            onClick = {
                                openTrackMenuId = null
                                onToggleTrackVisibility(menuTrack.id)
                            }
                        )
                    }
                    TrackMenuOptionRow(
                        icon = if (menuTrack.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        label = if (menuTrack.isLocked) "Destravar trilha" else "Travar trilha",
                        active = menuTrack.isLocked,
                        onClick = {
                            openTrackMenuId = null
                            onToggleTrackLock(menuTrack.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    totalDurationMs: Long,
    pixelsPerSecond: Float,
    rulerHeightDp: Dp,
    halfViewportPx: Float,
    scrollPxProvider: () -> Int,
    outlineColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val rulerBg = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
    val labelColorArgb = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f).toArgb()
    val textSizePx = with(density) { 11.dp.toPx() }
    val textPaint = remember(labelColorArgb, textSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = textSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
    val stepSec = when {
        pixelsPerSecond >= 130f -> 1
        pixelsPerSecond >= 60f -> 2
        else -> 5
    }
    val totalSec = (totalDurationMs / 1000L).toInt()
    val totalWidthPx = (totalDurationMs / 1000f) * pixelsPerSecond

    Canvas(
        modifier = modifier.height(rulerHeightDp)
    ) {
        val scrollPx = scrollPxProvider().toFloat()
        val originX = halfViewportPx - scrollPx
        val bgLeft = originX.coerceIn(0f, size.width)
        val bgRight = (originX + totalWidthPx).coerceIn(0f, size.width)
        if (bgRight > bgLeft) {
            drawRect(
                color = rulerBg,
                topLeft = Offset(bgLeft, 0f),
                size = Size(bgRight - bgLeft, size.height)
            )
        }
        val startSec = (((-originX - 48f) / pixelsPerSecond).toInt()).coerceAtLeast(0)
        val endSec = (((size.width - originX + 48f) / pixelsPerSecond).toInt()).coerceAtMost(totalSec)
        val textBaselineY = 3.dp.toPx() - textPaint.ascent()
        val labelOffsetPx = 4f
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            for (sec in startSec..endSec) {
                val x = originX + sec * pixelsPerSecond
                val isMajor = sec % stepSec == 0
                drawLine(
                    color = if (isMajor) outlineColor.copy(alpha = 0.8f) else outlineColor.copy(alpha = 0.25f),
                    start = Offset(x, if (isMajor) size.height * 0.45f else size.height * 0.72f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 1.8f else 1f
                )
                if (isMajor) {
                    val mins = sec / 60
                    val secs = sec % 60
                    val label = if (secs < 10) "$mins:0$secs" else "$mins:$secs"
                    native.drawText(label, x + labelOffsetPx, textBaselineY, textPaint)
                }
            }
        }
    }
}

@Composable
private fun TrackMenuOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val bg = if (active) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f) else Color.Transparent
    val fg = if (active) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable {
                if (prefs.hapticFeedbackEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ExpressiveTrackRail(
    tracks: List<Track>,
    rulerHeightDp: Dp,
    trackHeight: Dp,
    railWidthDp: Dp,
    vScroll: androidx.compose.foundation.ScrollState,
    openTrackMenuId: String?,
    onToggleTrackMenu: (String) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .width(railWidthDp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(rulerHeightDp)
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(vScroll)
                .padding(horizontal = 5.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            var videoIdx = 0
            var overlayIdx = 0
            var textIdx = 0
            var audioIdx = 0
            var fxIdx = 0

            tracks.forEach { track ->
                val shortCode = when (track.type) {
                    TrackType.VIDEO -> "V${++videoIdx}"
                    TrackType.OVERLAY -> "O${++overlayIdx}"
                    TrackType.TEXT -> "T${++textIdx}"
                    TrackType.AUDIO -> "A${++audioIdx}"
                    TrackType.ADJUSTMENT -> "FX${++fxIdx}"
                }
                val accent = Color(track.accentColorArgb)
                val hasStateAlert = track.isMuted || !track.isVisible || track.isLocked
                val menuOpen = openTrackMenuId == track.id

                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.90f else 1f,
                    animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
                    label = "railScale"
                )
                val corner by animateDpAsState(
                    targetValue = if (menuOpen || hasStateAlert) 12.dp else 18.dp,
                    animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
                    label = "railCorner"
                )
                val containerBg by animateColorAsState(
                    targetValue = when {
                        hasStateAlert -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        menuOpen -> accent.copy(alpha = 0.28f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f)
                    },
                    animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                    label = "railBg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (hasStateAlert) MaterialTheme.colorScheme.onErrorContainer else accent,
                    animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                    label = "railTint"
                )

                val trackIcon = when {
                    track.isLocked -> Icons.Rounded.Lock
                    track.isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
                    !track.isVisible -> Icons.Rounded.VisibilityOff
                    track.type == TrackType.VIDEO -> Icons.Rounded.Movie
                    track.type == TrackType.OVERLAY -> Icons.Rounded.Layers
                    track.type == TrackType.TEXT -> Icons.Rounded.Title
                    track.type == TrackType.AUDIO -> Icons.Rounded.GraphicEq
                    else -> Icons.Rounded.AutoAwesome
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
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
                            onToggleTrackMenu(track.id)
                        },
                    shape = RoundedCornerShape(corner),
                    color = containerBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedContent(
                            targetState = trackIcon,
                            transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                            label = "railIcon"
                        ) { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = shortCode,
                                tint = iconTint,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = shortCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasStateAlert) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: Clip,
    track: Track,
    trackIndex: Int,
    trackHeight: Dp,
    allTracks: List<Track>,
    trackStridePx: Float,
    pixelsPerSecond: Float,
    playheadMsProvider: () -> Long,
    isSelected: Boolean,
    thumbnails: List<Bitmap>,
    waveform: FloatArray?,
    dragController: ClipDragController,
    viewportWindowLeft: Float,
    viewportWidthPx: Float,
    halfViewportPx: Float,
    currentScrollPxProvider: () -> Int,
    onSelect: () -> Unit,
    onMove: (targetTrackId: String, newStartMs: Long, commit: Boolean) -> Unit,
    onRequestConvertToAudio: (targetAudioTrackId: String, desiredStartMs: Long) -> Unit,
    onDragEndedWithoutMove: () -> Unit,
    onTrimStart: (deltaMs: Long, commit: Boolean) -> Unit,
    onTrimEnd: (deltaMs: Long, commit: Boolean) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val rawLeftPx = (clip.startPositionMs / 1000f) * pixelsPerSecond
    val isLifted = dragController.activeClipId == clip.id
    val animatedLeftPx by animateFloatAsState(
        targetValue = rawLeftPx,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "clipLeftX"
    )
    val effectiveLeftPx = if (isLifted) rawLeftPx else animatedLeftPx
    val topPx by animateFloatAsState(
        targetValue = trackIndex * trackStridePx,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "clipTrackY"
    )
    val widthPx = ((clip.timelineDurationMs / 1000f) * pixelsPerSecond).coerceAtLeast(with(density) { 42.dp.toPx() })
    val widthDp = with(density) { widthPx.toDp() }
    val handleW = 16.dp
    val handleWPx = with(density) { handleW.toPx() }
    val showHandles = isSelected && !track.isLocked

    var clipWindowLeft by remember(clip.id) { mutableFloatStateOf(0f) }

    val latestTrack by rememberUpdatedState(track)
    val latestTrackIndex by rememberUpdatedState(trackIndex)
    val latestAllTracks by rememberUpdatedState(allTracks)
    val latestPps by rememberUpdatedState(pixelsPerSecond)
    val latestClip by rememberUpdatedState(clip)
    val latestViewportLeft by rememberUpdatedState(viewportWindowLeft)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnConvertToAudio by rememberUpdatedState(onRequestConvertToAudio)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val borderColor by animateColorAsState(
        targetValue = if (isSelected || isLifted) MaterialTheme.colorScheme.primary else Color(track.accentColorArgb).copy(alpha = 0.45f),
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "clipBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected || isLifted) 2.5.dp else 1.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "clipBorderW"
    )
    val bodyCorner by animateDpAsState(
        targetValue = if (showHandles) 0.dp else 14.dp,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "clipBodyCorner"
    )
    val safeBodyCorner = bodyCorner.coerceAtLeast(0.dp)
    val liftScale by animateFloatAsState(
        targetValue = if (isLifted) 1.04f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "clipLift"
    )

    Box(
        modifier = Modifier
            .zIndex(if (isLifted) 20f else if (isSelected) 10f else 1f)
            .offset { IntOffset(effectiveLeftPx.roundToInt(), topPx.roundToInt()) }
            .width(widthDp + handleW * 2)
            .height(trackHeight)
            .graphicsLayer {
                scaleX = liftScale
                scaleY = liftScale
            }
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = handleW)
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    clipWindowLeft = coords.positionInWindow().x
                }
                .clip(RoundedCornerShape(safeBodyCorner))
                .background(Color(track.accentColorArgb).copy(alpha = if (clip.kind == MediaKind.AUDIO) 0.28f else 0.22f))
                .border(borderWidth.coerceAtLeast(0.dp), borderColor, RoundedCornerShape(safeBodyCorner))
                .pointerInput(clip.id) {
                    detectTapGestures {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnSelect()
                    }
                }
                .pointerInput(clip.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            if (latestTrack.isLocked) return@detectDragGesturesAfterLongPress
                            if (prefs.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            latestOnSelect()
                            dragController.originStartMs = latestClip.startPositionMs
                            dragController.originScrollPx = currentScrollPxProvider()
                            dragController.originTrackIndex = latestTrackIndex
                            dragController.targetTrackId = latestTrack.id
                            dragController.fingerAccumX = 0f
                            dragController.fingerAccumY = 0f
                            dragController.fingerViewportX = (clipWindowLeft + startOffset.x) - latestViewportLeft
                            dragController.activeClipId = latestClip.id
                        },
                        onDragCancel = {
                            dragController.activeClipId = null
                            dragController.autoScrollEdge = 0
                            dragController.hoveredAudioTrackId = null
                            onDragEndedWithoutMove()
                        },
                        onDragEnd = {
                            if (dragController.activeClipId != latestClip.id) return@detectDragGesturesAfterLongPress
                            val totalShiftPx = dragController.fingerAccumX + (currentScrollPxProvider() - dragController.originScrollPx)
                            val desiredStartMs = (dragController.originStartMs + (totalShiftPx / latestPps * 1000f).toLong())
                                .coerceAtLeast(0L)
                            val hoveredAudioId = dragController.hoveredAudioTrackId
                            val targetId = dragController.targetTrackId
                            dragController.activeClipId = null
                            dragController.autoScrollEdge = 0
                            dragController.hoveredAudioTrackId = null
                            if (hoveredAudioId != null && latestClip.kind == MediaKind.VIDEO) {
                                latestOnConvertToAudio(hoveredAudioId, desiredStartMs)
                            } else {
                                latestOnMove(targetId, desiredStartMs, true)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (dragController.activeClipId != latestClip.id) return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragController.fingerAccumX += dragAmount.x
                            dragController.fingerAccumY += dragAmount.y
                            dragController.fingerViewportX = (clipWindowLeft + change.position.x) - latestViewportLeft

                            val trackOffset = (dragController.fingerAccumY / trackStridePx).roundToInt()
                            val targetIdx = (dragController.originTrackIndex + trackOffset)
                                .coerceIn(0, latestAllTracks.lastIndex)
                            val hoveredTrack = latestAllTracks[targetIdx]

                            if (latestClip.kind == MediaKind.VIDEO && hoveredTrack.type == TrackType.AUDIO && !hoveredTrack.isLocked) {
                                if (dragController.hoveredAudioTrackId != hoveredTrack.id && prefs.hapticFeedbackEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragController.hoveredAudioTrackId = hoveredTrack.id
                            } else {
                                dragController.hoveredAudioTrackId = null
                                dragController.targetTrackId = hoveredTrack.id
                                val totalShiftPx = dragController.fingerAccumX + (currentScrollPxProvider() - dragController.originScrollPx)
                                val desiredStartMs = (dragController.originStartMs + (totalShiftPx / latestPps * 1000f).toLong())
                                    .coerceAtLeast(0L)
                                latestOnMove(dragController.targetTrackId, desiredStartMs, false)
                            }
                        }
                    )
                }
        ) {
        if (thumbnails.isNotEmpty()) {
            if (clip.kind == MediaKind.IMAGE) {
                val tileImage = remember(thumbnails.first()) { thumbnails.first().asImageBitmap() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val h = size.height.coerceAtLeast(1f)
                    val imgW = tileImage.width.coerceAtLeast(1)
                    val imgH = tileImage.height.coerceAtLeast(1)
                    val imgRatio = imgW.toFloat() / imgH.toFloat()
                    val tileRatio = imgRatio.coerceIn(0.75f, 2.2f)
                    val tileW = (h * tileRatio).coerceAtLeast(1f)
                    val tileWInt = tileW.roundToInt().coerceAtLeast(1)
                    val hInt = h.roundToInt().coerceAtLeast(1)
                    val srcW: Int
                    val srcH: Int
                    val srcX: Int
                    val srcY: Int
                    if (imgRatio > tileRatio) {
                        srcH = imgH
                        srcW = (imgH * tileRatio).roundToInt().coerceIn(1, imgW)
                        srcX = (imgW - srcW) / 2
                        srcY = 0
                    } else {
                        srcW = imgW
                        srcH = (imgW / tileRatio).roundToInt().coerceIn(1, imgH)
                        srcX = 0
                        srcY = (imgH - srcH) / 2
                    }
                    val needsCull = size.width > viewportWidthPx * 1.35f && viewportWidthPx > 1f
                    val visLeft: Float
                    val visRight: Float
                    if (needsCull) {
                        val clipLeftInVp = halfViewportPx + rawLeftPx - currentScrollPxProvider()
                        visLeft = (-clipLeftInVp - tileW).coerceIn(0f, size.width)
                        visRight = (viewportWidthPx - clipLeftInVp + tileW).coerceIn(0f, size.width)
                    } else {
                        visLeft = 0f
                        visRight = size.width
                    }
                    val startIdx = (visLeft / tileW).toInt().coerceAtLeast(0)
                    var x = startIdx * tileW
                    while (x < visRight) {
                        val xi = x.roundToInt()
                        drawImage(
                            image = tileImage,
                            srcOffset = IntOffset(srcX, srcY),
                            srcSize = IntSize(srcW, srcH),
                            dstOffset = IntOffset(xi, 0),
                            dstSize = IntSize(tileWInt, hInt)
                        )
                        if (x > 0f) {
                            drawLine(
                                color = Color.Black.copy(alpha = 0.28f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        x += tileW
                    }
                }
            } else {
                val imageBitmaps = remember(thumbnails) { thumbnails.map { it.asImageBitmap() } }
                Row(modifier = Modifier.fillMaxSize()) {
                    imageBitmaps.forEach { imgBmp ->
                        Image(
                            bitmap = imgBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
            )
        } else if (clip.kind == MediaKind.AUDIO && waveform != null && waveform.isNotEmpty()) {
            val waveColor = Color(track.accentColorArgb)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val count = waveform.size
                val barW = (size.width / count).coerceAtLeast(2f)
                val centerY = size.height / 2f
                val strokeW = (barW * 0.56f).coerceIn(1.8f, 4.5f)
                val barCol = waveColor.copy(alpha = 0.9f)
                val firstIdx: Int
                val lastIdx: Int
                if (size.width > viewportWidthPx * 1.35f && viewportWidthPx > 1f) {
                    val clipLeftInVp = halfViewportPx + rawLeftPx - currentScrollPxProvider()
                    val visLeft = (-clipLeftInVp - barW).coerceIn(0f, size.width)
                    val visRight = (viewportWidthPx - clipLeftInVp + barW).coerceIn(0f, size.width)
                    firstIdx = (visLeft / barW).toInt().coerceIn(0, count - 1)
                    lastIdx = (visRight / barW).toInt().coerceIn(firstIdx, count - 1)
                } else {
                    firstIdx = 0
                    lastIdx = count - 1
                }
                for (i in firstIdx..lastIdx) {
                    val h = (waveform[i] * size.height * 0.85f).coerceAtLeast(4f)
                    val x = i * barW + barW / 2f
                    drawLine(
                        color = barCol,
                        start = Offset(x, centerY - h / 2f),
                        end = Offset(x, centerY + h / 2f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        if (clip.kind == MediaKind.AUDIO) {
            val cfg = clip.audioConfig
            val hasFades = cfg.fadeInMs > 0L || cfg.fadeOutMs > 0L
            val hasBeats = cfg.beatMarkersMs.isNotEmpty()
            if (hasFades || hasBeats) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val durMs = clip.timelineDurationMs.coerceAtLeast(1L)
                    if (cfg.fadeInMs > 0L) {
                        val fadeW = (size.width * (cfg.fadeInMs.toFloat() / durMs)).coerceIn(4f, size.width)
                        val steps = 16
                        val fillPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(fadeW, 0f)
                            for (s in steps downTo 0) {
                                val f = s.toFloat() / steps
                                val gx = fadeW * f
                                val gy = size.height * (1f - cfg.fadeCurve.evaluate(f))
                                lineTo(gx, gy)
                            }
                            close()
                        }
                        drawPath(fillPath, color = Color.Black.copy(alpha = 0.44f))
                        val linePath = Path().apply {
                            for (s in 0..steps) {
                                val f = s.toFloat() / steps
                                val gx = fadeW * f
                                val gy = size.height * (1f - cfg.fadeCurve.evaluate(f))
                                if (s == 0) moveTo(gx, gy) else lineTo(gx, gy)
                            }
                        }
                        drawPath(linePath, color = Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.dp.toPx()))
                    }

                    if (cfg.fadeOutMs > 0L) {
                        val fadeW = (size.width * (cfg.fadeOutMs.toFloat() / durMs)).coerceIn(4f, size.width)
                        val startX = size.width - fadeW
                        val steps = 16
                        val fillPath = Path().apply {
                            moveTo(startX, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            for (s in steps downTo 0) {
                                val f = s.toFloat() / steps
                                val gx = startX + fadeW * f
                                val gy = size.height * (1f - cfg.fadeCurve.evaluate(1f - f))
                                lineTo(gx, gy)
                            }
                            close()
                        }
                        drawPath(fillPath, color = Color.Black.copy(alpha = 0.44f))
                        val linePath = Path().apply {
                            for (s in 0..steps) {
                                val f = s.toFloat() / steps
                                val gx = startX + fadeW * f
                                val gy = size.height * (1f - cfg.fadeCurve.evaluate(1f - f))
                                if (s == 0) moveTo(gx, gy) else lineTo(gx, gy)
                            }
                        }
                        drawPath(linePath, color = Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.dp.toPx()))
                    }

                    if (hasBeats) {
                        val diamondR = 3.5.dp.toPx()
                        val markerY = size.height - 6.dp.toPx()
                        val needsCull = size.width > viewportWidthPx * 1.35f && viewportWidthPx > 1f
                        val visLeft = if (needsCull) {
                            (-(halfViewportPx + rawLeftPx - currentScrollPxProvider()) - 16f).coerceIn(0f, size.width)
                        } else 0f
                        val visRight = if (needsCull) {
                            (viewportWidthPx - (halfViewportPx + rawLeftPx - currentScrollPxProvider()) + 16f).coerceIn(0f, size.width)
                        } else size.width
                        cfg.beatMarkersMs.forEach { beatMs ->
                            if (beatMs in 0L..durMs) {
                                val bx = size.width * (beatMs.toFloat() / durMs)
                                if (bx in visLeft..visRight) {
                                    val diamond = Path().apply {
                                        moveTo(bx, markerY - diamondR)
                                        lineTo(bx + diamondR, markerY)
                                        lineTo(bx, markerY + diamondR)
                                        lineTo(bx - diamondR, markerY)
                                        close()
                                    }
                                    drawPath(diamond, color = Color(0xFFFFD54F))
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (clip.kind == MediaKind.AUDIO) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            } else if (clip.kind == MediaKind.TEXT) {
                Icon(
                    imageVector = Icons.Rounded.Title,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Text(
                    text = if (clip.kind == MediaKind.TEXT) {
                        clip.textConfig?.text?.replace('\n', ' ')?.ifBlank { clip.displayName } ?: clip.displayName
                    } else {
                        clip.displayName.substringBeforeLast('.')
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            if (clip.speed != 1f) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2gx", clip.speed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            val hasAiEnhance = clip.audioConfig.voiceEnhanceEnabled || clip.imageConfig.enhanceEnabled
            if (hasAiEnhance) {
                val aiActive = if (clip.kind == MediaKind.IMAGE) {
                    !clip.imageConfig.bypassCompare
                } else {
                    !clip.audioConfig.voiceEnhanceBypassCompare
                }
                val aiLabel = if (clip.kind == MediaKind.IMAGE && clip.imageConfig.enhanceEnabled) {
                    "${clip.imageConfig.scaleFactor.label} IA"
                } else {
                    "IA"
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (aiActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Black.copy(alpha = 0.62f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (aiActive) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = aiLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (aiActive) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        }

        if (showHandles) {
            var leftTrimDragRemainder by remember(clip.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(handleW + 1.5.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.id, pixelsPerSecond) {
                        detectHorizontalDragGestures(
                            onDragStart = { leftTrimDragRemainder = 0f },
                            onDragCancel = {
                                leftTrimDragRemainder = 0f
                                onTrimStart(0L, true)
                            },
                            onDragEnd = {
                                leftTrimDragRemainder = 0f
                                onTrimStart(0L, true)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                leftTrimDragRemainder += dragAmount
                                val stepMs = ((leftTrimDragRemainder / pixelsPerSecond) * 1000f).toLong()
                                if (stepMs != 0L) {
                                    leftTrimDragRemainder -= (stepMs / 1000f) * pixelsPerSecond
                                    onTrimStart(stepMs, false)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary)
                )
            }

            var rightTrimDragRemainder by remember(clip.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(handleW + 1.5.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.id, pixelsPerSecond) {
                        detectHorizontalDragGestures(
                            onDragStart = { rightTrimDragRemainder = 0f },
                            onDragCancel = {
                                rightTrimDragRemainder = 0f
                                onTrimEnd(0L, true)
                            },
                            onDragEnd = {
                                rightTrimDragRemainder = 0f
                                onTrimEnd(0L, true)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                rightTrimDragRemainder += dragAmount
                                val stepMs = ((rightTrimDragRemainder / pixelsPerSecond) * 1000f).toLong()
                                if (stepMs != 0L) {
                                    rightTrimDragRemainder -= (stepMs / 1000f) * pixelsPerSecond
                                    onTrimEnd(stepMs, false)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary)
                )
            }
        }

        if (clip.hasAnyKeyframes) {
            val kfTimes = remember(clip.keyframes) { clip.allKeyframeTimestampsMs() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val localPlayheadMs = playheadMsProvider() - clip.startPositionMs
                val trackY = size.height - 13.dp.toPx()
                val bodyW = (size.width - handleWPx * 2f).coerceAtLeast(1f)
                fun xForMs(ms: Long): Float =
                    handleWPx + ((ms / 1000f) * pixelsPerSecond).coerceIn(0f, bodyW)

                if (kfTimes.size >= 2) {
                    val startX = xForMs(kfTimes.first())
                    val endX = xForMs(kfTimes.last())
                    drawLine(
                        color = Color(0xFF0A0D12).copy(alpha = 0.65f),
                        start = Offset(startX, trackY),
                        end = Offset(endX, trackY),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.90f),
                        start = Offset(startX, trackY),
                        end = Offset(endX, trackY),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                kfTimes.forEach { kfMs ->
                    val kx = xForMs(kfMs)
                    val isUnderPlayhead = abs(localPlayheadMs - kfMs) <= 55L
                    val r = if (isUnderPlayhead) 6.dp.toPx() else 4.8.dp.toPx()
                    if (isUnderPlayhead) {
                        drawCircle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.34f),
                            radius = 10.5.dp.toPx(),
                            center = Offset(kx, trackY)
                        )
                    }
                    val diamond = Path().apply {
                        moveTo(kx, trackY - r)
                        lineTo(kx + r, trackY)
                        lineTo(kx, trackY + r)
                        lineTo(kx - r, trackY)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        color = Color(0xFF0B0E14),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawPath(
                        path = diamond,
                        color = if (isUnderPlayhead) Color(0xFF00E5FF) else Color(0xFFF5F8FF)
                    )
                    if (isUnderPlayhead) {
                        drawCircle(
                            color = Color.White,
                            radius = 1.8.dp.toPx(),
                            center = Offset(kx, trackY)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EdgeAutoScrollIndicator(
    visible: Boolean,
    isLeft: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val prefs = LocalStudioPreferences.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(CalyMotion.effectsSpring(prefs.motionPreference)) +
            scaleIn(initialScale = 0.65f, animationSpec = CalyMotion.spatialSpring(prefs.motionPreference)),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.7f, animationSpec = tween(120)),
        modifier = modifier.padding(horizontal = 10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(40.dp)
                .border(1.5.dp, accentColor.copy(alpha = 0.45f), CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isLeft) {
                        Icons.Rounded.KeyboardDoubleArrowLeft
                    } else {
                        Icons.Rounded.KeyboardDoubleArrowRight
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitScissorOverlay(
    event: SplitEffectEvent,
    centerX: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    accentColor: Color,
    sparkColor: Color,
    onFinished: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val progress = remember(event.id) { Animatable(0f) }

    LaunchedEffect(event.id) {
        if (prefs.hapticFeedbackEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 560
            MotionPreference.STANDARD -> 420
            MotionPreference.REDUCED -> 180
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = progress.value
    val reduced = prefs.motionPreference == MotionPreference.REDUCED

    Canvas(modifier = Modifier.fillMaxSize()) {
        val topY = trackTopY
        val bottomY = trackTopY + trackHeightPx
        val midY = (topY + bottomY) * 0.5f

        val sliceProgress = ((p - 0.10f) / 0.50f).coerceIn(0f, 1f)
        val seamAlpha = if (p < 0.62f) {
            (p / 0.14f).coerceIn(0f, 1f)
        } else {
            (1f - (p - 0.62f) / 0.38f).coerceIn(0f, 1f)
        }
        val cutEndY = topY + trackHeightPx * sliceProgress

        if (seamAlpha > 0.01f && sliceProgress > 0.01f) {
            drawLine(
                color = Color.Black.copy(alpha = seamAlpha * 0.45f),
                start = Offset(centerX, topY - 2.dp.toPx()),
                end = Offset(centerX, cutEndY + 2.dp.toPx()),
                strokeWidth = 9.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = accentColor.copy(alpha = seamAlpha * 0.65f),
                start = Offset(centerX, topY - 2.dp.toPx()),
                end = Offset(centerX, cutEndY + 2.dp.toPx()),
                strokeWidth = (6.dp.toPx() * seamAlpha) + 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = seamAlpha),
                start = Offset(centerX, topY),
                end = Offset(centerX, cutEndY),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (reduced) return@Canvas

        val scissorAlpha = when {
            p < 0.15f -> p / 0.15f
            p < 0.72f -> 1f
            else -> (1f - (p - 0.72f) / 0.28f).coerceIn(0f, 1f)
        }
        val popScale = when {
            p < 0.16f -> 0.55f + 0.55f * (p / 0.16f)
            p < 0.26f -> 1.10f - 0.10f * ((p - 0.16f) / 0.10f)
            else -> 1f
        }
        val travel = ((p - 0.10f) / 0.56f).coerceIn(0f, 1f)
        val pivotY = (topY - 14.dp.toPx()) + (trackHeightPx + 14.dp.toPx()) * travel

        val snipPhase = ((p - 0.14f) / 0.42f).coerceIn(0f, 1f)
        val openAngleDeg = if (p < 0.58f) {
            40f * (1f - snipPhase * snipPhase)
        } else {
            val rebound = ((p - 0.58f) / 0.42f).coerceIn(0f, 1f)
            14f * rebound
        }

        if (scissorAlpha > 0.01f) {
            val bladeLen = 24.dp.toPx() * popScale
            val bladeWidth = 4.2.dp.toPx() * popScale
            val handleLen = 13.dp.toPx() * popScale
            val ringRadius = 5.4.dp.toPx() * popScale
            val shadowColor = Color.Black.copy(alpha = scissorAlpha * 0.55f)
            val bladeFill = Color.White.copy(alpha = scissorAlpha)
            val accentStroke = accentColor.copy(alpha = scissorAlpha)

            drawCircle(
                color = Color.Black.copy(alpha = scissorAlpha * 0.32f),
                radius = 22.dp.toPx() * popScale,
                center = Offset(centerX, pivotY)
            )

            for (side in listOf(-1f, 1f)) {
                rotate(degrees = side * openAngleDeg, pivot = Offset(centerX, pivotY)) {
                    val bladePath = Path().apply {
                        moveTo(centerX, pivotY - 2.dp.toPx())
                        lineTo(centerX + side * bladeWidth, pivotY + bladeLen * 0.48f)
                        lineTo(centerX, pivotY + bladeLen)
                        lineTo(centerX - side * (bladeWidth * 0.35f), pivotY + bladeLen * 0.28f)
                        close()
                    }
                    drawPath(
                        path = bladePath,
                        color = shadowColor,
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                    drawPath(path = bladePath, color = bladeFill)

                    drawLine(
                        color = shadowColor,
                        start = Offset(centerX, pivotY),
                        end = Offset(centerX - side * 3.5.dp.toPx(), pivotY - handleLen),
                        strokeWidth = 4.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = bladeFill,
                        start = Offset(centerX, pivotY),
                        end = Offset(centerX - side * 3.5.dp.toPx(), pivotY - handleLen),
                        strokeWidth = 2.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    val ringCenter = Offset(
                        centerX - side * (6.5.dp.toPx() * popScale),
                        pivotY - handleLen - (4.5.dp.toPx() * popScale)
                    )
                    drawCircle(
                        color = shadowColor,
                        radius = ringRadius,
                        center = ringCenter,
                        style = Stroke(width = 4.6.dp.toPx())
                    )
                    drawCircle(
                        color = accentStroke,
                        radius = ringRadius,
                        center = ringCenter,
                        style = Stroke(width = 2.8.dp.toPx())
                    )
                }
            }

            drawCircle(
                color = shadowColor,
                radius = 4.4.dp.toPx() * popScale,
                center = Offset(centerX, pivotY)
            )
            drawCircle(
                color = accentStroke,
                radius = 3.2.dp.toPx() * popScale,
                center = Offset(centerX, pivotY)
            )
            drawCircle(
                color = bladeFill,
                radius = 1.4.dp.toPx() * popScale,
                center = Offset(centerX, pivotY)
            )
        }

        if (p in 0.36f..0.96f) {
            val burstT = ((p - 0.36f) / 0.60f).coerceIn(0f, 1f)
            val sparkAlpha = (1f - burstT) * (1f - burstT)
            val angles = floatArrayOf(-155f, -120f, -60f, -25f, 25f, 155f)
            for (i in angles.indices) {
                val rad = Math.toRadians(angles[i].toDouble())
                val innerR = (8.dp.toPx()) + (26.dp.toPx()) * burstT
                val outerR = innerR + (10.dp.toPx()) * (1f - burstT * 0.6f)
                val sx = centerX + cos(rad).toFloat() * innerR
                val sy = midY + sin(rad).toFloat() * innerR
                val ex = centerX + cos(rad).toFloat() * outerR
                val ey = midY + sin(rad).toFloat() * outerR
                drawLine(
                    color = (if (i % 2 == 0) accentColor else sparkColor).copy(alpha = sparkAlpha),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun DeleteDissolveOverlay(
    event: DeleteEffectEvent,
    clipLeftX: Float,
    clipWidthPx: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    errorColor: Color,
    onFinished: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val progress = remember(event.id) { Animatable(0f) }
    val trackAccent = Color(event.accentColorArgb)

    LaunchedEffect(event.id) {
        if (prefs.hapticFeedbackEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 420
            MotionPreference.STANDARD -> 300
            MotionPreference.REDUCED -> 150
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = progress.value
    val reduced = prefs.motionPreference == MotionPreference.REDUCED

    Canvas(modifier = Modifier.fillMaxSize()) {
        val visibleLeft = clipLeftX.coerceIn(-40f, size.width + 40f)
        val visibleRight = (clipLeftX + clipWidthPx).coerceIn(-40f, size.width + 40f)
        val visibleW = (visibleRight - visibleLeft).coerceAtLeast(1f)
        val cx = visibleLeft + visibleW * 0.5f
        val cy = trackTopY + trackHeightPx * 0.5f

        val shrink = 1f - 0.45f * p
        val boxAlpha = (1f - p * 1.25f).coerceIn(0f, 1f)
        if (boxAlpha > 0.01f) {
            val drawW = visibleW * shrink
            val drawH = trackHeightPx * shrink
            val topLeft = Offset(cx - drawW * 0.5f, cy - drawH * 0.5f)
            val corner = CornerRadius(16.dp.toPx() * shrink, 16.dp.toPx() * shrink)
            drawRoundRect(
                color = errorColor.copy(alpha = boxAlpha * 0.34f),
                topLeft = topLeft,
                size = Size(drawW, drawH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = errorColor.copy(alpha = boxAlpha * 0.85f),
                topLeft = topLeft,
                size = Size(drawW, drawH),
                cornerRadius = corner,
                style = Stroke(width = 2.2.dp.toPx())
            )
        }

        if (reduced) return@Canvas

        val particleCount = 14
        val fade = (1f - p) * (1f - p * 0.6f)
        for (i in 0 until particleCount) {
            val frac = (i + 0.5f) / particleCount
            val seedX = visibleLeft + visibleW * frac
            val seedY = trackTopY + trackHeightPx * (0.22f + ((i * 37) % 10) * 0.06f)
            val driftX = ((i % 5) - 2) * 14.dp.toPx() * p
            val driftY = -(12.dp.toPx() + ((i * 19) % 24).dp.toPx()) * p
            val radius = (3.4.dp.toPx() + (i % 3) * 1.1.dp.toPx()) * (1f - p * 0.7f)
            val col = if (i % 2 == 0) errorColor else trackAccent
            drawCircle(
                color = col.copy(alpha = (fade * 0.9f).coerceIn(0f, 1f)),
                radius = radius.coerceAtLeast(0.5f),
                center = Offset(seedX + driftX, seedY + driftY)
            )
        }
    }
}

@Composable
private fun AudioMorphOverlay(
    event: AudioMorphEffectEvent,
    clipLeftX: Float,
    clipWidthPx: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    onFinished: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val progress = remember(event.id) { Animatable(0f) }
    val fromColor = Color(event.fromColorArgb)
    val toColor = Color(event.toColorArgb)

    LaunchedEffect(event.id) {
        if (prefs.hapticFeedbackEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 640
            MotionPreference.STANDARD -> 460
            MotionPreference.REDUCED -> 180
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = progress.value
    val reduced = prefs.motionPreference == MotionPreference.REDUCED

    Canvas(modifier = Modifier.fillMaxSize()) {
        val visibleLeft = clipLeftX.coerceIn(-20f, size.width + 20f)
        val visibleRight = (clipLeftX + clipWidthPx).coerceIn(-20f, size.width + 20f)
        val visibleW = (visibleRight - visibleLeft).coerceAtLeast(1f)
        val cy = trackTopY + trackHeightPx * 0.5f

        val envelopeAlpha = when {
            p < 0.14f -> p / 0.14f
            p < 0.72f -> 1f
            else -> (1f - (p - 0.72f) / 0.28f).coerceIn(0f, 1f)
        }
        val blendColor = lerp(fromColor, toColor, (p * 1.35f).coerceIn(0f, 1f))

        if (envelopeAlpha > 0.01f) {
            drawRoundRect(
                color = blendColor.copy(alpha = envelopeAlpha * 0.34f),
                topLeft = Offset(visibleLeft, trackTopY),
                size = Size(visibleW, trackHeightPx),
                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
            )
            drawRoundRect(
                color = blendColor.copy(alpha = envelopeAlpha * 0.92f),
                topLeft = Offset(visibleLeft, trackTopY),
                size = Size(visibleW, trackHeightPx),
                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                style = Stroke(width = 2.4.dp.toPx())
            )
        }

        if (reduced) return@Canvas

        val sweepFraction = (p / 0.76f).coerceIn(0f, 1f)
        val sweepX = visibleLeft + visibleW * sweepFraction
        val sweepAlpha = if (p < 0.74f) 1f else (1f - (p - 0.74f) / 0.26f).coerceIn(0f, 1f)

        val barCount = (visibleW / 7.dp.toPx()).toInt().coerceIn(10, 48)
        val barSpacing = visibleW / barCount
        for (i in 0 until barCount) {
            val bx = visibleLeft + barSpacing * (i + 0.5f)
            val barPosFrac = (i.toFloat() / barCount)
            val localP = ((sweepFraction - barPosFrac * 0.75f) / 0.32f).coerceIn(0f, 1f)
            if (localP <= 0.01f) continue
            val overshoot = if (localP < 0.65f) {
                val u = localP / 0.65f
                u * 1.24f
            } else {
                1.24f - 0.24f * ((localP - 0.65f) / 0.35f)
            }
            val waveShape = 0.25f + 0.62f * abs(sin((i * 0.68f + p * 5.2f).toDouble())).toFloat()
            val barH = trackHeightPx * 0.76f * waveShape * overshoot
            val barCol = lerp(fromColor, toColor, localP)
            drawLine(
                color = barCol.copy(alpha = envelopeAlpha * 0.95f),
                start = Offset(bx, cy - barH * 0.5f),
                end = Offset(bx, cy + barH * 0.5f),
                strokeWidth = (barSpacing * 0.48f).coerceIn(2.dp.toPx(), 4.dp.toPx()),
                cap = StrokeCap.Round
            )
        }

        if (sweepAlpha > 0.01f && p < 0.85f) {
            drawLine(
                color = toColor.copy(alpha = sweepAlpha * 0.45f),
                start = Offset(sweepX, trackTopY - 2.dp.toPx()),
                end = Offset(sweepX, trackTopY + trackHeightPx + 2.dp.toPx()),
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = sweepAlpha),
                start = Offset(sweepX, trackTopY + 2.dp.toPx()),
                end = Offset(sweepX, trackTopY + trackHeightPx - 2.dp.toPx()),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun scrollPxToTimelineMs(
    scrollPx: Int,
    maxScrollPx: Int,
    pixelsPerSecond: Float,
    totalDurationMs: Long
): Long {
    if (scrollPx <= 0 || pixelsPerSecond <= 0f) return 0L
    if (maxScrollPx > 0 && scrollPx >= maxScrollPx) return totalDurationMs
    return ((scrollPx / pixelsPerSecond) * 1000f).toLong().coerceIn(0L, totalDurationMs)
}
