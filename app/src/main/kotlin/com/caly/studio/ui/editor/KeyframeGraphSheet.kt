package com.caly.studio.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

private enum class KeyframeScope(
    val label: String,
    val properties: Set<AnimatableProperty>?
) {
    ALL("Tudo", null),
    TRANSFORM(
        "Ajustar",
        setOf(
            AnimatableProperty.SCALE,
            AnimatableProperty.POS_X,
            AnimatableProperty.POS_Y,
            AnimatableProperty.ROTATION,
            AnimatableProperty.OPACITY
        )
    ),
    COLOR(
        "Cor",
        setOf(
            AnimatableProperty.EXPOSURE,
            AnimatableProperty.CONTRAST,
            AnimatableProperty.SATURATION,
            AnimatableProperty.TEMPERATURE,
            AnimatableProperty.VIGNETTE
        )
    ),
    VOLUME("Volume", setOf(AnimatableProperty.VOLUME))
}

private data class CurvePresetItem(
    val label: String,
    val easing: BezierEasing
)

private val PRO_CURVE_PRESETS = listOf(
    CurvePresetItem("Linear", BezierEasing.LINEAR),
    CurvePresetItem("Suave", BezierEasing.EASE_OUT),
    CurvePresetItem("Acelera", BezierEasing.EASE_IN),
    CurvePresetItem("S-Curve", BezierEasing.EASE_IN_OUT),
    CurvePresetItem("Impacto", BezierEasing.SNAPPY),
    CurvePresetItem("Elástico", BezierEasing.OVERSHOOT),
    CurvePresetItem("Congelar", BezierEasing.HOLD)
)

@Composable
fun KeyframeInspectorBody(
    clip: Clip,
    playheadMs: Long,
    onToggleKeyframe: (Set<AnimatableProperty>?) -> Unit,
    onUpdateEasing: (BezierEasing, Set<AnimatableProperty>?, Boolean) -> Unit,
    onJumpPrev: (Set<AnimatableProperty>?) -> Unit,
    onJumpNext: (Set<AnimatableProperty>?) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    val isAudio = clip.kind == MediaKind.AUDIO
    var scope by remember(clip.id, isAudio) {
        mutableStateOf(if (isAudio) KeyframeScope.VOLUME else KeyframeScope.TRANSFORM)
    }

    val scopeProps = scope.properties
    val localMs = (playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
    val allTimes = remember(clip.keyframes, scope) {
        clip.allKeyframeTimestampsMs(scopeProps)
    }
    val hasKfHere = clip.hasKeyframeAt(localMs, 55L, scopeProps)
    val hasPrev = allTimes.any { it < localMs - 55L }
    val hasNext = allTimes.any { it > localMs + 55L }
    val activeEasing = remember(clip.keyframes, localMs, scope) {
        clip.activeSegmentEasingAt(localMs, scopeProps)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hasPrev) {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onJumpPrev(scopeProps)
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        tint = if (hasPrev) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val toggleBg by animateColorAsState(
                targetValue = if (hasKfHere) Color(0xFF00E5FF) else MaterialTheme.colorScheme.primary,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "kfToggleBg"
            )
            val toggleFg by animateColorAsState(
                targetValue = if (hasKfHere) Color.Black else MaterialTheme.colorScheme.onPrimary,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "kfToggleFg"
            )
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = toggleBg,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .clickable {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onToggleKeyframe(scopeProps ?: KeyframeScope.TRANSFORM.properties)
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (hasKfHere) Icons.Rounded.Delete else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = toggleFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (hasKfHere) "Remover keyframe" else "Adicionar keyframe",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = toggleFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hasNext) {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onJumpNext(scopeProps)
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (hasNext) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = "${allTimes.size} pts",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (allTimes.isNotEmpty()) Color(0xFF00E5FF) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }

        if (!isAudio) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyframeScope.entries.forEach { item ->
                    val hasKfs = clip.allKeyframeTimestampsMs(item.properties).isNotEmpty()
                    val selected = scope == item
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                        label = "kfScopeBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                        label = "kfScopeFg"
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { scope = item }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (hasKfs) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF))
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (allTimes.size < 2) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (allTimes.isEmpty()) "Animação com Auto-Keyframe" else "1º keyframe marcado!",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF00E5FF)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (allTimes.isEmpty()) {
                            "Toque em Adicionar keyframe, avance na timeline e mova, dê zoom ou mude a cor - tudo se anima sozinho."
                        } else {
                            "Mova a agulha para outro ponto e ajuste o vídeo ou adicione o 2º keyframe para destravar o gráfico Bezier."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            InteractiveBezierGraphCanvas(
                easing = activeEasing,
                onEasingChange = { next, commit ->
                    onUpdateEasing(next, scopeProps, commit)
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PRO_CURVE_PRESETS.forEach { preset ->
                    val isSelected = if (preset.easing.isHold) {
                        activeEasing.isHold
                    } else {
                        !activeEasing.isHold &&
                            abs(activeEasing.x1 - preset.easing.x1) < 0.04f &&
                            abs(activeEasing.y1 - preset.easing.y1) < 0.06f &&
                            abs(activeEasing.x2 - preset.easing.x2) < 0.04f &&
                            abs(activeEasing.y2 - preset.easing.y2) < 0.06f
                    }
                    CurvePresetChip(
                        label = preset.label,
                        easing = preset.easing,
                        selected = isSelected,
                        onClick = {
                            if (prefs.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onUpdateEasing(preset.easing, scopeProps, true)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveBezierGraphCanvas(
    easing: BezierEasing,
    onEasingChange: (BezierEasing, Boolean) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val cyan = Color(0xFF00E5FF)
    val outline = MaterialTheme.colorScheme.outlineVariant
    val latestEasing by rememberUpdatedState(easing)
    val latestOnChange by rememberUpdatedState(onEasingChange)

    val infinite = rememberInfiniteTransition(label = "bezierBall")
    val previewPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bezierPhase"
    )

    val displayX1 by animateFloatAsState(
        targetValue = if (easing.isHold) 0f else easing.x1,
        animationSpec = tween(140),
        label = "bx1"
    )
    val displayY1 by animateFloatAsState(
        targetValue = if (easing.isHold) 0f else easing.y1,
        animationSpec = tween(140),
        label = "by1"
    )
    val displayX2 by animateFloatAsState(
        targetValue = if (easing.isHold) 1f else easing.x2,
        animationSpec = tween(140),
        label = "bx2"
    )
    val displayY2 by animateFloatAsState(
        targetValue = if (easing.isHold) 1f else easing.y2,
        animationSpec = tween(140),
        label = "by2"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, outline.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val padL = 22.dp.toPx()
                            val padR = 22.dp.toPx()
                            val padT = 26.dp.toPx()
                            val padB = 18.dp.toPx()
                            val gw = (size.width - padL - padR).coerceAtLeast(1f)
                            val gh = (size.height - padT - padB).coerceAtLeast(1f)
                            val yMin = -0.35f
                            val yMax = 1.50f
                            val ySpan = yMax - yMin

                            fun toScreen(nx: Float, ny: Float): Offset = Offset(
                                x = padL + nx * gw,
                                y = padT + (1f - (ny - yMin) / ySpan) * gh
                            )

                            val cur = if (latestEasing.isHold) BezierEasing.EASE_IN_OUT else latestEasing
                            val p1Screen = toScreen(cur.x1, cur.y1)
                            val p2Screen = toScreen(cur.x2, cur.y2)
                            val d1 = hypot(down.position.x - p1Screen.x, down.position.y - p1Screen.y)
                            val d2 = hypot(down.position.x - p2Screen.x, down.position.y - p2Screen.y)
                            val hitR = 46.dp.toPx()
                            val activeHandle = when {
                                d1 <= d2 && d1 <= hitR -> 1
                                d2 <= hitR -> 2
                                else -> return@awaitEachGesture
                            }

                            var current = cur
                            var changed = false
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pt = event.changes.firstOrNull() ?: break
                                    if (pt.pressed) {
                                        val nx = ((pt.position.x - padL) / gw).coerceIn(0f, 1f)
                                        val ny = (yMin + (1f - (pt.position.y - padT) / gh) * ySpan).coerceIn(-0.45f, 1.55f)
                                        current = if (activeHandle == 1) {
                                            current.copy(x1 = nx, y1 = ny)
                                        } else {
                                            current.copy(x2 = nx, y2 = ny)
                                        }
                                        changed = true
                                        latestOnChange(current, false)
                                        pt.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                if (changed) {
                                    latestOnChange(current, true)
                                }
                            }
                        }
                    }
            ) {
                val padL = 22.dp.toPx()
                val padR = 22.dp.toPx()
                val padT = 26.dp.toPx()
                val padB = 18.dp.toPx()
                val gw = (size.width - padL - padR).coerceAtLeast(1f)
                val gh = (size.height - padT - padB).coerceAtLeast(1f)
                val yMin = -0.35f
                val yMax = 1.50f
                val ySpan = yMax - yMin

                fun toScreen(nx: Float, ny: Float): Offset = Offset(
                    x = padL + nx * gw,
                    y = padT + (1f - (ny - yMin) / ySpan) * gh
                )

                val railY = 12.dp.toPx()
                drawLine(
                    color = outline.copy(alpha = 0.30f),
                    start = Offset(padL, railY),
                    end = Offset(padL + gw, railY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val easedPreview = easing.evaluate(previewPhase).coerceIn(-0.12f, 1.12f)
                val beadX = (padL + easedPreview * gw).coerceIn(padL - 8f, padL + gw + 8f)
                drawCircle(
                    color = cyan.copy(alpha = 0.28f),
                    radius = 8.dp.toPx(),
                    center = Offset(beadX, railY)
                )
                drawCircle(
                    color = cyan,
                    radius = 4.dp.toPx(),
                    center = Offset(beadX, railY)
                )

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(0f, 0.5f, 1f).forEach { yVal ->
                    val yPx = toScreen(0f, yVal).y
                    drawLine(
                        color = outline.copy(alpha = if (yVal == 0.5f) 0.16f else 0.32f),
                        start = Offset(padL, yPx),
                        end = Offset(padL + gw, yPx),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (yVal == 0.5f) dashEffect else null
                    )
                }
                listOf(0f, 0.5f, 1f).forEach { xVal ->
                    val xPx = toScreen(xVal, 0f).x
                    drawLine(
                        color = outline.copy(alpha = if (xVal == 0.5f) 0.16f else 0.28f),
                        start = Offset(xPx, toScreen(0f, 1f).y),
                        end = Offset(xPx, toScreen(0f, 0f).y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (xVal == 0.5f) dashEffect else null
                    )
                }

                val p0 = toScreen(0f, 0f)
                val p3 = toScreen(1f, 1f)

                if (easing.isHold) {
                    val stepPath = Path().apply {
                        moveTo(p0.x, p0.y)
                        lineTo(p3.x, p0.y)
                        lineTo(p3.x, p3.y)
                    }
                    drawPath(
                        path = stepPath,
                        color = cyan,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect)
                    )
                } else {
                    val p1 = toScreen(displayX1, displayY1)
                    val p2 = toScreen(displayX2, displayY2)

                    drawLine(
                        color = primary.copy(alpha = 0.55f),
                        start = p0,
                        end = p1,
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = cyan.copy(alpha = 0.55f),
                        start = p3,
                        end = p2,
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = dashEffect
                    )

                    val curvePath = Path().apply {
                        moveTo(p0.x, p0.y)
                        cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                    }
                    drawPath(
                        path = curvePath,
                        brush = Brush.horizontalGradient(listOf(primary, cyan)),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawCircle(color = primary.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = p1)
                    drawCircle(color = primary, radius = 7.dp.toPx(), center = p1)
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = p1)

                    drawCircle(color = cyan.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = p2)
                    drawCircle(color = cyan, radius = 7.dp.toPx(), center = p2)
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = p2)
                }

                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = p0)
                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = p3)
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = if (easing.isHold) {
                        "Hold (Step)"
                    } else {
                        String.format(Locale.US, "%.2f, %.2f, %.2f, %.2f", easing.x1, easing.y1, easing.x2, easing.y2)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CurvePresetChip(
    label: String,
    easing: BezierEasing,
    selected: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = CalyMotion.snappyPressSpring(prefs.motionPreference),
        label = "cpScale"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 13.dp else 18.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "cpCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "cpBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "cpFg"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 30.dp, height = 16.dp)) {
                val p0 = Offset(2f, size.height - 2f)
                val p3 = Offset(size.width - 2f, 2f)
                val w = p3.x - p0.x
                val h = p0.y - p3.y
                val path = Path()
                if (easing.isHold) {
                    path.moveTo(p0.x, p0.y)
                    path.lineTo(p3.x, p0.y)
                    path.lineTo(p3.x, p3.y)
                } else {
                    path.moveTo(p0.x, p0.y)
                    path.cubicTo(
                        p0.x + easing.x1 * w,
                        (p0.y - easing.y1 * h).coerceIn(-2f, size.height + 2f),
                        p0.x + easing.x2 * w,
                        (p0.y - easing.y2 * h).coerceIn(-2f, size.height + 2f),
                        p3.x,
                        p3.y
                    )
                }
                drawPath(
                    path = path,
                    color = fg,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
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
