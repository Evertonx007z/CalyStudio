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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.timeline.TimelineEngine
import com.caly.studio.desktop.state.DesktopAudioMorphEffectEvent
import com.caly.studio.desktop.state.DesktopDeleteEffectEvent
import com.caly.studio.desktop.state.DesktopSplitEffectEvent
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private class DesktopClipDragController {
    var activeClipId by mutableStateOf<String?>(null)
    var originStartMs: Long = 0L
    var originTrackIndex: Int = 0
    var targetTrackId by mutableStateOf("")
    var accumX by mutableFloatStateOf(0f)
    var accumY by mutableFloatStateOf(0f)
    var hoveredAudioTrackId by mutableStateOf<String?>(null)
}

private data class PendingVideoToAudioDrop(
    val clipId: String,
    val clipName: String,
    val targetAudioTrackId: String,
    val targetTrackName: String,
    val desiredStartMs: Long
)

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
    val dragController = remember { DesktopClipDragController() }
    var showAddTrackMenu by remember { mutableStateOf(false) }
    var pendingAudioDrop by remember { mutableStateOf<PendingVideoToAudioDrop?>(null) }

    val pps = state.pixelsPerSecond.coerceIn(24f, 320f)
    val density = LocalDensity.current
    val startPadPx = 0f
    val totalTimelineMs = max(project.totalDurationMs + 15_000L, 45_000L)
    val contentWidthDp = with(density) { ((totalTimelineMs / 1000f) * pps).toDp() }
    val trackHeaderWidth = 194.dp
    val trackHeight = state.preferences.timelineTrackHeightDp.coerceIn(44, 84).dp
    val trackSpacing = 6.dp
    val trackHeightPx = with(density) { trackHeight.toPx() }
    val trackSpacingPx = with(density) { trackSpacing.toPx() }
    val trackStridePx = trackHeightPx + trackSpacingPx
    val totalTracksHeightDp = (trackHeight + trackSpacing) * project.tracks.size + 12.dp

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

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
                        tint = errorColor,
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
                        DropdownMenu(
                            expanded = showAddTrackMenu,
                            onDismissRequest = { showAddTrackMenu = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            TrackAddMenuItem(
                                icon = Icons.Rounded.Movie,
                                accent = Color(0xFF7C4DFF),
                                title = "Faixa de Vídeo",
                                subtitle = "Clipes principais de vídeo",
                                onClick = { controller.addTrack(TrackType.VIDEO); showAddTrackMenu = false }
                            )
                            TrackAddMenuItem(
                                icon = Icons.Rounded.Layers,
                                accent = Color(0xFF00C2A8),
                                title = "Faixa Overlay",
                                subtitle = "PiP, fotos e PNGs transparentes",
                                onClick = { controller.addTrack(TrackType.OVERLAY); showAddTrackMenu = false }
                            )
                            TrackAddMenuItem(
                                icon = Icons.Rounded.Title,
                                accent = Color(0xFFFF4D8D),
                                title = "Faixa de Texto",
                                subtitle = "Títulos cinéticos e legendas",
                                onClick = { controller.addTrack(TrackType.TEXT); showAddTrackMenu = false }
                            )
                            TrackAddMenuItem(
                                icon = Icons.Rounded.MusicNote,
                                accent = Color(0xFFFF9800),
                                title = "Faixa de Áudio",
                                subtitle = "Músicas, narração e efeitos",
                                onClick = { controller.addTrack(TrackType.AUDIO); showAddTrackMenu = false }
                            )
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
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(trackSpacing)
                    ) {
                        project.tracks.forEach { track ->
                            TrackHeaderCell(
                                track = track,
                                height = trackHeight,
                                isDropHighlighted = dragController.hoveredAudioTrackId == track.id ||
                                    (dragController.activeClipId != null && dragController.targetTrackId == track.id),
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
                            startPadPx = startPadPx,
                            widthDp = contentWidthDp,
                            hScroll = hScroll,
                            onSeekMs = { controller.seekTo(it) }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .width(contentWidthDp)
                                .verticalScroll(vScroll)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(contentWidthDp)
                                    .height(totalTracksHeightDp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .pointerInput(Unit) {
                                        detectTapGestures { controller.selectClip(null) }
                                    }
                            ) {
                                val topPadPx = with(density) { 6.dp.toPx() }

                                project.tracks.forEachIndexed { idx, track ->
                                    val laneTopPx = topPadPx + idx * trackStridePx
                                    val isAudioHover = dragController.hoveredAudioTrackId == track.id
                                    val isTrackTarget = dragController.activeClipId != null && dragController.targetTrackId == track.id
                                    val laneTint = when {
                                        isAudioHover -> Color(track.accentColorArgb).copy(alpha = 0.24f)
                                        isTrackTarget -> Color(track.accentColorArgb).copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(0, laneTopPx.roundToInt()) }
                                            .fillMaxWidth()
                                            .height(trackHeight)
                                            .background(laneTint)
                                            .border(
                                                width = if (isAudioHover) 1.5.dp else 0.5.dp,
                                                color = if (isAudioHover) Color(track.accentColorArgb) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                                            )
                                    )
                                }

                                project.tracks.forEachIndexed { trackIndex, track ->
                                    val trackTopPx = topPadPx + trackIndex * trackStridePx
                                    track.clips.forEach { clip ->
                                        key(clip.id) {
                                            DesktopDraggableClipBlock(
                                                clip = clip,
                                                track = track,
                                                trackIndex = trackIndex,
                                                allTracks = project.tracks,
                                                isSelected = clip.id == state.selectedClipId,
                                                trackTopPx = trackTopPx,
                                                trackHeight = trackHeight,
                                                trackStridePx = trackStridePx,
                                                pps = pps,
                                                startPadPx = startPadPx,
                                                hScroll = hScroll,
                                                playheadMsProvider = { state.playheadMs },
                                                thumbnails = state.clipThumbnails[clip.id].orEmpty(),
                                                waveform = state.clipWaveforms[clip.id],
                                                dragController = dragController,
                                                controller = controller,
                                                onRequestVideoToAudioDrop = { drop -> pendingAudioDrop = drop }
                                            )
                                        }
                                    }
                                }

                                state.snapGuideMs?.let { snapMs ->
                                    val snapX = (startPadPx + (snapMs / 1000f) * pps).roundToInt()
                                    Box(
                                        modifier = Modifier
                                            .zIndex(30f)
                                            .offset { IntOffset(snapX, 0) }
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(Color(0xFF00E5FF))
                                    )
                                }

                                state.splitEffect?.let { ev ->
                                    val tIdx = project.tracks.indexOfFirst { it.id == ev.trackId }
                                    if (tIdx >= 0) {
                                        val centerX = startPadPx + (ev.splitPositionMs / 1000f) * pps
                                        val topY = topPadPx + tIdx * trackStridePx
                                        Box(modifier = Modifier.fillMaxSize().zIndex(40f)) {
                                            DesktopSplitScissorOverlay(
                                                event = ev,
                                                centerX = centerX,
                                                trackTopY = topY,
                                                trackHeightPx = trackHeightPx,
                                                accentColor = primaryColor,
                                                sparkColor = tertiaryColor,
                                                onFinished = { controller.clearSplitEffect() }
                                            )
                                        }
                                    }
                                }

                                state.deleteEffect?.let { ev ->
                                    val tIdx = project.tracks.indexOfFirst { it.id == ev.trackId }
                                    if (tIdx >= 0) {
                                        val leftX = startPadPx + (ev.startPositionMs / 1000f) * pps
                                        val widthPx = ((ev.durationMs / 1000f) * pps).coerceAtLeast(28f)
                                        val topY = topPadPx + tIdx * trackStridePx
                                        Box(modifier = Modifier.fillMaxSize().zIndex(40f)) {
                                            DesktopDeleteDissolveOverlay(
                                                event = ev,
                                                clipLeftX = leftX,
                                                clipWidthPx = widthPx,
                                                trackTopY = topY,
                                                trackHeightPx = trackHeightPx,
                                                errorColor = errorColor,
                                                onFinished = { controller.clearDeleteEffect() }
                                            )
                                        }
                                    }
                                }

                                state.audioMorphEffect?.let { ev ->
                                    val tIdx = project.tracks.indexOfFirst { it.id == ev.trackId }
                                    if (tIdx >= 0) {
                                        val leftX = startPadPx + (ev.startPositionMs / 1000f) * pps
                                        val widthPx = ((ev.durationMs / 1000f) * pps).coerceAtLeast(28f)
                                        val topY = topPadPx + tIdx * trackStridePx
                                        Box(modifier = Modifier.fillMaxSize().zIndex(40f)) {
                                            DesktopAudioMorphOverlay(
                                                event = ev,
                                                clipLeftX = leftX,
                                                clipWidthPx = widthPx,
                                                trackTopY = topY,
                                                trackHeightPx = trackHeightPx,
                                                onFinished = { controller.clearAudioMorphEffect() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TimelinePlayheadOverlay(
                        isPlaying = state.isPlaying,
                        pps = pps,
                        startPadPx = startPadPx,
                        hScroll = hScroll,
                        primaryColor = primaryColor,
                        controller = controller
                    )
                }
            }
        }
    }
    pendingAudioDrop?.let { drop ->
        AlertDialog(
            onDismissRequest = { pendingAudioDrop = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Extrair Áudio do Vídeo", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "O que deseja fazer com \"${drop.clipName}\" ao soltar em ${drop.targetTrackName}?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        controller.convertVideoClipToAudio(
                            clipId = drop.clipId,
                            targetAudioTrackId = drop.targetAudioTrackId,
                            desiredStartMs = drop.desiredStartMs,
                            keepOriginalVideoMuted = true
                        )
                        pendingAudioDrop = null
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Extrair e silenciar vídeo")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            controller.convertVideoClipToAudio(
                                clipId = drop.clipId,
                                targetAudioTrackId = drop.targetAudioTrackId,
                                desiredStartMs = drop.desiredStartMs,
                                keepOriginalVideoMuted = false
                            )
                            pendingAudioDrop = null
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Converter só em áudio")
                    }
                    TextButton(onClick = { pendingAudioDrop = null }) {
                        Text("Cancelar")
                    }
                }
            }
        )
    }
}

@Composable
private fun TimelinePlayheadOverlay(
    isPlaying: Boolean,
    pps: Float,
    startPadPx: Float,
    hScroll: androidx.compose.foundation.ScrollState,
    primaryColor: Color,
    controller: DesktopStudioController
) {
    val livePlayheadMs by controller.livePlayheadMs.collectAsState()
    LaunchedEffect(livePlayheadMs, isPlaying, pps) {
        if (isPlaying) {
            val playheadX = (startPadPx + (livePlayheadMs / 1000f) * pps).roundToInt()
            val viewportW = hScroll.viewportSize
            if (viewportW > 0) {
                val rightBound = hScroll.value + viewportW - 96
                if (playheadX > rightBound) {
                    hScroll.scrollTo((playheadX - viewportW / 4).coerceAtLeast(0))
                } else if (playheadX < hScroll.value) {
                    hScroll.scrollTo((playheadX - 64).coerceAtLeast(0))
                }
            }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val playheadPx = startPadPx + ((livePlayheadMs / 1000f) * pps) - hScroll.value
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

@Composable
private fun DesktopDraggableClipBlock(
    clip: Clip,
    track: Track,
    trackIndex: Int,
    allTracks: List<Track>,
    isSelected: Boolean,
    trackTopPx: Float,
    trackHeight: Dp,
    trackStridePx: Float,
    pps: Float,
    startPadPx: Float,
    hScroll: androidx.compose.foundation.ScrollState,
    playheadMsProvider: () -> Long,
    thumbnails: List<ImageBitmap>,
    waveform: FloatArray?,
    dragController: DesktopClipDragController,
    controller: DesktopStudioController,
    onRequestVideoToAudioDrop: (PendingVideoToAudioDrop) -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val density = LocalDensity.current
    val handleW = 11.dp
    val handleWPx = with(density) { handleW.toPx() }

    val latestClip by rememberUpdatedState(clip)
    val latestTrack by rememberUpdatedState(track)
    val latestTrackIndex by rememberUpdatedState(trackIndex)
    val latestAllTracks by rememberUpdatedState(allTracks)
    val latestPps by rememberUpdatedState(pps)

    val isLifted = dragController.activeClipId == clip.id
    val showHandles = isSelected && !isLifted && !track.isLocked

    val baseLeftPx = (clip.startPositionMs / 1000f) * pps
    val effectiveLeftPx = startPadPx + (if (isLifted) {
        (dragController.originStartMs / 1000f) * pps + dragController.accumX
    } else {
        baseLeftPx
    }).coerceAtLeast(0f)

    val effectiveTopPx = if (isLifted) {
        (trackTopPx + dragController.accumY).coerceAtLeast(0f)
    } else {
        trackTopPx
    }

    val widthDp = with(density) { ((clip.timelineDurationMs / 1000f) * pps).coerceAtLeast(36f).toDp() }
    val accent = Color(track.accentColorArgb)

    val borderColor by animateColorAsState(
        targetValue = if (isSelected || isLifted) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.55f),
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected || isLifted) 2.2.dp else 1.dp,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )
    val clipCorner = 10.dp
    val liftScale by animateFloatAsState(
        targetValue = if (isLifted) 1.035f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )

    Box(
        modifier = Modifier
            .zIndex(if (isLifted) 25f else if (isSelected) 10f else 1f)
            .offset { IntOffset(effectiveLeftPx.roundToInt(), effectiveTopPx.roundToInt()) }
            .width(widthDp)
            .height(trackHeight)
            .graphicsLayer { scaleX = liftScale; scaleY = liftScale }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(clipCorner))
                .background(accent.copy(alpha = if (clip.kind == MediaKind.AUDIO) 0.30f else 0.26f))
                .border(borderWidth.coerceAtLeast(0.dp), borderColor, RoundedCornerShape(clipCorner))
                .pointerInput(clip.id) {
                    detectTapGestures { controller.selectClip(latestClip.id) }
                }
                .pointerInput(clip.id) {
                    detectDragGestures(
                        onDragStart = {
                            if (latestTrack.isLocked) return@detectDragGestures
                            controller.selectClip(latestClip.id)
                            controller.beginTransientEdit()
                            dragController.originStartMs = latestClip.startPositionMs
                            dragController.originTrackIndex = latestTrackIndex
                            dragController.targetTrackId = latestTrack.id
                            dragController.accumX = 0f
                            dragController.accumY = 0f
                            dragController.hoveredAudioTrackId = null
                            dragController.activeClipId = latestClip.id
                        },
                        onDragCancel = {
                            dragController.activeClipId = null
                            dragController.hoveredAudioTrackId = null
                            controller.clearSnapGuide()
                            controller.commitTransientEdit()
                        },
                        onDragEnd = {
                            if (dragController.activeClipId != latestClip.id) return@detectDragGestures
                            val desiredStartMs = (dragController.originStartMs + (dragController.accumX / latestPps * 1000f).toLong()).coerceAtLeast(0L)
                            val hoveredAudioId = dragController.hoveredAudioTrackId
                            val targetId = dragController.targetTrackId
                            dragController.activeClipId = null
                            dragController.hoveredAudioTrackId = null
                            controller.clearSnapGuide()
                            if (hoveredAudioId != null && latestClip.kind == MediaKind.VIDEO) {
                                controller.commitTransientEdit()
                                val targetAudio = latestAllTracks.firstOrNull { it.id == hoveredAudioId }
                                onRequestVideoToAudioDrop(
                                    PendingVideoToAudioDrop(
                                        clipId = latestClip.id,
                                        clipName = latestClip.displayName,
                                        targetAudioTrackId = hoveredAudioId,
                                        targetTrackName = targetAudio?.name ?: "Áudio",
                                        desiredStartMs = desiredStartMs
                                    )
                                )
                            } else {
                                controller.moveClip(latestClip.id, targetId, desiredStartMs, commitHistory = true)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (dragController.activeClipId != latestClip.id) return@detectDragGestures
                            change.consume()
                            dragController.accumX += dragAmount.x
                            dragController.accumY += dragAmount.y

                            val trackOffset = (dragController.accumY / trackStridePx).roundToInt()
                            val targetIdx = (dragController.originTrackIndex + trackOffset).coerceIn(0, latestAllTracks.lastIndex)
                            val hoveredTrack = latestAllTracks[targetIdx]

                            if (latestClip.kind == MediaKind.VIDEO && hoveredTrack.type == TrackType.AUDIO && !hoveredTrack.isLocked) {
                                dragController.hoveredAudioTrackId = hoveredTrack.id
                                dragController.targetTrackId = latestTrack.id
                            } else {
                                dragController.hoveredAudioTrackId = null
                                val compatible = hoveredTrack.type in TimelineEngine.compatibleTrackTypes(latestClip.kind) && !hoveredTrack.isLocked
                                if (compatible) {
                                    dragController.targetTrackId = hoveredTrack.id
                                }
                                val desiredStartMs = (dragController.originStartMs + (dragController.accumX / latestPps * 1000f).toLong()).coerceAtLeast(0L)
                                controller.moveClip(latestClip.id, dragController.targetTrackId, desiredStartMs, commitHistory = false)
                            }
                        }
                    )
                }
        ) {
            if (thumbnails.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val clipW = size.width.coerceAtLeast(1f)
                    val clipH = size.height.coerceAtLeast(1f)
                    val firstThumb = thumbnails.first()
                    val aspect = (firstThumb.width.toFloat() / firstThumb.height.toFloat().coerceAtLeast(1f)).coerceIn(0.6f, 2.2f)
                    val tileW = (clipH * aspect).coerceIn(56f, 160f)
                    val totalTiles = ((clipW / tileW).toInt() + 1).coerceAtLeast(1)
                    val viewLeft = (hScroll.value - effectiveLeftPx - tileW).coerceAtLeast(0f)
                    val viewW = hScroll.viewportSize.takeIf { it > 0 }?.toFloat() ?: 1600f
                    val viewRight = (hScroll.value + viewW - effectiveLeftPx + tileW).coerceAtMost(clipW)
                    val startTile = (viewLeft / tileW).toInt().coerceIn(0, totalTiles - 1)
                    val endTile = (viewRight / tileW).toInt().coerceIn(startTile, totalTiles - 1)
                    for (t in startTile..endTile) {
                        val thumbIdx = ((t.toFloat() / totalTiles.toFloat()) * thumbnails.size).toInt().coerceIn(0, thumbnails.lastIndex)
                        val bmp = thumbnails[thumbIdx]
                        val dx = (t * tileW).roundToInt()
                        val dw = (tileW + 1f).roundToInt().coerceAtLeast(1)
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(dx, 0),
                            dstSize = IntSize(dw, clipH.roundToInt().coerceAtLeast(1)),
                            alpha = 0.84f
                        )
                    }
                    drawRect(Color.Black.copy(alpha = 0.14f))
                }
            } else if (waveform != null && waveform.isNotEmpty() && clip.kind == MediaKind.AUDIO) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 5.dp)) {
                    val count = waveform.size
                    val clipW = size.width.coerceAtLeast(1f)
                    val centerY = size.height * 0.5f
                    val viewW = hScroll.viewportSize.takeIf { it > 0 }?.toFloat() ?: 1600f
                    val visLeft = (hScroll.value - effectiveLeftPx - 24f).coerceAtLeast(0f)
                    val visRight = (hScroll.value + viewW - effectiveLeftPx + 24f).coerceAtMost(clipW)
                    if (visRight > visLeft) {
                        drawLine(
                            color = accent.copy(alpha = 0.35f),
                            start = Offset(visLeft, centerY),
                            end = Offset(visRight, centerY),
                            strokeWidth = 1f
                        )
                        val barW = clipW / count.coerceAtLeast(1)
                        val step = (3.2f / barW.coerceAtLeast(0.1f)).toInt().coerceAtLeast(1)
                        val strokeW = (barW * step * 0.62f).coerceIn(1.6f, 3.2f)
                        val startIdx = (visLeft / barW).toInt().coerceIn(0, count - 1)
                        val endIdx = (visRight / barW).toInt().coerceIn(startIdx, count - 1)
                        var i = startIdx - (startIdx % step)
                        while (i <= endIdx) {
                            var peak = waveform[i]
                            if (step > 1) {
                                val subEnd = (i + step).coerceAtMost(count)
                                for (k in (i + 1) until subEnd) {
                                    if (waveform[k] > peak) peak = waveform[k]
                                }
                            }
                            val h = (peak * size.height * 0.86f).coerceAtLeast(3f)
                            val x = i * barW + (barW * step) * 0.5f
                            drawLine(
                                color = accent.copy(alpha = 0.92f),
                                start = Offset(x, centerY - h * 0.5f),
                                end = Offset(x, centerY + h * 0.5f),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            i += step
                        }
                    }
                }
            }

            if (clip.kind == MediaKind.AUDIO || clip.kind == MediaKind.VIDEO) {
                val cfg = clip.audioConfig
                if (cfg.fadeInMs > 0L || cfg.fadeOutMs > 0L || cfg.beatMarkersMs.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val durMs = clip.timelineDurationMs.coerceAtLeast(1L)
                        if (clip.kind == MediaKind.AUDIO && cfg.fadeInMs > 0L) {
                            val fadeW = (size.width * (cfg.fadeInMs.toFloat() / durMs)).coerceIn(4f, size.width)
                            val fillPath = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(fadeW, 0f)
                                for (s in 14 downTo 0) {
                                    val f = s / 14f
                                    lineTo(fadeW * f, size.height * (1f - cfg.fadeCurve.evaluate(f)))
                                }
                                close()
                            }
                            drawPath(fillPath, Color.Black.copy(alpha = 0.36f))
                            val linePath = Path().apply {
                                for (s in 0..14) {
                                    val f = s / 14f
                                    val gx = fadeW * f
                                    val gy = size.height * (1f - cfg.fadeCurve.evaluate(f))
                                    if (s == 0) moveTo(gx, gy) else lineTo(gx, gy)
                                }
                            }
                            drawPath(linePath, Color.White.copy(alpha = 0.88f), style = Stroke(width = 1.8.dp.toPx()))
                        }
                        if (clip.kind == MediaKind.AUDIO && cfg.fadeOutMs > 0L) {
                            val fadeW = (size.width * (cfg.fadeOutMs.toFloat() / durMs)).coerceIn(4f, size.width)
                            val startX = size.width - fadeW
                            val fillPath = Path().apply {
                                moveTo(startX, 0f)
                                lineTo(size.width, 0f)
                                lineTo(size.width, size.height)
                                for (s in 14 downTo 0) {
                                    val f = s / 14f
                                    lineTo(startX + fadeW * f, size.height * (1f - cfg.fadeCurve.evaluate(1f - f)))
                                }
                                close()
                            }
                            drawPath(fillPath, Color.Black.copy(alpha = 0.36f))
                            val linePath = Path().apply {
                                for (s in 0..14) {
                                    val f = s / 14f
                                    val gx = startX + fadeW * f
                                    val gy = size.height * (1f - cfg.fadeCurve.evaluate(1f - f))
                                    if (s == 0) moveTo(gx, gy) else lineTo(gx, gy)
                                }
                            }
                            drawPath(linePath, Color.White.copy(alpha = 0.88f), style = Stroke(width = 1.8.dp.toPx()))
                        }
                        if (cfg.beatMarkersMs.isNotEmpty()) {
                            val beatColor = Color(0xFFFFD54F)
                            val r = 3.5.dp.toPx()
                            val cy = size.height - 7.dp.toPx()
                            cfg.beatMarkersMs.forEach { beatMs ->
                                val bx = ((beatMs / 1000f) * pps).coerceIn(2f, size.width - 2f)
                                drawLine(beatColor.copy(alpha = 0.38f), Offset(bx, 0f), Offset(bx, size.height), 1.dp.toPx())
                                val diamond = Path().apply {
                                    moveTo(bx, cy - r)
                                    lineTo(bx + r, cy)
                                    lineTo(bx, cy + r)
                                    lineTo(bx - r, cy)
                                    close()
                                }
                                drawPath(diamond, beatColor)
                            }
                        }
                    }
                }
            }

            val clipWidthPx = ((clip.timelineDurationMs / 1000f) * pps).coerceAtLeast(36f)
            val basePadPx = with(density) { (if (showHandles) handleW + 5.dp else 6.dp).toPx() }
            val stickyOffsetPx = (hScroll.value - effectiveLeftPx + 8f).coerceIn(0f, (clipWidthPx - 160f).coerceAtLeast(0f))
            val stickyPadDp = with(density) { (basePadPx + stickyOffsetPx).toDp() }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = stickyPadDp, end = if (showHandles) handleW + 5.dp else 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.58f)) {
                    Text(
                        text = if (clip.kind == MediaKind.TEXT) {
                            clip.textConfig?.text?.replace('\n', ' ')?.ifBlank { clip.displayName } ?: clip.displayName
                        } else {
                            clip.displayName.substringBeforeLast('.')
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (clip.speed != 1f) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary) {
                        Text(
                            text = String.format(Locale.US, "%.2gx", clip.speed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                val hasAi = clip.audioConfig.voiceEnhanceEnabled || clip.imageConfig.enhanceEnabled
                if (hasAi) {
                    val aiLabel = if (clip.kind == MediaKind.IMAGE && clip.imageConfig.enhanceEnabled) "${clip.imageConfig.scaleFactor.label} IA" else "IA"
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(10.dp))
                            Text(aiLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }

        if (showHandles) {
            var leftRem by remember(clip.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(handleW + 1.5.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.id, pps) {
                        detectHorizontalDragGestures(
                            onDragStart = { leftRem = 0f; controller.beginTransientEdit() },
                            onDragEnd = { leftRem = 0f; controller.commitTransientEdit() },
                            onDragCancel = { leftRem = 0f; controller.commitTransientEdit() }
                        ) { change, drag ->
                            change.consume()
                            leftRem += drag
                            val stepMs = ((leftRem / latestPps) * 1000f).toLong()
                            if (stepMs != 0L) {
                                leftRem -= (stepMs / 1000f) * latestPps
                                controller.trimClipStart(latestClip.id, stepMs, commitHistory = false)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.width(3.dp).height(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary))
            }

            var rightRem by remember(clip.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(handleW + 1.5.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(clip.id, pps) {
                        detectHorizontalDragGestures(
                            onDragStart = { rightRem = 0f; controller.beginTransientEdit() },
                            onDragEnd = { rightRem = 0f; controller.commitTransientEdit() },
                            onDragCancel = { rightRem = 0f; controller.commitTransientEdit() }
                        ) { change, drag ->
                            change.consume()
                            rightRem += drag
                            val stepMs = ((rightRem / latestPps) * 1000f).toLong()
                            if (stepMs != 0L) {
                                rightRem -= (stepMs / 1000f) * latestPps
                                controller.trimClipEnd(latestClip.id, stepMs, commitHistory = false)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.width(3.dp).height(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary))
            }
        }

        if (clip.hasAnyKeyframes) {
            val kfTimes = remember(clip.keyframes) { clip.allKeyframeTimestampsMs() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val localPlayheadMs = playheadMsProvider() - clip.startPositionMs
                val trackY = size.height - 12.dp.toPx()
                val bodyW = size.width.coerceAtLeast(1f)
                fun xForMs(ms: Long): Float = ((ms / 1000f) * pps).coerceIn(4f, (bodyW - 4f).coerceAtLeast(4f))

                if (kfTimes.size >= 2) {
                    val startX = xForMs(kfTimes.first())
                    val endX = xForMs(kfTimes.last())
                    drawLine(Color(0xFF0A0D12).copy(alpha = 0.65f), Offset(startX, trackY), Offset(endX, trackY), 4.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFF00E5FF).copy(alpha = 0.90f), Offset(startX, trackY), Offset(endX, trackY), 1.8.dp.toPx(), StrokeCap.Round)
                }

                kfTimes.forEach { kfMs ->
                    val kx = xForMs(kfMs)
                    val isUnder = abs(localPlayheadMs - kfMs) <= 55L
                    val r = if (isUnder) 5.5.dp.toPx() else 4.5.dp.toPx()
                    if (isUnder) {
                        drawCircle(Color(0xFF00E5FF).copy(alpha = 0.34f), 9.5.dp.toPx(), Offset(kx, trackY))
                    }
                    val diamond = Path().apply {
                        moveTo(kx, trackY - r)
                        lineTo(kx + r, trackY)
                        lineTo(kx, trackY + r)
                        lineTo(kx - r, trackY)
                        close()
                    }
                    drawPath(diamond, Color(0xFF0B0E14), style = Stroke(width = 2.2.dp.toPx()))
                    drawPath(diamond, if (isUnder) Color(0xFF00E5FF) else Color(0xFFF5F8FF))
                }
            }
        }
    }
}

@Composable
private fun DesktopSplitScissorOverlay(
    event: DesktopSplitEffectEvent,
    centerX: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    accentColor: Color,
    sparkColor: Color,
    onFinished: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val progress = remember(event.id) { Animatable(0f) }

    LaunchedEffect(event.id) {
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 560
            MotionPreference.STANDARD -> 420
            MotionPreference.REDUCED -> 180
        }
        progress.animateTo(1f, tween(durationMillis = durationMs, easing = FastOutSlowInEasing))
        onFinished()
    }

    val p = progress.value
    val reduced = prefs.motionPreference == MotionPreference.REDUCED

    Canvas(modifier = Modifier.fillMaxSize()) {
        val topY = trackTopY
        val bottomY = trackTopY + trackHeightPx
        val midY = (topY + bottomY) * 0.5f

        val sliceProgress = ((p - 0.10f) / 0.50f).coerceIn(0f, 1f)
        val seamAlpha = if (p < 0.62f) (p / 0.14f).coerceIn(0f, 1f) else (1f - (p - 0.62f) / 0.38f).coerceIn(0f, 1f)
        val cutEndY = topY + trackHeightPx * sliceProgress

        if (seamAlpha > 0.01f && sliceProgress > 0.01f) {
            drawLine(Color.Black.copy(alpha = seamAlpha * 0.45f), Offset(centerX, topY - 2.dp.toPx()), Offset(centerX, cutEndY + 2.dp.toPx()), 9.dp.toPx(), StrokeCap.Round)
            drawLine(accentColor.copy(alpha = seamAlpha * 0.65f), Offset(centerX, topY - 2.dp.toPx()), Offset(centerX, cutEndY + 2.dp.toPx()), (6.dp.toPx() * seamAlpha) + 2.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White.copy(alpha = seamAlpha), Offset(centerX, topY), Offset(centerX, cutEndY), 2.4.dp.toPx(), StrokeCap.Round)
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

            drawCircle(Color.Black.copy(alpha = scissorAlpha * 0.32f), 22.dp.toPx() * popScale, Offset(centerX, pivotY))

            for (side in listOf(-1f, 1f)) {
                rotate(degrees = side * openAngleDeg, pivot = Offset(centerX, pivotY)) {
                    val bladePath = Path().apply {
                        moveTo(centerX, pivotY - 2.dp.toPx())
                        lineTo(centerX + side * bladeWidth, pivotY + bladeLen * 0.48f)
                        lineTo(centerX, pivotY + bladeLen)
                        lineTo(centerX - side * (bladeWidth * 0.35f), pivotY + bladeLen * 0.28f)
                        close()
                    }
                    drawPath(bladePath, shadowColor, style = Stroke(width = 2.6.dp.toPx()))
                    drawPath(bladePath, bladeFill)

                    drawLine(shadowColor, Offset(centerX, pivotY), Offset(centerX - side * 3.5.dp.toPx(), pivotY - handleLen), 4.5.dp.toPx(), StrokeCap.Round)
                    drawLine(bladeFill, Offset(centerX, pivotY), Offset(centerX - side * 3.5.dp.toPx(), pivotY - handleLen), 2.8.dp.toPx(), StrokeCap.Round)

                    val ringCenter = Offset(centerX - side * (6.5.dp.toPx() * popScale), pivotY - handleLen - (4.5.dp.toPx() * popScale))
                    drawCircle(shadowColor, ringRadius, ringCenter, style = Stroke(width = 4.6.dp.toPx()))
                    drawCircle(accentStroke, ringRadius, ringCenter, style = Stroke(width = 2.8.dp.toPx()))
                }
            }

            drawCircle(shadowColor, 4.4.dp.toPx() * popScale, Offset(centerX, pivotY))
            drawCircle(accentStroke, 3.2.dp.toPx() * popScale, Offset(centerX, pivotY))
            drawCircle(bladeFill, 1.4.dp.toPx() * popScale, Offset(centerX, pivotY))
        }

        if (p in 0.36f..0.96f) {
            val burstT = ((p - 0.36f) / 0.60f).coerceIn(0f, 1f)
            val sparkAlpha = (1f - burstT) * (1f - burstT)
            val angles = floatArrayOf(-155f, -120f, -60f, -25f, 25f, 155f)
            for (i in angles.indices) {
                val rad = Math.toRadians(angles[i].toDouble())
                val innerR = 8.dp.toPx() + 26.dp.toPx() * burstT
                val outerR = innerR + 10.dp.toPx() * (1f - burstT * 0.6f)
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
private fun DesktopDeleteDissolveOverlay(
    event: DesktopDeleteEffectEvent,
    clipLeftX: Float,
    clipWidthPx: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    errorColor: Color,
    onFinished: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val progress = remember(event.id) { Animatable(0f) }
    val trackAccent = Color(event.accentColorArgb)

    LaunchedEffect(event.id) {
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 420
            MotionPreference.STANDARD -> 300
            MotionPreference.REDUCED -> 150
        }
        progress.animateTo(1f, tween(durationMillis = durationMs, easing = FastOutSlowInEasing))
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
            val corner = CornerRadius(14.dp.toPx() * shrink, 14.dp.toPx() * shrink)
            drawRoundRect(errorColor.copy(alpha = boxAlpha * 0.34f), topLeft, Size(drawW, drawH), corner)
            drawRoundRect(errorColor.copy(alpha = boxAlpha * 0.85f), topLeft, Size(drawW, drawH), corner, style = Stroke(width = 2.2.dp.toPx()))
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
            drawCircle(col.copy(alpha = (fade * 0.9f).coerceIn(0f, 1f)), radius.coerceAtLeast(0.5f), Offset(seedX + driftX, seedY + driftY))
        }
    }
}

@Composable
private fun DesktopAudioMorphOverlay(
    event: DesktopAudioMorphEffectEvent,
    clipLeftX: Float,
    clipWidthPx: Float,
    trackTopY: Float,
    trackHeightPx: Float,
    onFinished: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val progress = remember(event.id) { Animatable(0f) }
    val fromColor = Color(event.fromColorArgb)
    val toColor = Color(event.toColorArgb)

    LaunchedEffect(event.id) {
        val durationMs = when (prefs.motionPreference) {
            MotionPreference.EXPRESSIVE -> 640
            MotionPreference.STANDARD -> 460
            MotionPreference.REDUCED -> 180
        }
        progress.animateTo(1f, tween(durationMillis = durationMs, easing = FastOutSlowInEasing))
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
            val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            drawRoundRect(blendColor.copy(alpha = envelopeAlpha * 0.34f), Offset(visibleLeft, trackTopY), Size(visibleW, trackHeightPx), cr)
            drawRoundRect(blendColor.copy(alpha = envelopeAlpha * 0.92f), Offset(visibleLeft, trackTopY), Size(visibleW, trackHeightPx), cr, style = Stroke(width = 2.4.dp.toPx()))
        }

        if (reduced) return@Canvas

        val sweepFraction = (p / 0.76f).coerceIn(0f, 1f)
        val sweepX = visibleLeft + visibleW * sweepFraction
        val sweepAlpha = if (p < 0.74f) 1f else (1f - (p - 0.74f) / 0.26f).coerceIn(0f, 1f)

        val barCount = (visibleW / 7.dp.toPx()).toInt().coerceIn(10, 48)
        val barSpacing = visibleW / barCount
        for (i in 0 until barCount) {
            val bx = visibleLeft + barSpacing * (i + 0.5f)
            val barPosFrac = i.toFloat() / barCount
            val localP = ((sweepFraction - barPosFrac * 0.75f) / 0.32f).coerceIn(0f, 1f)
            if (localP <= 0.01f) continue
            val overshoot = if (localP < 0.65f) (localP / 0.65f) * 1.24f else 1.24f - 0.24f * ((localP - 0.65f) / 0.35f)
            val waveShape = 0.25f + 0.62f * abs(sin((i * 0.68f + p * 5.2f).toDouble())).toFloat()
            val barH = trackHeightPx * 0.76f * waveShape * overshoot
            val barCol = lerp(fromColor, toColor, localP)
            drawLine(barCol.copy(alpha = envelopeAlpha * 0.95f), Offset(bx, cy - barH * 0.5f), Offset(bx, cy + barH * 0.5f), (barSpacing * 0.48f).coerceIn(2.dp.toPx(), 4.dp.toPx()), StrokeCap.Round)
        }

        if (sweepAlpha > 0.01f && p < 0.85f) {
            drawLine(toColor.copy(alpha = sweepAlpha * 0.45f), Offset(sweepX, trackTopY - 2.dp.toPx()), Offset(sweepX, trackTopY + trackHeightPx + 2.dp.toPx()), 10.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White.copy(alpha = sweepAlpha), Offset(sweepX, trackTopY + 2.dp.toPx()), Offset(sweepX, trackTopY + trackHeightPx - 2.dp.toPx()), 2.6.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun TimeRulerBar(
    totalMs: Long,
    pps: Float,
    startPadPx: Float,
    widthDp: Dp,
    hScroll: androidx.compose.foundation.ScrollState,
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
    val viewW = hScroll.viewportSize.takeIf { it > 0 }?.toFloat() ?: 1600f
    val visStartSec = (((hScroll.value - startPadPx - 120f) / pps).toInt().coerceAtLeast(0) / stepSec) * stepSec
    val visEndSec = ((((hScroll.value + viewW - startPadPx + 120f) / pps).toInt() + stepSec).coerceAtMost(totalSecs))

    Box(
        modifier = Modifier
            .width(widthDp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(pps, startPadPx) {
                detectTapGestures { offset ->
                    val ms = (((offset.x - startPadPx) / pps) * 1000f).toLong().coerceAtLeast(0L)
                    onSeekMs(ms)
                }
            }
            .pointerInput(pps, startPadPx) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val ms = (((change.position.x - startPadPx) / pps) * 1000f).toLong().coerceAtLeast(0L)
                    onSeekMs(ms)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (s in visStartSec..visEndSec step stepSec) {
                val x = startPadPx + s * pps
                drawLine(tickColor, Offset(x, size.height * 0.45f), Offset(x, size.height), 1.2f)
                val halfX = startPadPx + (s + stepSec * 0.5f) * pps
                if (halfX < size.width) {
                    drawLine(tickColor.copy(alpha = 0.45f), Offset(halfX, size.height * 0.72f), Offset(halfX, size.height), 1f)
                }
            }
        }
        for (s in visStartSec..visEndSec step stepSec) {
            val xPx = (startPadPx + s * pps).roundToInt()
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
    isDropHighlighted: Boolean,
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
    val bg by animateColorAsState(
        targetValue = if (isDropHighlighted) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = DesktopMotion.effectsSpring(LocalDesktopPreferences.current.motionPreference)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(bg)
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
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val clipCountLabel = when (track.clips.size) {
                0 -> "Vazia"
                1 -> "1 clipe"
                else -> "${track.clips.size} clipes"
            }
            Text(
                text = clipCountLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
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
        targetValue = if (pressed && enabled) 0.94f else 1f,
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

@Composable
private fun TrackAddMenuItem(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        onClick = onClick
    )
}
