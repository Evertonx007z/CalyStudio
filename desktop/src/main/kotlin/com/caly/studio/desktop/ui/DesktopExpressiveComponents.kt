package com.caly.studio.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences
import org.jetbrains.skia.Image as SkiaImage

@Composable
fun rememberBrandLogoBitmap(): ImageBitmap? = remember {
    runCatching {
        DesktopStudioController::class.java.classLoader.getResourceAsStream("caly_icon.png")
            ?.use { SkiaImage.makeFromEncoded(it.readBytes()).toComposeImageBitmap() }
    }.getOrNull()
}

@Composable
fun WindowScope.DesktopCustomTitleBar(
    title: String,
    subtitle: String? = null,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    leadingContent: @Composable RowScope.() -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val logo = rememberBrandLogoBitmap()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    leadingContent()
                    if (logo != null) {
                        Image(
                            bitmap = logo,
                            contentDescription = "CalyStudio",
                            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp))
                        )
                    }
                }

                WindowDraggableArea(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { onToggleMaximize() })
                        }
                        .padding(horizontal = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    trailingContent()
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                Row(modifier = Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    WindowCaptionButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Minimizar",
                        hoverBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                        hoverTint = MaterialTheme.colorScheme.onSurface,
                        onClick = onMinimize
                    )
                    WindowCaptionButton(
                        icon = if (isMaximized) Icons.Rounded.FilterNone else Icons.Rounded.CropSquare,
                        contentDescription = if (isMaximized) "Restaurar" else "Maximizar",
                        hoverBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                        hoverTint = MaterialTheme.colorScheme.onSurface,
                        onClick = onToggleMaximize
                    )
                    WindowCaptionButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        hoverBg = Color(0xFFE81123),
                        hoverTint = Color.White,
                        onClick = onClose
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            )
        }
    }
}

@Composable
private fun WindowCaptionButton(
    icon: ImageVector,
    contentDescription: String,
    hoverBg: Color,
    hoverTint: Color,
    onClick: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) hoverBg else Color.Transparent,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val tint by animateColorAsState(
        targetValue = if (hovered) hoverTint else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    Box(
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .background(bg)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(15.dp))
    }
}

@Composable
fun DesktopExpressiveButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val corner by animateDpAsState(
        targetValue = when {
            pressed && enabled -> 10.dp
            hovered && enabled -> 14.dp
            else -> if (compact) 14.dp else 20.dp
        },
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .clip(RoundedCornerShape(corner))
            .hoverable(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
        color = containerColor,
        shape = RoundedCornerShape(corner)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 13.dp else 20.dp,
                vertical = if (compact) 7.dp else 11.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(if (compact) 16.dp else 19.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DesktopMorphingPill(
    checked: Boolean,
    icon: ImageVector,
    label: String?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    activeContent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    inactiveContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    inactiveContent: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val corner by animateDpAsState(
        targetValue = if (checked) 11.dp else 18.dp,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = if (checked) activeContainer else if (hovered) MaterialTheme.colorScheme.surfaceContainerHighest else inactiveContainer,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val fg by animateColorAsState(
        targetValue = if (checked) activeContent else inactiveContent,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )

    Surface(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(corner))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null) { onCheckedChange(!checked) },
        color = bg,
        shape = RoundedCornerShape(corner),
        border = if (checked) BorderStroke(1.dp, activeContent.copy(alpha = 0.25f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label != null) 11.dp else 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(15.dp))
            if (label != null) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun <T> DesktopSegmentedSelector(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalDesktopPreferences.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val bg by animateColorAsState(
                    targetValue = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        hovered -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> Color.Transparent
                    },
                    animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
                )
                val radius by animateDpAsState(
                    targetValue = if (isSelected) 12.dp else 14.dp,
                    animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(radius))
                        .background(bg)
                        .hoverable(interaction)
                        .clickable(interactionSource = interaction, indication = null) { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    size: Dp = 36.dp
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val corner by animateDpAsState(
        targetValue = if (selected) 11.dp else size / 2,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )
    val scale by animateFloatAsState(
        targetValue = when {
            selected -> 1.1f
            hovered -> 1.06f
            else -> 1f
        },
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(corner))
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(corner)
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.85f),
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    scaleX = checkAlpha
                    scaleY = checkAlpha
                    alpha = checkAlpha
                }
        )
    }
}

@Composable
fun DesktopStudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit = {},
    onValueChangeFinished: () -> Unit = {}
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)

    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val thumbRadius by animateFloatAsState(
        targetValue = if (hovered) 7.5f else 6f,
        animationSpec = DesktopMotion.snappyPressSpring(LocalDesktopPreferences.current.motionPreference)
    )

    Box(
        modifier = modifier
            .height(22.dp)
            .hoverable(interaction)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val r = latestRange
                    val f = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnDragStart()
                    latestOnValueChange(r.start + f * (r.endInclusive - r.start))
                    latestOnFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { latestOnDragStart() },
                    onDragEnd = { latestOnFinished() },
                    onDragCancel = { latestOnFinished() }
                ) { change, _ ->
                    change.consume()
                    val r = latestRange
                    val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnValueChange(r.start + f * (r.endInclusive - r.start))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height * 0.5f
            val trackH = 4f
            drawRoundRect(
                color = trackBg,
                topLeft = Offset(0f, cy - trackH * 0.5f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            val fillW = (size.width * fraction).coerceAtLeast(0f)
            drawRoundRect(
                color = primary,
                topLeft = Offset(0f, cy - trackH * 0.5f),
                size = Size(fillW, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            val cx = fillW.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(color = primary.copy(alpha = 0.25f), radius = thumbRadius + 4f, center = Offset(cx, cy))
            drawCircle(color = Color.White, radius = thumbRadius, center = Offset(cx, cy))
            drawCircle(color = primary, radius = thumbRadius - 2f, center = Offset(cx, cy))
        }
    }
}

@Composable
fun DesktopDropZoneOverlay(
    visible: Boolean,
    isHomeScreen: Boolean
) {
    val infinite = rememberInfiniteTransition()
    val pulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse)
    )
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.96f),
        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.97f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD807060C))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(primary, tertiary, primary)),
                    cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                    )
                )
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                border = BorderStroke(1.5.dp, primary.copy(alpha = 0.65f)),
                modifier = Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 42.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(primary, tertiary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = if (isHomeScreen) "Solte para criar projeto na hora" else "Solte para importar na Timeline",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Vídeos (MP4, MOV, MKV), Fotos (PNG, JPG), Áudios (MP3, WAV) ou projetos .caly",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopStudioChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            hovered -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderCol = if (selected) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .height(32.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
