package com.caly.studio.desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.Clip
import com.caly.studio.desktop.state.DesktopStudioController
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CompareViewMode(val label: String) {
    CURTAIN("Cortina"),
    BEFORE("Antes"),
    AFTER("Depois")
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopImageCompareDialog(
    clip: Clip,
    controller: DesktopStudioController,
    onDismiss: () -> Unit
) {
    val cfg = clip.imageConfig
    val origPath = clip.mediaUri
    val enhancedPath = cfg.enhancedImagePath ?: return
    val origBitmap = remember(origPath) { controller.videoEngine.getCachedImageBitmap(origPath) }
    val enhancedBitmap = remember(enhancedPath) { controller.videoEngine.getCachedImageBitmap(enhancedPath) }

    var viewMode by remember { mutableStateOf(CompareViewMode.CURTAIN) }
    val introSplit = remember { Animatable(0.18f) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var introDone by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var draggingCurtain by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        introSplit.animateTo(0.5f, tween(520, easing = FastOutSlowInEasing))
        splitFraction = 0.5f
        introDone = true
    }
    val activeSplit = if (introDone) splitFraction else introSplit.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE8080A0E))
            .padding(28.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Comparar Antes e Depois",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${cfg.sourceWidth}x${cfg.sourceHeight} -> ${cfg.outputWidth}x${cfg.outputHeight} (${cfg.enhanceModel.label})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopSegmentedSelector(
                            options = CompareViewMode.entries,
                            selected = viewMode,
                            labelOf = { it.label },
                            onSelect = { viewMode = it },
                            modifier = Modifier.width(230.dp)
                        )
                        IconButton(onClick = { zoom = (zoom - 0.5f).coerceIn(1f, 8f); if (zoom <= 1.01f) panOffset = Offset.Zero }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Reduzir")
                        }
                        Text("${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { zoom = (zoom + 0.5f).coerceIn(1f, 8f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Ampliar")
                        }
                        IconButton(onClick = { zoom = 1f; panOffset = Offset.Zero; splitFraction = 0.5f; viewMode = CompareViewMode.CURTAIN }) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Resetar")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            val nextZoom = (zoom - delta * 0.28f).coerceIn(1f, 8f)
                            zoom = nextZoom
                            if (nextZoom <= 1.01f) panOffset = Offset.Zero
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (zoom > 1.2f) {
                                        zoom = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        zoom = 2.8f
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val curtainX = size.width * activeSplit
                                    draggingCurtain = viewMode == CompareViewMode.CURTAIN && (abs(start.x - curtainX) < 64f || zoom <= 1.05f)
                                },
                                onDragEnd = { draggingCurtain = false },
                                onDragCancel = { draggingCurtain = false }
                            ) { change, drag ->
                                change.consume()
                                if (draggingCurtain) {
                                    introDone = true
                                    splitFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
                                } else if (zoom > 1.01f) {
                                    val maxPanX = size.width * (zoom - 1f) * 0.5f
                                    val maxPanY = size.height * (zoom - 1f) * 0.5f
                                    panOffset = Offset(
                                        (panOffset.x + drag.x).coerceIn(-maxPanX, maxPanX),
                                        (panOffset.y + drag.y).coerceIn(-maxPanY, maxPanY)
                                    )
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 18f
                        val c1 = Color(0xFF151820)
                        val c2 = Color(0xFF1E222E)
                        var y = 0f
                        var row = 0
                        while (y < size.height) {
                            var x = 0f
                            var col = row % 2
                            while (x < size.width) {
                                drawRect(if (col % 2 == 0) c1 else c2, Offset(x, y), Size(cell, cell))
                                x += cell
                                col++
                            }
                            y += cell
                            row++
                        }
                    }

                    if (origBitmap != null && enhancedBitmap != null) {
                        val transformMod = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }

                        if (viewMode == CompareViewMode.AFTER || viewMode == CompareViewMode.CURTAIN) {
                            Image(
                                bitmap = enhancedBitmap,
                                contentDescription = "Depois",
                                contentScale = ContentScale.Fit,
                                modifier = transformMod
                            )
                        }

                        if (viewMode == CompareViewMode.BEFORE) {
                            Image(
                                bitmap = origBitmap,
                                contentDescription = "Antes",
                                contentScale = ContentScale.Fit,
                                modifier = transformMod
                            )
                        } else if (viewMode == CompareViewMode.CURTAIN) {
                            Image(
                                bitmap = origBitmap,
                                contentDescription = "Antes",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        clipRect(right = size.width * activeSplit) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                    .graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                        translationX = panOffset.x
                                        translationY = panOffset.y
                                    }
                            )
                        }
                    }

                    if (viewMode == CompareViewMode.CURTAIN) {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val x = size.width * activeSplit
                            drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
                            drawCircle(primaryColor, radius = 20f, center = Offset(x, size.height * 0.5f))
                            drawCircle(Color.White, radius = 20f, center = Offset(x, size.height * 0.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
                    ) {
                        Text(
                            text = "ANTES",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    ) {
                        Text(
                            text = "DEPOIS (IA)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Arraste a linha para comparar - Roda do mouse para zoom (até 800%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("Intensidade:", style = MaterialTheme.typography.labelMedium)
                    DesktopStudioSlider(
                        value = cfg.enhanceStrength,
                        onValueChange = { controller.updateImageAiStrength(it) },
                        valueRange = 0f..1f,
                        modifier = Modifier.width(180.dp)
                    )
                    Text("${(cfg.enhanceStrength * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
