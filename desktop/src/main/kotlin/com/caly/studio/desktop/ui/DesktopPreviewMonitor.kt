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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
                    .clipToBounds()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val availW = constraints.maxWidth.toFloat().coerceAtLeast(64f)
                val availH = constraints.maxHeight.toFloat().coerceAtLeast(64f)
                val targetRatio = project.aspectRatio.ratio
                val fittedW: Float
                val fittedH: Float
                if (availW / availH > targetRatio) {
                    fittedH = availH * state.previewZoom.coerceIn(0.4f, 1.8f)
                    fittedW = fittedH * targetRatio
                } else {
                    fittedW = availW * state.previewZoom.coerceIn(0.4f, 1.8f)
                    fittedH = fittedW / targetRatio
                }

                val stageW = fittedW.coerceAtMost(availW)
                val stageH = fittedH.coerceAtMost(availH)

                val density = LocalDensity.current
                val stageWDp = with(density) { stageW.toDp() }
                val stageHDp = with(density) { stageH.toDp() }
                val primaryColor = MaterialTheme.colorScheme.primary

                Box(
                    modifier = Modifier
                        .size(stageWDp, stageHDp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .pointerInput(state.selectedClipId, stageW, stageH) {
                            detectDragGestures(
                                onDragEnd = { snapCenterX = false; snapCenterY = false },
                                onDragCancel = { snapCenterX = false; snapCenterY = false }
                            ) { change, dragAmount ->
                                change.consume()
                                val sel = state.selectedClip ?: return@detectDragGestures
                                if (sel.kind == MediaKind.AUDIO) return@detectDragGestures
                                val dxNorm = dragAmount.x / stageW.coerceAtLeast(1f)
                                val dyNorm = dragAmount.y / stageH.coerceAtLeast(1f)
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
                                    tr.copy(translationX = nx, translationY = ny)
                                }
                            }
                        }
                        .pointerInput(state.selectedClipId) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (state.selectedClip?.kind == MediaKind.TEXT) {
                                        controller.setInspectorTab(DesktopInspectorTab.TEXT)
                                    }
                                }
                            )
                        }
                ) {
                    val timeMs = state.playheadMs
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

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cw = size.width
                        val ch = size.height
                        drawIntoCanvas { composeCanvas ->
                            val skCanvas = composeCanvas.skiaCanvas
                            val layerPaint = Paint().apply { isAntiAlias = true }

                            for (track in visualTracks) {
                                val clip = track.clips.firstOrNull { timeMs in it.startPositionMs until it.endPositionMs } ?: continue
                                val localMs = (timeMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)

                                if (clip.kind == MediaKind.TEXT) {
                                    DesktopTextRenderer.drawTextClip(
                                        canvas = skCanvas,
                                        clip = clip,
                                        localMs = localMs,
                                        canvasWidth = cw,
                                        canvasHeight = ch
                                    )
                                    if (clip.id == state.selectedClipId && clip.textConfig != null) {
                                        val tr = clip.evaluateTransformAt(localMs)
                                        val bounds = DesktopTextRenderer.measureTextBounds(clip.textConfig!!, cw, ch)
                                        val bx = cw * (0.5f + tr.translationX)
                                        val by = ch * (0.5f + tr.translationY)
                                        val bw = bounds.boxWidthPx * tr.scale
                                        val bh = bounds.boxHeightPx * tr.scale
                                        val borderPaint = Paint().apply {
                                            isAntiAlias = true
                                            mode = PaintMode.STROKE
                                            strokeWidth = 2f
                                            color = 0xFF7C4DFF.toInt()
                                        }
                                        skCanvas.save()
                                        skCanvas.translate(bx, by)
                                        skCanvas.rotate(tr.rotationDegrees)
                                        skCanvas.drawRect(Rect.makeLTRB(-bw * 0.5f, -bh * 0.5f, bw * 0.5f, bh * 0.5f), borderPaint)
                                        skCanvas.restore()
                                        borderPaint.close()
                                    }
                                } else {
                                    val frame = state.activeVisualFrames[clip.id] ?: continue
                                    val transform = clip.evaluateTransformAt(localMs)
                                    if (transform.opacity <= 0.005f) continue
                                    val grade = clip.evaluateColorGradeAt(localMs)
                                    val cf = DesktopExportEngine.buildColorGradeFilter(grade)

                                    val skBitmap = frame.asSkiaBitmap()
                                    val skImg = SkiaImage.makeFromBitmap(skBitmap)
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

                                    skCanvas.save()
                                    skCanvas.translate(cx, cy)
                                    skCanvas.rotate(transform.rotationDegrees)
                                    skCanvas.scale(transform.scale, transform.scale)
                                    skCanvas.drawImageRect(
                                        image = skImg,
                                        src = Rect.makeWH(iw, ih),
                                        dst = Rect.makeLTRB(-dw * 0.5f, -dh * 0.5f, dw * 0.5f, dh * 0.5f),
                                        paint = layerPaint
                                    )
                                    if (clip.id == state.selectedClipId && track.type == TrackType.OVERLAY) {
                                        val selPaint = Paint().apply {
                                            isAntiAlias = true
                                            mode = PaintMode.STROKE
                                            strokeWidth = 2.5f / transform.scale.coerceAtLeast(0.2f)
                                            color = 0xFF00E5FF.toInt()
                                        }
                                        skCanvas.drawRect(Rect.makeLTRB(-dw * 0.5f, -dh * 0.5f, dw * 0.5f, dh * 0.5f), selPaint)
                                        selPaint.close()
                                    }
                                    skCanvas.restore()

                                    layerPaint.colorFilter = null
                                    cf?.close()
                                    skImg.close()
                                }
                            }
                            layerPaint.close()
                        }

                        if (state.showSafeGuides) {
                            val guideColor = Color.White.copy(alpha = 0.25f)
                            drawLine(guideColor, Offset(cw / 3f, 0f), Offset(cw / 3f, ch), 1f)
                            drawLine(guideColor, Offset(cw * 2f / 3f, 0f), Offset(cw * 2f / 3f, ch), 1f)
                            drawLine(guideColor, Offset(0f, ch / 3f), Offset(cw, ch / 3f), 1f)
                            drawLine(guideColor, Offset(0f, ch * 2f / 3f), Offset(cw, ch * 2f / 3f), 1f)
                        }
                        if (snapCenterX) drawLine(primaryColor, Offset(cw * 0.5f, 0f), Offset(cw * 0.5f, ch), 1.5f)
                        if (snapCenterY) drawLine(primaryColor, Offset(0f, ch * 0.5f), Offset(cw, ch * 0.5f), 1.5f)
                    }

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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = formatTimecodeMs(state.playheadMs),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "/ ${formatTimecodeMs(project.totalDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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
