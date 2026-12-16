package com.caly.studio.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import com.caly.studio.desktop.state.DesktopDeleteEffectEvent
import com.caly.studio.desktop.state.DesktopSplitEffectEvent
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopTimelinePanel(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    modifier: Modifier = Modifier
) {
    val project = state.activeProject ?: return
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    var showAddTrackMenu by remember { mutableStateOf(false) }

    val pps = state.pixelsPerSecond.coerceIn(24f, 320f)
    val density = LocalDensity.current
    val totalTimelineMs = max(project.totalDurationMs + 15_000L, 45_000L)
    val contentWidthDp = with(density) { ((totalTimelineMs / 1000f) * pps).toDp() }
    val trackHeaderWidth = 178.dp
    val trackHeight = 56.dp

    val splitProgress = remember { Animatable(1f) }
    LaunchedEffect(state.splitEffect?.nonce) {
        if (state.splitEffect != null) {
            splitProgress.snapTo(0f)
            splitProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            controller.clearSplitEffect()
        }
    }

    val deleteProgress = remember { Animatable(1f) }
    LaunchedEffect(state.deleteEffect?.nonce) {
        if (state.deleteEffect != null) {
            deleteProgress.snapTo(0f)
            deleteProgress.animateTo(1f, tween(290, easing = FastOutSlowInEasing))
            controller.clearDeleteEffect()
        }
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    IconButton(onClick = { controller.undo() }, enabled = state.canUndo, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Desfazer (Ctrl+Z)", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { controller.redo() }, enabled = state.canRedo, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Refazer (Ctrl+Y)", modifier = Modifier.size(18.dp))
                    }

                    Spacer(Modifier.width(6.dp))

                    TimelineToolPill(
                        icon = Icons.Rounded.ContentCut,
                        label = "Dividir",
                        enabled = state.selectedClip != null || project.clipCount > 0,
                        onClick = { controller.splitSelectedAtPlayhead() }
                    )
                    TimelineToolPill(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Duplicar",
                        enabled = state.selectedClip != null,
                        onClick = { controller.duplicateSelectedClip() }
                    )
                    TimelineToolPill(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Excluir",
                        enabled = state.selectedClip != null,
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { controller.deleteSelectedClip() }
                    )

                    Spacer(Modifier.width(6.dp))

                    Box {
                        TimelineToolPill(
                            icon = Icons.Rounded.Add,
                            label = "Faixa",
                            enabled = true,
                            onClick = { showAddTrackMenu = true }
                        )
                        DropdownMenu(expanded = showAddTrackMenu, onDismissRequest = { showAddTrackMenu = false }) {
                            DropdownMenuItem(text = { Text("Nova Faixa de Vídeo") }, onClick = { controller.addTrack(TrackType.VIDEO); showAddTrackMenu = false })
                            DropdownMenuItem(text = { Text("Nova Faixa Overlay") }, onClick = { controller.addTrack(TrackType.OVERLAY); showAddTrackMenu = false })
                            DropdownMenuItem(text = { Text("Nova Faixa de Texto") }, onClick = { controller.addTrack(TrackType.TEXT); showAddTrackMenu = false })
                            DropdownMenuItem(text = { Text("Nova Faixa de Áudio") }, onClick = { controller.addTrack(TrackType.AUDIO); showAddTrackMenu = false })
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DesktopMorphingPill(
                        checked = project.snappingEnabled,
                        icon = Icons.Rounded.AutoFixHigh,
                        label = "Ímã",
                        onCheckedChange = { controller.toggleSnapping() }
                    )
                    DesktopMorphingPill(
                        checked = project.rippleModeEnabled,
                        icon = Icons.Rounded.Link,
                        label = "Ripple",
                        onCheckedChange = { controller.toggleRippleMode() }
                    )
                    IconButton(onClick = { controller.setTimelineZoom(pps - 20f) }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Reduzir zoom", modifier = Modifier.size(15.dp))
                    }
                    DesktopStudioSlider(
                        value = pps,
                        onValueChange = { controller.setTimelineZoom(it) },
                        valueRange = 24f..320f,
                        modifier = Modifier.width(120.dp)
                    )
                    IconButton(onClick = { controller.setTimelineZoom(pps + 20f) }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Aumentar zoom", modifier = Modifier.size(15.dp))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onPointerEvent(PointerEventType.Scroll) { event ->
                        if (event.keyboardModifiers.isCtrlPressed) {
                            val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            controller.setTimelineZoom(pps - dy * 18f)
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .width(trackHeaderWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "FAIXAS (${project.tracks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(vScroll)
                    ) {
                        project.tracks.forEach { track ->
                            TrackHeaderCell(
                                track = track,
                                height = trackHeight,
                                onToggleMute = { controller.toggleTrackMute(track.id) },
                                onToggleVisibility = { controller.toggleTrackVisibility(track.id) },
                                onToggleLock = { controller.toggleTrackLock(track.id) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(hScroll)
                    ) {
                        TimeRulerBar(
                            totalMs = totalTimelineMs,
                            pps = pps,
                            widthDp = contentWidthDp,
                            onSeekMs = { controller.seekTo(it) }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .width(contentWidthDp)
                                .verticalScroll(vScroll)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                project.tracks.forEach { track ->
                                    TrackLaneRow(
                                        track = track,
                                        state = state,
                                        controller = controller,
                                        pps = pps,
                                        height = trackHeight,
                                        splitEffect = state.splitEffect?.takeIf { it.trackId == track.id },
                                        splitProgress = splitProgress.value,
                                        deleteEffect = state.deleteEffect?.takeIf { it.trackId == track.id },
                                        deleteProgress = deleteProgress.value
                                    )
                                }
                            }

                            state.snapGuideMs?.let { snapMs ->
                                val snapX = ((snapMs / 1000f) * pps).roundToInt()
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(snapX, 0) }
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(Color(0xFF00E5FF))
                                )
                            }
                        }
                    }

                    val playheadPx = ((state.playheadMs / 1000f) * pps) - hScroll.value
                    val primaryColor = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (playheadPx in -20f..(size.width + 20f)) {
                            drawLine(
                                color = primaryColor,
                                start = Offset(playheadPx, 12f),
                                end = Offset(playheadPx, size.height),
                                strokeWidth = 2.4f
                            )
                            val head = Path().apply {
                                moveTo(playheadPx - 7f, 2f)
                                lineTo(playheadPx + 7f, 2f)
                                lineTo(playheadPx + 7f, 12f)
                                lineTo(playheadPx, 20f)
                                lineTo(playheadPx - 7f, 12f)
                                close()
                            }
                            drawPath(head, color = primaryColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeRulerBar(
    totalMs: Long,
    pps: Float,
    widthDp: Dp,
    onSeekMs: (Long) -> Unit
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tickColor = MaterialTheme.colorScheme.outlineVariant
    val stepSec = when {
        pps >= 160f -> 1
        pps >= 75f -> 2
        pps >= 40f -> 5
        else -> 10
    }
    val totalSecs = (totalMs / 1000L).toInt()

    Box(
        modifier = Modifier
            .width(widthDp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(pps) {
                detectTapGestures { offset ->
                    val ms = ((offset.x / pps) * 1000f).toLong().coerceAtLeast(0L)
                    onSeekMs(ms)
                }
            }
            .pointerInput(pps) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val ms = ((change.position.x / pps) * 1000f).toLong().coerceAtLeast(0L)
                    onSeekMs(ms)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (s in 0..totalSecs step stepSec) {
                val x = s * pps
                drawLine(tickColor, Offset(x, size.height * 0.45f), Offset(x, size.height), 1.2f)
                val halfX = (s + stepSec * 0.5f) * pps
                if (halfX < size.width) {
                    drawLine(tickColor.copy(alpha = 0.45f), Offset(halfX, size.height * 0.72f), Offset(halfX, size.height), 1f)
                }
            }
        }
        for (s in 0..totalSecs step stepSec) {
            val xPx = (s * pps).roundToInt()
            Text(
                text = formatDurationShort(s * 1000L),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = labelColor,
                modifier = Modifier.offset { IntOffset(xPx + 4, 3) }
            )
        }
    }
}

@Composable
private fun TrackHeaderCell(
    track: Track,
    height: Dp,
    onToggleMute: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit
) {
    val accent = Color(track.accentColorArgb)
    val trackIcon = when (track.type) {
        TrackType.VIDEO -> Icons.Rounded.Movie
        TrackType.OVERLAY -> Icons.Rounded.Layers
        TrackType.TEXT -> Icons.Rounded.Title
        TrackType.AUDIO -> Icons.Rounded.MusicNote
        TrackType.ADJUSTMENT -> Icons.Rounded.AutoFixHigh
    }

    Column(modifier = Modifier.fillMaxWidth().height(height)) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(trackIcon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.clips.size} clipe(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                IconButton(onClick = onToggleMute, modifier = Modifier.size(22.dp)) {
                    Icon(
                        if (track.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Silenciar",
                        tint = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (track.type != TrackType.AUDIO) {
                    IconButton(onClick = onToggleVisibility, modifier = Modifier.size(22.dp)) {
                        Icon(
                            if (track.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Visibilidade",
                            tint = if (!track.isVisible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                IconButton(onClick = onToggleLock, modifier = Modifier.size(22.dp)) {
                    Icon(
                        if (track.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = "Travar",
                        tint = if (track.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        )
    }
}

@Composable
private fun TrackLaneRow(
    track: Track,
    state: DesktopStudioState,
    controller: DesktopStudioController,
    pps: Float,
    height: Dp,
    splitEffect: DesktopSplitEffectEvent?,
    splitProgress: Float,
    deleteEffect: DesktopDeleteEffectEvent?,
    deleteProgress: Float
) {
    val laneBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val density = LocalDensity.current
    val accent = Color(track.accentColorArgb)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(laneBg)
            .padding(vertical = 4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(borderColor, Offset(0f, size.height), Offset(size.width, size.height), 1f)
        }

        track.clips.forEach { clip ->
            val selected = clip.id == state.selectedClipId
            val xPx = ((clip.startPositionMs / 1000f) * pps).roundToInt()
            val wDp = with(density) { ((clip.timelineDurationMs / 1000f) * pps).coerceAtLeast(28f).toDp() }

            TimelineClipBlock(
                clip = clip,
                trackId = track.id,
                selected = selected,
                accent = accent,
                widthDp = wDp,
                xOffsetPx = xPx,
                pps = pps,
                thumbnails = state.clipThumbnails[clip.id].orEmpty(),
                waveform = state.clipWaveforms[clip.id],
                controller = controller
            )
        }

        if (deleteEffect != null && deleteProgress < 1f) {
            val ghostX = ((deleteEffect.startPositionMs / 1000f) * pps).roundToInt()
            val ghostW = with(density) { ((deleteEffect.durationMs / 1000f) * pps).coerceAtLeast(28f).toDp() }
            val alpha = (1f - deleteProgress).coerceIn(0f, 1f)
            val scale = 1f - deleteProgress * 0.22f
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f * alpha),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = alpha)),
                modifier = Modifier
                    .offset { IntOffset(ghostX, 0) }
                    .width(ghostW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
            ) {}
        }

        if (splitEffect != null && splitProgress < 1f) {
            val cutX = (splitEffect.splitPositionMs / 1000f) * pps
            val flashAlpha = (1f - splitProgress).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowW = 24f * (1f - splitProgress * 0.5f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = flashAlpha * 0.9f), Color.Transparent),
                        startX = cutX - glowW,
                        endX = cutX + glowW
                    ),
                    topLeft = Offset(cutX - glowW, 0f),
                    size = androidx.compose.ui.geometry.Size(glowW * 2f, size.height)
                )
                drawLine(Color(0xFF00E5FF).copy(alpha = flashAlpha), Offset(cutX, 0f), Offset(cutX, size.height), strokeWidth = 3f)
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: Clip,
    trackId: String,
    selected: Boolean,
    accent: Color,
    widthDp: Dp,
    xOffsetPx: Int,
    pps: Float,
    thumbnails: List<ImageBitmap>,
    waveform: FloatArray?,
    controller: DesktopStudioController
) {
    val prefs = LocalDesktopPreferences.current
    var dragAccumPx by remember(clip.id) { mutableStateOf(0f) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val borderCol by animateColorAsState(
        targetValue = when {
            selected -> Color.White
            hovered -> accent.copy(alpha = 0.95f)
            else -> accent.copy(alpha = 0.55f)
        },
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderW by animateDpAsState(
        targetValue = if (selected) 2.dp else if (hovered) 1.5.dp else 1.dp,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (selected) 0.44f else if (hovered) 0.34f else 0.24f),
        border = BorderStroke(borderW, borderCol),
        modifier = Modifier
            .offset { IntOffset(xOffsetPx, 0) }
            .width(widthDp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null) { controller.selectClip(clip.id) }
            .pointerInput(clip.id, pps) {
                detectDragGestures(
                    onDragStart = {
                        dragAccumPx = 0f
                        controller.selectClip(clip.id)
                    },
                    onDragEnd = {
                        val deltaMs = ((dragAccumPx / pps) * 1000f).toLong()
                        if (deltaMs != 0L) {
                            controller.moveClip(clip.id, trackId, (clip.startPositionMs + deltaMs).coerceAtLeast(0L), commitHistory = true)
                        }
                        controller.clearSnapGuide()
                        dragAccumPx = 0f
                    },
                    onDragCancel = {
                        controller.clearSnapGuide()
                        dragAccumPx = 0f
                    }
                ) { change, dragAmount ->
                    change.consume()
                    dragAccumPx += dragAmount.x
                    val deltaMs = ((dragAccumPx / pps) * 1000f).toLong()
                    if (abs(deltaMs) >= 15L) {
                        controller.moveClip(clip.id, trackId, (clip.startPositionMs + deltaMs).coerceAtLeast(0L), commitHistory = false)
                        dragAccumPx = 0f
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (thumbnails.isNotEmpty() && (clip.kind == MediaKind.VIDEO || clip.kind == MediaKind.IMAGE)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    thumbnails.forEach { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.58f,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            if (waveform != null && waveform.isNotEmpty() && (clip.kind == MediaKind.AUDIO || clip.kind == MediaKind.VIDEO)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = size.width / waveform.size.coerceAtLeast(1)
                    val baseY = size.height * 0.84f
                    val maxH = size.height * (if (clip.kind == MediaKind.AUDIO) 0.62f else 0.34f)
                    val barColor = Color.White.copy(alpha = if (clip.isMuted) 0.2f else 0.7f)
                    waveform.forEachIndexed { idx, peak ->
                        val h = peak.coerceIn(0.05f, 1f) * maxH
                        val x = idx * step
                        drawLine(barColor, Offset(x, baseY - h), Offset(x, baseY), strokeWidth = (step * 0.65f).coerceIn(1.2f, 3f))
                    }
                }
            }

            val kfs = clip.allKeyframeTimestampsMs()
            if (kfs.isNotEmpty()) {
                val clipDur = clip.timelineDurationMs.coerceAtLeast(1L)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    kfs.forEach { kfMs ->
                        val x = (kfMs.toFloat() / clipDur.toFloat()).coerceIn(0f, 1f) * size.width
                        val y = size.height * 0.5f
                        val r = 4.5f
                        val diamond = Path().apply {
                            moveTo(x, y - r)
                            lineTo(x + r, y)
                            lineTo(x, y + r)
                            lineTo(x - r, y)
                            close()
                        }
                        drawPath(diamond, Color(0xFFFFD600))
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = clip.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (clip.audioConfig.voiceEnhanceEnabled && !clip.audioConfig.voiceEnhanceBypassCompare) {
                    ClipBadge("Voz IA", Color(0xFF00E5FF))
                }
                if (clip.imageConfig.enhanceEnabled && !clip.imageConfig.bypassCompare) {
                    ClipBadge("${clip.imageConfig.scaleFactor.label} IA", Color(0xFF69F0AE))
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(8.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.88f))
                        .pointerInput(clip.id, pps) {
                            detectDragGestures(onDragEnd = { controller.trimClipStart(clip.id, 0L, commitHistory = true) }) { change, drag ->
                                change.consume()
                                val deltaMs = ((drag.x / pps) * 1000f).toLong()
                                if (deltaMs != 0L) controller.trimClipStart(clip.id, deltaMs, commitHistory = false)
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(8.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.88f))
                        .pointerInput(clip.id, pps) {
                            detectDragGestures(onDragEnd = { controller.trimClipEnd(clip.id, 0L, commitHistory = true) }) { change, drag ->
                                change.consume()
                                val deltaMs = ((drag.x / pps) * 1000f).toLong()
                                if (deltaMs != 0L) controller.trimClipEnd(clip.id, deltaMs, commitHistory = false)
                            }
                        }
                )
            }
        }
    }
}

@Composable
private fun ClipBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.92f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun TimelineToolPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            pressed -> 0.92f
            hovered -> 1.04f
            else -> 1f
        },
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val effTint = if (enabled) tint else tint.copy(alpha = 0.35f)
    val bg by animateColorAsState(
        targetValue = if (hovered && enabled) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(12.dp))
            .hoverable(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = effTint, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = effTint, fontWeight = FontWeight.SemiBold)
        }
    }
}
