package com.caly.studio.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.Clip
import com.caly.studio.engine.media.CalyImageAiEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CompareViewMode {
    CURTAIN,
    BEFORE,
    AFTER
}

@Composable
fun ImageAiCompareOverlay(
    clip: Clip,
    onStrengthChange: (Float) -> Unit,
    onStrengthFinished: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) {
        onDismiss()
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    val density = LocalDensity.current
    val cfg = clip.imageConfig

    var viewMode by remember(clip.id) { mutableStateOf(CompareViewMode.CURTAIN) }
    var splitFraction by remember(clip.id) { mutableFloatStateOf(0.5f) }
    var zoomScale by remember(clip.id) { mutableFloatStateOf(1f) }
    var panX by remember(clip.id) { mutableFloatStateOf(0f) }
    var panY by remember(clip.id) { mutableFloatStateOf(0f) }
    var stageSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isDraggingCurtain by remember { mutableStateOf(false) }

    val introHint = remember(clip.id) { Animatable(0.5f) }
    var introDone by remember(clip.id) { mutableStateOf(false) }
    LaunchedEffect(clip.id) {
        delay(220L)
        introHint.animateTo(0.32f, tween(420, easing = FastOutSlowInEasing))
        introHint.animateTo(0.54f, tween(480, easing = FastOutSlowInEasing))
        introHint.animateTo(0.50f, tween(300, easing = FastOutSlowInEasing))
        splitFraction = 0.50f
        introDone = true
    }

    val effectiveSplit = if (introDone) splitFraction else introHint.value

    var origBitmap by remember(clip.id) { mutableStateOf<ImageBitmap?>(null) }
    var enhBitmap by remember(clip.id) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(clip.mediaUri) {
        origBitmap = withContext(Dispatchers.IO) {
            CalyImageAiEngine.decodeOrientedBitmap(context, clip.mediaUri, maxInputEdge = 2400)?.asImageBitmap()
        }
    }

    LaunchedEffect(cfg.enhancedImagePath) {
        val path = cfg.enhancedImagePath ?: return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            if (!File(path).exists()) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            enhBitmap = loaded
        }
    }

    val animatedZoom by animateFloatAsState(
        targetValue = zoomScale,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "compareZoom"
    )
    val animatedPanX by animateFloatAsState(
        targetValue = panX,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "comparePanX"
    )
    val animatedPanY by animateFloatAsState(
        targetValue = panY,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "comparePanY"
    )

    val resBadge = if (cfg.sourceWidth > 0 && cfg.outputWidth > 0) {
        "${cfg.sourceWidth}x${cfg.sourceHeight} -> ${cfg.outputWidth}x${cfg.outputHeight}"
    } else {
        cfg.scaleFactor.label
    }

    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF07080B)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Antes e Depois",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = primaryColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${cfg.enhanceModel.label} · $resBadge",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (zoomScale > 1.05f) primaryColor else Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(enabled = zoomScale > 1.05f) {
                            if (prefs.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            zoomScale = 1f
                            panX = 0f
                            panY = 0f
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (zoomScale > 1.05f) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = String.format(Locale.US, "%.1fx", zoomScale),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF101218))
                    .clipToBounds()
                    .onSizeChanged { stageSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (prefs.hapticFeedbackEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (zoomScale > 1.3f) {
                                    zoomScale = 1f
                                    panX = 0f
                                    panY = 0f
                                } else {
                                    zoomScale = 2.6f
                                }
                            }
                        )
                    }
                    .pointerInput(viewMode) {
                        val curtainHitSlop = with(density) { 42.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            introDone = true
                            val w = stageSize.width.coerceAtLeast(1).toFloat()
                            val h = stageSize.height.coerceAtLeast(1).toFloat()
                            val dividerX = splitFraction * w
                            val nearDivider = viewMode == CompareViewMode.CURTAIN &&
                                abs(down.position.x - dividerX) <= curtainHitSlop
                            var modeCurtain = nearDivider
                            var crossedCenter = abs(splitFraction - 0.5f) < 0.015f
                            if (modeCurtain) {
                                isDraggingCurtain = true
                            }
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        modeCurtain = false
                                        isDraggingCurtain = false
                                        val z = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        if (z != 1f || pan != Offset.Zero) {
                                            val nextZ = (zoomScale * z).coerceIn(1f, 6f)
                                            zoomScale = nextZ
                                            if (nextZ <= 1.02f) {
                                                panX = 0f
                                                panY = 0f
                                            } else {
                                                val maxPanX = (w * (nextZ - 1f)) * 0.5f
                                                val maxPanY = (h * (nextZ - 1f)) * 0.5f
                                                panX = (panX + pan.x).coerceIn(-maxPanX, maxPanX)
                                                panY = (panY + pan.y).coerceIn(-maxPanY, maxPanY)
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else if (pressedCount == 1) {
                                        val change = event.changes.firstOrNull { it.pressed }
                                        if (change != null) {
                                            val dx = change.position.x - change.previousPosition.x
                                            val dy = change.position.y - change.previousPosition.y
                                            if (modeCurtain) {
                                                val nextFrac = (change.position.x / w).coerceIn(0.03f, 0.97f)
                                                val nowCenter = abs(nextFrac - 0.5f) < 0.015f
                                                if (nowCenter && !crossedCenter && prefs.hapticFeedbackEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                crossedCenter = nowCenter
                                                splitFraction = nextFrac
                                                change.consume()
                                            } else if (zoomScale > 1.04f && (abs(dx) > 0.1f || abs(dy) > 0.1f)) {
                                                val maxPanX = (w * (zoomScale - 1f)) * 0.5f
                                                val maxPanY = (h * (zoomScale - 1f)) * 0.5f
                                                panX = (panX + dx).coerceIn(-maxPanX, maxPanX)
                                                panY = (panY + dy).coerceIn(-maxPanY, maxPanY)
                                                change.consume()
                                            } else if (viewMode == CompareViewMode.CURTAIN && abs(dx) > abs(dy) && abs(dx) > 1.5f) {
                                                modeCurtain = true
                                                isDraggingCurtain = true
                                                splitFraction = (change.position.x / w).coerceIn(0.03f, 0.97f)
                                                change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                isDraggingCurtain = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 14.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    val c1 = Color(0xFF151820)
                    val c2 = Color(0xFF1D212B)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) c1 else c2,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }

                val orig = origBitmap
                val enh = enhBitmap
                if (orig == null || enh == null) {
                    CircularProgressIndicator(color = primaryColor)
                } else {
                    val transformMod = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedZoom
                            scaleY = animatedZoom
                            translationX = animatedPanX
                            translationY = animatedPanY
                        }

                    when (viewMode) {
                        CompareViewMode.BEFORE -> {
                            Image(
                                bitmap = orig,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = transformMod
                            )
                        }
                        CompareViewMode.AFTER -> {
                            Image(
                                bitmap = enh,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = transformMod
                            )
                        }
                        CompareViewMode.CURTAIN -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        val splitX = size.width * effectiveSplit
                                        clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = enh,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = transformMod
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        val splitX = size.width * effectiveSplit
                                        clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = orig,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = transformMod
                                )
                            }

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val splitX = size.width * effectiveSplit
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.45f),
                                    start = Offset(splitX, 0f),
                                    end = Offset(splitX, size.height),
                                    strokeWidth = 6.dp.toPx()
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(splitX, 0f),
                                    end = Offset(splitX, size.height),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }

                            val handleScale by animateFloatAsState(
                                targetValue = if (isDraggingCurtain) 1.16f else 1f,
                                animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
                                label = "curtainHandleScale"
                            )
                            val handleSizePx = with(density) { 44.dp.toPx() }
                            Surface(
                                shape = CircleShape,
                                color = primaryColor,
                                shadowElevation = 10.dp,
                                border = BorderStroke(2.2.dp, Color.White),
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset {
                                        val xPx = (stageSize.width * effectiveSplit - handleSizePx * 0.5f).roundToInt()
                                        IntOffset(xPx, 0)
                                    }
                                    .size(44.dp)
                                    .graphicsLayer {
                                        scaleX = handleScale
                                        scaleY = handleScale
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CompareArrows,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    val showBeforeTag = viewMode == CompareViewMode.BEFORE ||
                        (viewMode == CompareViewMode.CURTAIN && effectiveSplit > 0.16f)
                    val showAfterTag = viewMode == CompareViewMode.AFTER ||
                        (viewMode == CompareViewMode.CURTAIN && effectiveSplit < 0.84f)

                    if (showBeforeTag) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "ANTES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (showAfterTag) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = primaryColor.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "DEPOIS · IA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = if (viewMode == CompareViewMode.CURTAIN) {
                                "Arraste a cortina · Pinça ou toque duplo para zoom"
                            } else {
                                "Pinça ou toque duplo para ampliar os detalhes"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            CompareModePill(
                                label = "Cortina",
                                icon = Icons.Rounded.Compare,
                                selected = viewMode == CompareViewMode.CURTAIN,
                                onClick = {
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewMode = CompareViewMode.CURTAIN
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CompareModePill(
                                label = "Antes",
                                icon = Icons.Rounded.Image,
                                selected = viewMode == CompareViewMode.BEFORE,
                                onClick = {
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewMode = CompareViewMode.BEFORE
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CompareModePill(
                                label = "Depois",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = viewMode == CompareViewMode.AFTER,
                                onClick = {
                                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewMode = CompareViewMode.AFTER
                                },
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }
}

@Composable
private fun CompareModePill(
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
        label = "cmpModeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "cmpModeFg"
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
                softWrap = false
            )
        }
    }
}
