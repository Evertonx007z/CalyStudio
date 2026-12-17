package com.caly.studio.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.model.VideoScaleMode
import com.caly.studio.desktop.engine.DesktopExportEngine
import com.caly.studio.desktop.engine.DesktopTextRenderer
import com.caly.studio.desktop.state.DesktopInspectorTab
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun DesktopPreviewMonitor(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    modifier: Modifier = Modifier
) {
    val project = state.activeProject ?: return
    val prefs = LocalDesktopPreferences.current
    var showRatioMenu by remember { mutableStateOf(false) }
    var snapCenterX by remember { mutableStateOf(false) }
    var snapCenterY by remember { mutableStateOf(false) }
    var activeHudLabel by remember { mutableStateOf<String?>(null) }
    var activeHandleMode by remember { mutableStateOf(0) }
    var dragStartScale by remember { mutableFloatStateOf(1f) }
    var dragStartDist by remember { mutableFloatStateOf(1f) }
    var dragStartAngle by remember { mutableFloatStateOf(0f) }
    var dragStartRot by remember { mutableFloatStateOf(0f) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    val latestState by rememberUpdatedState(state)

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF08090D))
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val padPx = with(density) { 40.dp.toPx() }
                val vpW = constraints.maxWidth.toFloat().coerceAtLeast(64f)
                val vpH = constraints.maxHeight.toFloat().coerceAtLeast(64f)
                val availW = (vpW - padPx * 2f).coerceAtLeast(64f)
                val availH = (vpH - padPx * 2f).coerceAtLeast(64f)
                val targetRatio = project.aspectRatio.ratio
                val baseW: Float
                val baseH: Float
                if (availW / availH > targetRatio) {
                    baseH = availH
                    baseW = baseH * targetRatio
                } else {
                    baseW = availW
                    baseH = baseW / targetRatio
                }

                val zoom = state.previewZoom.coerceIn(0.4f, 2.5f)
                val effW = baseW * zoom
                val effH = baseH * zoom
                val stageLeft = (vpW - effW) * 0.5f
                val stageTop = (vpH - effH) * 0.5f
                val stageWDp = with(density) { baseW.toDp() }
                val stageHDp = with(density) { baseH.toDp() }
                val primaryColor = MaterialTheme.colorScheme.primary

                val visualTracks = remember(project.tracks) {
                    project.tracks
                        .filter { it.isVisible && (it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY || it.type == TrackType.TEXT) }
                        .sortedBy {
                            when (it.type) {
                                TrackType.VIDEO -> 0
                                TrackType.OVERLAY -> 1
                                TrackType.TEXT -> 2
                                else -> 3
                            }
                        }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(baseW, baseH, stageLeft, stageTop, zoom) {
                            detectDragGestures(
                                onDragStart = { rawStart ->
                                    val startPos = Offset((rawStart.x - stageLeft) / zoom, (rawStart.y - stageTop) / zoom)
                                    val st = latestState
                                    val sel = st.selectedClip
                                    if (sel == null || sel.kind == MediaKind.AUDIO) {
                                        activeHandleMode = 0
                                        return@detectDragGestures
                                    }
                                    controller.beginTransientEdit()
                                    val ph = controller.livePlayheadMs.value
                                    val localMs = (ph - sel.startPositionMs).coerceIn(0L, sel.timelineDurationMs)
                                    val tr = sel.evaluateTransformAt(localMs)
                                    val cx = baseW * (0.5f + tr.translationX)
                                    val cy = baseH * (0.5f + tr.translationY)
                                    val boxHalfW: Float
                                    val boxHalfH: Float
                                    if (sel.kind == MediaKind.TEXT && sel.textConfig != null) {
                                        val b = DesktopTextRenderer.measureTextBounds(sel.textConfig!!, baseW, baseH)
                                        boxHalfW = b.boxWidthPx * tr.scale * 0.5f
                                        boxHalfH = b.boxHeightPx * tr.scale * 0.5f
                                    } else {
                                        val fr = controller.liveVisualFrames.value[sel.id]
                                        val iw = (fr?.width ?: sel.width).toFloat().coerceAtLeast(1f)
                                        val ih = (fr?.height ?: sel.height).toFloat().coerceAtLeast(1f)
                                        val fit = if (tr.scaleMode == VideoScaleMode.FILL) max(baseW / iw, baseH / ih) else min(baseW / iw, baseH / ih)
                                        boxHalfW = iw * fit * tr.scale * 0.5f
                                        boxHalfH = ih * fit * tr.scale * 0.5f
                                    }
                                    val rad = -Math.toRadians(tr.rotationDegrees.toDouble())
                                    val dx = startPos.x - cx
                                    val dy = startPos.y - cy
                                    val rx = (dx * kotlin.math.cos(rad) - dy * kotlin.math.sin(rad)).toFloat()
                                    val ry = (dx * kotlin.math.sin(rad) + dy * kotlin.math.cos(rad)).toFloat()

                                    val knobOffset = 26f / zoom
                                    val hitTol = 22f / zoom
                                    val rotKnobDist = kotlin.math.hypot(rx.toDouble(), (ry + boxHalfH + knobOffset).toDouble()).toFloat()
                                    val corners = listOf(
                                        Offset(-boxHalfW, -boxHalfH),
                                        Offset(boxHalfW, -boxHalfH),
                                        Offset(-boxHalfW, boxHalfH),
                                        Offset(boxHalfW, boxHalfH)
                                    )
                                    val nearCorner = corners.any { kotlin.math.hypot((rx - it.x).toDouble(), (ry - it.y).toDouble()) <= hitTol }
                                    activeHandleMode = when {
                                        rotKnobDist <= hitTol -> 3
                                        nearCorner -> 2
                                        else -> 1
                                    }
                                    dragStartScale = tr.scale
                                    dragStartDist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(12f)
                                    dragStartAngle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                    dragStartRot = tr.rotationDegrees
                                    dragAccumX = startPos.x
                                    dragAccumY = startPos.y
                                },
                                onDragEnd = {
                                    snapCenterX = false
                                    snapCenterY = false
                                    activeHudLabel = null
                                    activeHandleMode = 0
                                    controller.commitTransientEdit()
                                },
                                onDragCancel = {
                                    snapCenterX = false
                                    snapCenterY = false
                                    activeHudLabel = null
                                    activeHandleMode = 0
                                    controller.commitTransientEdit()
                                }
                            ) { change, rawDrag ->
                                change.consume()
                                val dragAmount = Offset(rawDrag.x / zoom, rawDrag.y / zoom)
                                val st = latestState
                                val sel = st.selectedClip ?: return@detectDragGestures
                                if (sel.kind == MediaKind.AUDIO || activeHandleMode == 0) return@detectDragGestures
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                                val ph = controller.livePlayheadMs.value
                                val localMs = (ph - sel.startPositionMs).coerceIn(0L, sel.timelineDurationMs)
                                val curTr = sel.evaluateTransformAt(localMs)
                                val cx = baseW * (0.5f + curTr.translationX)
                                val cy = baseH * (0.5f + curTr.translationY)

                                when (activeHandleMode) {
                                    1 -> {
                                        val dxNorm = dragAmount.x / baseW.coerceAtLeast(1f)
                                        val dyNorm = dragAmount.y / baseH.coerceAtLeast(1f)
                                        controller.updateSelectedClipTransform(recordHistory = false) { tr ->
                                            var nx = (tr.translationX + dxNorm).coerceIn(-1.4f, 1.4f)
                                            var ny = (tr.translationY + dyNorm).coerceIn(-1.4f, 1.4f)
                                            if (abs(nx) < 0.015f) {
                                                nx = 0f
                                                snapCenterX = true
                                            } else snapCenterX = false
                                            if (abs(ny) < 0.015f) {
                                                ny = 0f
                                                snapCenterY = true
                                            } else snapCenterY = false
                                            activeHudLabel = "X ${(nx * 100).roundToInt()}%  Y ${(ny * 100).roundToInt()}%"
                                            tr.copy(translationX = nx, translationY = ny)
                                        }
                                    }
                                    2 -> {
                                        val curDist = kotlin.math.hypot((dragAccumX - cx).toDouble(), (dragAccumY - cy).toDouble()).toFloat()
                                        val nextScale = (dragStartScale * (curDist / dragStartDist)).coerceIn(0.15f, 3.5f)
                                        activeHudLabel = "${(nextScale * 100).roundToInt()}%"
                                        controller.updateSelectedClipTransform(recordHistory = false) { tr ->
                                            tr.copy(scale = nextScale)
                                        }
                                    }
                                    3 -> {
                                        val curAngle = Math.toDegrees(kotlin.math.atan2((dragAccumY - cy).toDouble(), (dragAccumX - cx).toDouble())).toFloat()
                                        var nextRot = dragStartRot + (curAngle - dragStartAngle)
                                        while (nextRot > 180f) nextRot -= 360f
                                        while (nextRot < -180f) nextRot += 360f
                                        val snapTargets = listOf(-180f, -90f, 0f, 90f, 180f)
                                        for (t in snapTargets) {
                                            if (abs(nextRot - t) < 3.5f) {
                                                nextRot = t
                                                break
                                            }
                                        }
                                        activeHudLabel = "${nextRot.roundToInt()}°"
                                        controller.updateSelectedClipTransform(recordHistory = false) { tr ->
                                            tr.copy(rotationDegrees = nextRot)
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(baseW, baseH, stageLeft, stageTop, zoom) {
                            detectTapGestures(
                                onTap = { rawTap ->
                                    val tapPos = Offset((rawTap.x - stageLeft) / zoom, (rawTap.y - stageTop) / zoom)
                                    val st = latestState
                                    val proj = st.activeProject ?: return@detectTapGestures
                                    val tMs = controller.livePlayheadMs.value
                                    val orderedTopDown = proj.tracks
                                        .filter { it.isVisible && (it.type == TrackType.TEXT || it.type == TrackType.OVERLAY || it.type == TrackType.VIDEO) }
                                        .sortedByDescending {
                                            when (it.type) {
                                                TrackType.TEXT -> 2
                                                TrackType.OVERLAY -> 1
                                                TrackType.VIDEO -> 0
                                                else -> -1
                                            }
                                        }
                                    var pickedId: String? = null
                                    for (tr in orderedTopDown) {
                                        val c = tr.clips.firstOrNull {
                                            tMs in it.startPositionMs until it.endPositionMs ||
                                                (!st.isPlaying && tMs > 0L && tMs == it.endPositionMs)
                                        } ?: continue
                                        val lMs = (tMs - c.startPositionMs).coerceIn(0L, c.timelineDurationMs)
                                        val tf = c.evaluateTransformAt(lMs)
                                        val cx = baseW * (0.5f + tf.translationX)
                                        val cy = baseH * (0.5f + tf.translationY)
                                        val hw: Float
                                        val hh: Float
                                        if (c.kind == MediaKind.TEXT && c.textConfig != null) {
                                            val b = DesktopTextRenderer.measureTextBounds(c.textConfig!!, baseW, baseH)
                                            hw = b.boxWidthPx * tf.scale * 0.5f + 12f
                                            hh = b.boxHeightPx * tf.scale * 0.5f + 12f
                                        } else {
                                            val fr = controller.liveVisualFrames.value[c.id]
                                            val iw = (fr?.width ?: c.width).toFloat().coerceAtLeast(1f)
                                            val ih = (fr?.height ?: c.height).toFloat().coerceAtLeast(1f)
                                            val fit = if (tf.scaleMode == VideoScaleMode.FILL) max(baseW / iw, baseH / ih) else min(baseW / iw, baseH / ih)
                                            hw = iw * fit * tf.scale * 0.5f
                                            hh = ih * fit * tf.scale * 0.5f
                                        }
                                        val rad = -Math.toRadians(tf.rotationDegrees.toDouble())
                                        val dx = tapPos.x - cx
                                        val dy = tapPos.y - cy
                                        val rx = (dx * kotlin.math.cos(rad) - dy * kotlin.math.sin(rad)).toFloat()
                                        val ry = (dx * kotlin.math.sin(rad) + dy * kotlin.math.cos(rad)).toFloat()
                                        if (abs(rx) <= hw && abs(ry) <= hh) {
                                            pickedId = c.id
                                            break
                                        }
                                    }
                                    if (pickedId != null) {
                                        controller.selectClip(pickedId)
                                    }
                                },
                                onDoubleTap = {
                                    if (latestState.selectedClip?.kind == MediaKind.TEXT) {
                                        controller.setInspectorTab(DesktopInspectorTab.TEXT)
                                    } else if (latestState.selectedClip != null) {
                                        controller.updateSelectedClipTransform(recordHistory = true) {
                                            com.caly.studio.core.model.ClipTransform(scaleMode = it.scaleMode)
                                        }
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(stageWDp, stageHDp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                    ) {
                        PreviewStageCanvas(
                            visualTracks = visualTracks,
                            isPlaying = state.isPlaying,
                            showSafeGuides = state.showSafeGuides,
                            snapCenterX = snapCenterX,
                            snapCenterY = snapCenterY,
                            primaryColor = primaryColor,
                            controller = controller
                        )

                        if (project.clipCount == 0) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Arraste seus vídeos, fotos ou áudios aqui",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "ou clique em Importar Mídia à esquerda",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.42f)
                                )
                            }
                        }
                    }

                    PreviewSelectionOverlay(
                        visualTracks = visualTracks,
                        selectedClipId = state.selectedClipId,
                        isPlaying = state.isPlaying,
                        stageLeft = stageLeft,
                        stageTop = stageTop,
                        baseW = baseW,
                        baseH = baseH,
                        zoom = zoom,
                        controller = controller
                    )

                    activeHudLabel?.let { hud ->
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC0D0A18),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = hud,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PreviewTimecodeDisplay(
                        totalDurationMs = project.totalDurationMs,
                        controller = controller
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { controller.seekTo(0L) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Início", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { controller.stepFrames(-1) }, modifier = Modifier.size(34.dp)) {
                            Text("-1f", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        val playInteraction = remember { MutableInteractionSource() }
                        val playPressed by playInteraction.collectIsPressedAsState()
                        val playHovered by playInteraction.collectIsHoveredAsState()
                        val playCorner by animateDpAsState(
                            targetValue = if (state.isPlaying) 12.dp else 22.dp,
                            animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
                        )
                        val playScale by animateFloatAsState(
                            targetValue = if (playPressed) 0.9f else if (playHovered) 1.07f else 1f,
                            animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
                        )
                        Surface(
                            shape = RoundedCornerShape(playCorner),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer { scaleX = playScale; scaleY = playScale }
                                .clip(RoundedCornerShape(playCorner))
                                .hoverable(playInteraction)
                                .clickable(interactionSource = playInteraction, indication = null) { controller.togglePlayback() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AnimatedContent(
                                    targetState = state.isPlaying,
                                    transitionSpec = { (fadeIn(tween(120)) + scaleIn(tween(150))) togetherWith fadeOut(tween(100)) }
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playing) "Pausar" else "Reproduzir",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = { controller.stepFrames(1) }, modifier = Modifier.size(34.dp)) {
                            Text("+1f", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { controller.seekTo(project.totalDurationMs) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Fim", modifier = Modifier.size(20.dp))
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box {
                            DesktopMorphingPill(
                                checked = showRatioMenu,
                                icon = Icons.Rounded.AspectRatio,
                                label = project.aspectRatio.label,
                                onCheckedChange = { showRatioMenu = true }
                            )
                            DropdownMenu(expanded = showRatioMenu, onDismissRequest = { showRatioMenu = false }) {
                                AspectRatio.entries.forEach { ratio ->
                                    DropdownMenuItem(
                                        text = { Text(ratio.label) },
                                        onClick = {
                                            controller.setAspectRatio(ratio)
                                            showRatioMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        DesktopMorphingPill(
                            checked = state.showSafeGuides,
                            icon = Icons.Rounded.GridOn,
                            label = null,
                            onCheckedChange = { controller.toggleSafeGuides() }
                        )

                        IconButton(onClick = { controller.setPreviewZoom(state.previewZoom - 0.15f) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Reduzir", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${(state.previewZoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(34.dp)
                        )
                        IconButton(onClick = { controller.setPreviewZoom(state.previewZoom + 0.15f) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Ampliar", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewTimecodeDisplay(
    totalDurationMs: Long,
    controller: DesktopStudioController
) {
    val liveMs by controller.livePlayheadMs.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = formatTimecodeMs(liveMs),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "/ ${formatTimecodeMs(totalDurationMs)}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PreviewStageCanvas(
    visualTracks: List<com.caly.studio.core.model.Track>,
    isPlaying: Boolean,
    showSafeGuides: Boolean,
    snapCenterX: Boolean,
    snapCenterY: Boolean,
    primaryColor: Color,
    controller: DesktopStudioController
) {
    val livePreview by controller.livePreview.collectAsState()
    val timeMs = livePreview.playheadMs
    val liveFrames = livePreview.frames
    val allowEnd = !isPlaying

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cw = size.width
        val ch = size.height
        drawIntoCanvas { composeCanvas ->
            val skCanvas = composeCanvas.skiaCanvas
            val layerPaint = Paint().apply { isAntiAlias = true }

            for (track in visualTracks) {
                val clip = track.clips.firstOrNull {
                    timeMs in it.startPositionMs until it.endPositionMs ||
                        (allowEnd && timeMs > 0L && timeMs == it.endPositionMs)
                } ?: continue
                val localMs = (timeMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)

                if (clip.kind == MediaKind.TEXT) {
                    DesktopTextRenderer.drawTextClip(
                        canvas = skCanvas,
                        clip = clip,
                        localMs = localMs,
                        canvasWidth = cw,
                        canvasHeight = ch
                    )
                } else {
                    val skImg = liveFrames[clip.id] ?: continue
                    val transform = clip.evaluateTransformAt(localMs)
                    if (transform.opacity <= 0.005f) continue
                    val grade = clip.evaluateColorGradeAt(localMs)
                    val cf = DesktopExportEngine.buildColorGradeFilter(grade)

                    val iw = skImg.width.toFloat().coerceAtLeast(1f)
                    val ih = skImg.height.toFloat().coerceAtLeast(1f)
                    val fitScale = if (transform.scaleMode == VideoScaleMode.FILL) {
                        max(cw / iw, ch / ih)
                    } else {
                        min(cw / iw, ch / ih)
                    }
                    val dw = iw * fitScale
                    val dh = ih * fitScale
                    val cx = cw * (0.5f + transform.translationX)
                    val cy = ch * (0.5f + transform.translationY)

                    layerPaint.alpha = (transform.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
                    layerPaint.colorFilter = cf
                    val dstRect = Rect.makeLTRB(-dw * 0.5f, -dh * 0.5f, dw * 0.5f, dh * 0.5f)

                    skCanvas.save()
                    skCanvas.translate(cx, cy)
                    skCanvas.rotate(transform.rotationDegrees)
                    skCanvas.scale(transform.scale, transform.scale)
                    skCanvas.drawImageRect(
                        image = skImg,
                        src = Rect.makeWH(iw, ih),
                        dst = dstRect,
                        paint = layerPaint
                    )
                    DesktopExportEngine.drawClipVignette(skCanvas, dstRect, grade.vignette, transform.opacity)
                    skCanvas.restore()

                    layerPaint.colorFilter = null
                    cf?.close()
                }
            }
            layerPaint.close()
        }

        if (showSafeGuides) {
            val guideColor = Color.White.copy(alpha = 0.25f)
            drawLine(guideColor, Offset(cw / 3f, 0f), Offset(cw / 3f, ch), 1f)
            drawLine(guideColor, Offset(cw * 2f / 3f, 0f), Offset(cw * 2f / 3f, ch), 1f)
            drawLine(guideColor, Offset(0f, ch / 3f), Offset(cw, ch / 3f), 1f)
            drawLine(guideColor, Offset(0f, ch * 2f / 3f), Offset(cw, ch * 2f / 3f), 1f)
        }
        if (snapCenterX) drawLine(primaryColor, Offset(cw * 0.5f, 0f), Offset(cw * 0.5f, ch), 1.5f)
        if (snapCenterY) drawLine(primaryColor, Offset(0f, ch * 0.5f), Offset(cw, ch * 0.5f), 1.5f)
    }
}

@Composable
private fun PreviewSelectionOverlay(
    visualTracks: List<com.caly.studio.core.model.Track>,
    selectedClipId: String?,
    isPlaying: Boolean,
    stageLeft: Float,
    stageTop: Float,
    baseW: Float,
    baseH: Float,
    zoom: Float,
    controller: DesktopStudioController
) {
    if (isPlaying || selectedClipId == null) return
    val livePreview by controller.livePreview.collectAsState()
    val timeMs = livePreview.playheadMs
    val liveFrames = livePreview.frames
    val primaryGizmoColor = MaterialTheme.colorScheme.primary
    val primaryGizmoArgb = ((primaryGizmoColor.alpha * 255f).roundToInt() shl 24) or
        ((primaryGizmoColor.red * 255f).roundToInt() shl 16) or
        ((primaryGizmoColor.green * 255f).roundToInt() shl 8) or
        (primaryGizmoColor.blue * 255f).roundToInt()

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawIntoCanvas { composeCanvas ->
            val skCanvas = composeCanvas.skiaCanvas
            for (track in visualTracks) {
                val clip = track.clips.firstOrNull {
                    it.id == selectedClipId && (
                        timeMs in it.startPositionMs until it.endPositionMs ||
                            (timeMs > 0L && timeMs == it.endPositionMs)
                        )
                } ?: continue
                val localMs = (timeMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                val tr = clip.evaluateTransformAt(localMs)
                val cx = stageLeft + baseW * (0.5f + tr.translationX) * zoom
                val cy = stageTop + baseH * (0.5f + tr.translationY) * zoom
                val bw: Float
                val bh: Float
                val gizmoColor: Int
                if (clip.kind == MediaKind.TEXT && clip.textConfig != null) {
                    val b = DesktopTextRenderer.measureTextBounds(clip.textConfig!!, baseW, baseH)
                    bw = b.boxWidthPx * tr.scale * zoom
                    bh = b.boxHeightPx * tr.scale * zoom
                    gizmoColor = primaryGizmoArgb
                } else {
                    val skImg = liveFrames[clip.id]
                    val iw = (skImg?.width ?: clip.width).toFloat().coerceAtLeast(1f)
                    val ih = (skImg?.height ?: clip.height).toFloat().coerceAtLeast(1f)
                    val fitScale = if (tr.scaleMode == VideoScaleMode.FILL) {
                        max(baseW / iw, baseH / ih)
                    } else {
                        min(baseW / iw, baseH / ih)
                    }
                    bw = iw * fitScale * tr.scale * zoom
                    bh = ih * fitScale * tr.scale * zoom
                    gizmoColor = if (track.type == TrackType.OVERLAY) 0xFF00E5FF.toInt() else primaryGizmoArgb
                }
                drawSelectionGizmo(
                    skCanvas = skCanvas,
                    cx = cx,
                    cy = cy,
                    bw = bw,
                    bh = bh,
                    rotationDeg = tr.rotationDegrees,
                    accentArgb = gizmoColor
                )
            }
        }
    }
}

private fun drawSelectionGizmo(
    skCanvas: org.jetbrains.skia.Canvas,
    cx: Float,
    cy: Float,
    bw: Float,
    bh: Float,
    rotationDeg: Float,
    accentArgb: Int
) {
    val hw = (bw * 0.5f).coerceAtLeast(12f)
    val hh = (bh * 0.5f).coerceAtLeast(12f)
    val shadowPaint = Paint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeWidth = 3.8f
        color = 0x99000000.toInt()
    }
    val borderPaint = Paint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeWidth = 1.8f
        color = accentArgb
    }
    val handleFill = Paint().apply {
        isAntiAlias = true
        color = 0xFFFFFFFF.toInt()
    }
    val handleStroke = Paint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeWidth = 1.8f
        color = 0xCC0B0B0E.toInt()
    }
    skCanvas.save()
    skCanvas.translate(cx, cy)
    skCanvas.rotate(rotationDeg)
    skCanvas.drawRect(Rect.makeLTRB(-hw, -hh, hw, hh), shadowPaint)
    skCanvas.drawRect(Rect.makeLTRB(-hw, -hh, hw, hh), borderPaint)
    val corners = arrayOf(
        -hw to -hh,
        hw to -hh,
        -hw to hh,
        hw to hh
    )
    for ((x, y) in corners) {
        skCanvas.drawCircle(x, y, 5.5f, handleFill)
        skCanvas.drawCircle(x, y, 5.5f, handleStroke)
    }
    val knobY = -hh - 26f
    skCanvas.drawLine(0f, -hh, 0f, knobY + 6f, shadowPaint)
    skCanvas.drawLine(0f, -hh, 0f, knobY + 6f, borderPaint)
    skCanvas.drawCircle(0f, knobY, 6.5f, handleFill)
    skCanvas.drawCircle(0f, knobY, 6.5f, handleStroke)
    skCanvas.restore()
    shadowPaint.close()
    borderPaint.close()
    handleFill.close()
    handleStroke.close()
}
