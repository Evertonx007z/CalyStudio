package com.caly.studio.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.AudioEqPreset
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipColorGrade
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.ClipTransform
import com.caly.studio.core.model.FadeCurve
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TextAlignment
import com.caly.studio.core.model.TextAnimationType
import com.caly.studio.core.model.TextFontStyle
import com.caly.studio.core.model.TextLoopAnimation
import com.caly.studio.core.model.TextStylePreset
import com.caly.studio.core.model.VideoScaleMode
import com.caly.studio.desktop.state.DesktopInspectorTab
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DesktopInspectorPanel(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    modifier: Modifier = Modifier
) {
    val clip = state.selectedClip
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (clip == null) {
            val activeProject = state.activeProject
            if (activeProject != null) {
                ProjectDetailsInspector(
                    project = activeProject,
                    controller = controller
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Selecione um clipe na linha do tempo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Surface
        }

        val tabs = availableTabsFor(clip)
        val activeTab = if (state.inspectorTab in tabs) state.inspectorTab else tabs.first()

        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = clip.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = clip.kind.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                val tabRows = if (tabs.size > 4) tabs.chunked(3) else listOf(tabs)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    tabRows.forEach { rowTabs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowTabs.forEach { tab ->
                                val selected = tab == activeTab
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { controller.setInspectorTab(tab) }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    (fadeIn(tween(170)) + slideInHorizontally(tween(190)) { it / 16 }) togetherWith fadeOut(tween(110))
                },
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val localMs = (state.playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                    when (tab) {
                        DesktopInspectorTab.TRANSFORM -> TransformInspectorSection(clip, localMs, controller)
                        DesktopInspectorTab.COLOR -> ColorInspectorSection(clip, localMs, controller)
                        DesktopInspectorTab.SPEED -> SpeedInspectorSection(clip, controller)
                        DesktopInspectorTab.KEYFRAMES -> KeyframeInspectorSection(clip, localMs, controller)
                        DesktopInspectorTab.AUDIO -> AudioInspectorSection(clip, localMs, state, controller)
                        DesktopInspectorTab.TEXT -> DesktopTextInspectorSection(clip, controller)
                        DesktopInspectorTab.VOICE_AI -> DesktopVoiceAiPanel(clip, state, controller)
                        DesktopInspectorTab.IMAGE_AI -> DesktopImageAiPanel(clip, state, controller)
                    }
                }
            }
        }
    }
}

private fun availableTabsFor(clip: Clip): List<DesktopInspectorTab> = when (clip.kind) {
    MediaKind.VIDEO -> listOf(
        DesktopInspectorTab.TRANSFORM,
        DesktopInspectorTab.VOICE_AI,
        DesktopInspectorTab.COLOR,
        DesktopInspectorTab.SPEED,
        DesktopInspectorTab.AUDIO,
        DesktopInspectorTab.KEYFRAMES
    )
    MediaKind.IMAGE -> listOf(
        DesktopInspectorTab.IMAGE_AI,
        DesktopInspectorTab.TRANSFORM,
        DesktopInspectorTab.COLOR,
        DesktopInspectorTab.KEYFRAMES
    )
    MediaKind.AUDIO -> listOf(
        DesktopInspectorTab.AUDIO,
        DesktopInspectorTab.VOICE_AI,
        DesktopInspectorTab.SPEED,
        DesktopInspectorTab.KEYFRAMES
    )
    MediaKind.TEXT -> listOf(
        DesktopInspectorTab.TEXT,
        DesktopInspectorTab.TRANSFORM,
        DesktopInspectorTab.KEYFRAMES
    )
}

@Composable
private fun TransformInspectorSection(
    clip: Clip,
    localMs: Long,
    controller: DesktopStudioController
) {
    val tr = clip.evaluateTransformAt(localMs)
    val transformProps = setOf(
        AnimatableProperty.SCALE,
        AnimatableProperty.POS_X,
        AnimatableProperty.POS_Y,
        AnimatableProperty.ROTATION,
        AnimatableProperty.OPACITY
    )
    val hasKf = clip.hasKeyframeAt(localMs, properties = transformProps)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Posição e Escala", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = { controller.toggleKeyframeAtPlayhead(transformProps) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Rounded.Diamond,
                    contentDescription = "Keyframe",
                    tint = if (hasKf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { controller.updateSelectedClipTransform(recordHistory = true) { ClipTransform() } },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Resetar", modifier = Modifier.size(18.dp))
            }
        }
    }

    InspectorSlider("Escala", tr.scale, 0.15f..3.5f, "${(tr.scale * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipTransform { it.copy(scale = v) }
    }
    InspectorSlider("Posição X", tr.translationX, -1.2f..1.2f, "${(tr.translationX * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipTransform { it.copy(translationX = v) }
    }
    InspectorSlider("Posição Y", tr.translationY, -1.2f..1.2f, "${(tr.translationY * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipTransform { it.copy(translationY = v) }
    }
    InspectorSlider("Rotação", tr.rotationDegrees, -180f..180f, "${tr.rotationDegrees.roundToInt()}°", controller) { v ->
        controller.updateSelectedClipTransform { it.copy(rotationDegrees = v) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(-90f to "-90°", 0f to "0°", 90f to "+90°").forEach { (deg, lbl) ->
            FilterChip(
                selected = abs(tr.rotationDegrees - deg) < 1f,
                onClick = { controller.updateSelectedClipTransform(recordHistory = true) { it.copy(rotationDegrees = deg) } },
                label = { Text(lbl) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    InspectorSlider("Opacidade", tr.opacity, 0f..1f, "${(tr.opacity * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipTransform { it.copy(opacity = v) }
    }

    if (clip.kind != MediaKind.TEXT) {
        Text("Enquadramento", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            VideoScaleMode.entries.forEach { mode ->
                FilterChip(
                    selected = tr.scaleMode == mode,
                    onClick = { controller.updateSelectedClipTransform(recordHistory = true) { it.copy(scaleMode = mode) } },
                    label = { Text(if (mode == VideoScaleMode.FIT) "Ajustar (Fit)" else "Preencher (Fill)") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ColorInspectorSection(
    clip: Clip,
    localMs: Long,
    controller: DesktopStudioController
) {
    val grade = clip.evaluateColorGradeAt(localMs)
    val colorProps = setOf(
        AnimatableProperty.EXPOSURE,
        AnimatableProperty.CONTRAST,
        AnimatableProperty.SATURATION,
        AnimatableProperty.TEMPERATURE,
        AnimatableProperty.VIGNETTE
    )
    val hasColorKf = clip.hasKeyframeAt(localMs, properties = colorProps)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Ajuste de Cor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { controller.toggleKeyframeAtPlayhead(colorProps) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Rounded.Diamond,
                    contentDescription = "Keyframe de Cor",
                    tint = if (hasColorKf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            TextButton(onClick = { controller.updateSelectedClipColor(recordHistory = true) { ClipColorGrade() } }) {
                Text("Resetar")
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val presets = listOf(
            "Natural" to ClipColorGrade(),
            "Cinema" to ClipColorGrade(exposure = 0.05f, contrast = 0.28f, saturation = -0.10f, temperature = 0.14f, vignette = 0.30f),
            "Vibrante" to ClipColorGrade(exposure = 0.08f, contrast = 0.20f, saturation = 0.42f),
            "Noir P&B" to ClipColorGrade(contrast = 0.42f, saturation = -1.0f, vignette = 0.45f),
            "Frio Tech" to ClipColorGrade(contrast = 0.18f, saturation = 0.08f, temperature = -0.35f)
        )
        presets.forEach { (label, preset) ->
            val isMatch = abs(grade.exposure - preset.exposure) < 0.02f &&
                abs(grade.contrast - preset.contrast) < 0.02f &&
                abs(grade.saturation - preset.saturation) < 0.02f &&
                abs(grade.temperature - preset.temperature) < 0.02f &&
                abs(grade.vignette - preset.vignette) < 0.02f
            FilterChip(
                selected = isMatch,
                onClick = { controller.updateSelectedClipColor(recordHistory = true) { preset } },
                label = { Text(label) }
            )
        }
    }

    InspectorSlider("Exposição", grade.exposure, -1f..1f, formatSignedPercent(grade.exposure), controller) { v ->
        controller.updateSelectedClipColor { it.copy(exposure = v) }
    }
    InspectorSlider("Contraste", grade.contrast, -1f..1f, formatSignedPercent(grade.contrast), controller) { v ->
        controller.updateSelectedClipColor { it.copy(contrast = v) }
    }
    InspectorSlider("Saturação", grade.saturation, -1f..1f, formatSignedPercent(grade.saturation), controller) { v ->
        controller.updateSelectedClipColor { it.copy(saturation = v) }
    }
    InspectorSlider("Temperatura", grade.temperature, -1f..1f, formatSignedPercent(grade.temperature), controller) { v ->
        controller.updateSelectedClipColor { it.copy(temperature = v) }
    }
    InspectorSlider("Vinheta", grade.vignette, 0f..1f, "${(grade.vignette * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipColor { it.copy(vignette = v) }
    }
}

@Composable
private fun SpeedInspectorSection(
    clip: Clip,
    controller: DesktopStudioController
) {
    Text("Velocidade do Clipe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    InspectorSlider("Velocidade", clip.speed, 0.25f..4f, String.format(Locale.US, "%.2fx", clip.speed), controller) { v ->
        controller.updateSelectedClipSpeed(v, recordHistory = false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { spd ->
            FilterChip(
                selected = abs(clip.speed - spd) < 0.04f,
                onClick = { controller.updateSelectedClipSpeed(spd) },
                label = { Text("${spd}x") },
                modifier = Modifier.weight(1f)
            )
        }
    }
    Text(
        text = "Duração atual na timeline: ${formatTimecodeMs(clip.timelineDurationMs)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private enum class KeyframeScope(val label: String, val properties: Set<AnimatableProperty>) {
    ALL(
        "Tudo",
        setOf(
            AnimatableProperty.SCALE,
            AnimatableProperty.POS_X,
            AnimatableProperty.POS_Y,
            AnimatableProperty.ROTATION,
            AnimatableProperty.OPACITY,
            AnimatableProperty.EXPOSURE,
            AnimatableProperty.CONTRAST,
            AnimatableProperty.SATURATION,
            AnimatableProperty.TEMPERATURE,
            AnimatableProperty.VIGNETTE,
            AnimatableProperty.VOLUME
        )
    ),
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

@Composable
private fun KeyframeInspectorSection(
    clip: Clip,
    localMs: Long,
    controller: DesktopStudioController
) {
    val allowedScopes = when (clip.kind) {
        MediaKind.AUDIO -> listOf(KeyframeScope.VOLUME)
        MediaKind.TEXT -> listOf(KeyframeScope.TRANSFORM)
        MediaKind.IMAGE -> listOf(KeyframeScope.ALL, KeyframeScope.TRANSFORM, KeyframeScope.COLOR)
        MediaKind.VIDEO -> KeyframeScope.entries
    }
    var selectedScope by remember(clip.id) { mutableStateOf(allowedScopes.first()) }
    if (selectedScope !in allowedScopes) selectedScope = allowedScopes.first()
    val scopeProps = remember(clip.kind, selectedScope) {
        when (clip.kind) {
            MediaKind.AUDIO -> setOf(AnimatableProperty.VOLUME)
            MediaKind.TEXT -> KeyframeScope.TRANSFORM.properties
            MediaKind.IMAGE -> selectedScope.properties - AnimatableProperty.VOLUME
            MediaKind.VIDEO -> selectedScope.properties
        }
    }

    val easing = clip.activeSegmentEasingAt(localMs, properties = scopeProps)
    val kfs = clip.allKeyframeTimestampsMs(properties = scopeProps)
    val hasKfNow = clip.hasKeyframeAt(localMs, properties = scopeProps)

    Text("Animação e Curvas Bezier", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

    if (allowedScopes.size > 1) {
        DesktopSegmentedSelector(
            options = allowedScopes,
            selected = selectedScope,
            labelOf = { it.label },
            onSelect = { selectedScope = it },
            modifier = Modifier.fillMaxWidth()
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { controller.jumpToAdjacentKeyframe(next = false, properties = scopeProps) }) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Anterior")
        }
        Button(
            onClick = { controller.toggleKeyframeAtPlayhead(scopeProps) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (hasKfNow) "Remover Keyframe" else "Adicionar Keyframe")
        }
        IconButton(onClick = { controller.jumpToAdjacentKeyframe(next = true, properties = scopeProps) }) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo")
        }
    }

    Text(
        text = "${kfs.size} ponto(s) em ${selectedScope.label}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    BezierGraphEditor(
        easing = easing,
        onDragStart = { controller.beginTransientEdit() },
        onDragEnd = { controller.commitTransientEdit() },
        onEasingChange = { controller.updateKeyframeEasing(it, properties = scopeProps, recordHistory = false) }
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val presets = listOf(
            "Linear" to BezierEasing.LINEAR,
            "Suave" to BezierEasing.EASE_IN_OUT,
            "Desacelerar" to BezierEasing.EASE_OUT,
            "Acelerar" to BezierEasing.EASE_IN,
            "Rápido" to BezierEasing.SNAPPY,
            "Elástico" to BezierEasing.OVERSHOOT,
            "Congelar" to BezierEasing.HOLD
        )
        presets.forEach { (label, preset) ->
            val selected = preset.isHold == easing.isHold &&
                abs(preset.x1 - easing.x1) < 0.03f &&
                abs(preset.y1 - easing.y1) < 0.03f &&
                abs(preset.x2 - easing.x2) < 0.03f &&
                abs(preset.y2 - easing.y2) < 0.03f
            FilterChip(
                selected = selected,
                onClick = { controller.updateKeyframeEasing(preset, properties = scopeProps, recordHistory = true) },
                label = { Text(label) }
            )
        }
    }

    if (kfs.isNotEmpty()) {
        TextButton(onClick = { controller.clearSelectedClipKeyframes(properties = scopeProps) }) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Limpar keyframes (${selectedScope.label})", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun BezierGraphEditor(
    easing: BezierEasing,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onEasingChange: (BezierEasing) -> Unit
) {
    val latestEasing by rememberUpdatedState(easing)
    val latestOnChange by rememberUpdatedState(onEasingChange)
    val latestOnStart by rememberUpdatedState(onDragStart)
    val latestOnEnd by rememberUpdatedState(onDragEnd)

    var activeHandle by remember { mutableStateOf(0) }
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant

    val infinite = rememberInfiniteTransition()
    val previewPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart)
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().height(16.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                val progress = easing.evaluate(previewPhase).coerceIn(-0.15f, 1.15f)
                val cx = (size.width * progress).coerceIn(6f, (size.width - 6f).coerceAtLeast(6f))
                val cy = size.height * 0.5f
                drawLine(grid.copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), 2f)
                drawCircle(primary.copy(alpha = 0.28f), radius = 7f, center = Offset(cx, cy))
                drawCircle(primary, radius = 4.5f, center = Offset(cx, cy))
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, grid),
            modifier = Modifier.fillMaxWidth().height(152.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val e = latestEasing
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val p1 = Offset(e.x1.coerceIn(0f, 1f) * w, (1f - e.y1.coerceIn(-0.35f, 1.45f)) * h)
                                val p2 = Offset(e.x2.coerceIn(0f, 1f) * w, (1f - e.y2.coerceIn(-0.35f, 1.45f)) * h)
                                val d1 = (offset - p1).getDistance()
                                val d2 = (offset - p2).getDistance()
                                activeHandle = if (d1 <= d2) 1 else 2
                                latestOnStart()
                            },
                            onDragEnd = {
                                activeHandle = 0
                                latestOnEnd()
                            },
                            onDragCancel = {
                                activeHandle = 0
                                latestOnEnd()
                            }
                        ) { change, _ ->
                            change.consume()
                            val e = latestEasing
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = (change.position.x / w).coerceIn(0f, 1f)
                            val ny = (1f - change.position.y / h).coerceIn(-0.35f, 1.45f)
                            if (activeHandle == 1) {
                                latestOnChange(BezierEasing(x1 = nx, y1 = ny, x2 = e.x2.coerceIn(0f, 1f), y2 = e.y2.coerceIn(-0.35f, 1.45f)))
                            } else if (activeHandle == 2) {
                                latestOnChange(BezierEasing(x1 = e.x1.coerceIn(0f, 1f), y1 = e.y1.coerceIn(-0.35f, 1.45f), x2 = nx, y2 = ny))
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                for (i in 0..4) {
                    val gx = w * (i / 4f)
                    val gy = h * (i / 4f)
                    drawLine(grid.copy(alpha = 0.4f), Offset(gx, 0f), Offset(gx, h), 1f)
                    drawLine(grid.copy(alpha = 0.4f), Offset(0f, gy), Offset(w, gy), 1f)
                }
                val p0 = Offset(0f, h)
                val p1 = Offset(easing.x1.coerceIn(0f, 1f) * w, (1f - easing.y1.coerceIn(-0.35f, 1.45f)) * h)
                val p2 = Offset(easing.x2.coerceIn(0f, 1f) * w, (1f - easing.y2.coerceIn(-0.35f, 1.45f)) * h)
                val p3 = Offset(w, 0f)

                if (easing.isHold) {
                    drawLine(primary, Offset(0f, h), Offset(w, h), strokeWidth = 3.5f)
                    drawLine(primary, Offset(w, h), Offset(w, 0f), strokeWidth = 3.5f)
                } else {
                    drawLine(tertiary.copy(alpha = 0.65f), p0, p1, 2f)
                    drawLine(tertiary.copy(alpha = 0.65f), p3, p2, 2f)
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                    }
                    drawPath(path, primary, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                    drawCircle(tertiary.copy(alpha = 0.25f), radius = if (activeHandle == 1) 13f else 10f, center = p1)
                    drawCircle(tertiary, radius = 7f, center = p1)
                    drawCircle(tertiary.copy(alpha = 0.25f), radius = if (activeHandle == 2) 13f else 10f, center = p2)
                    drawCircle(tertiary, radius = 7f, center = p2)
                }
            }
        }
    }
}

@Composable
private fun AudioInspectorSection(
    clip: Clip,
    localMs: Long,
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    val cfg = clip.audioConfig
    val vol = clip.evaluateVolumeAt(localMs)
    val hasVolKf = clip.hasKeyframeAt(localMs, properties = setOf(AnimatableProperty.VOLUME))
    var beatSensitivity by remember(clip.id) { mutableFloatStateOf(1.35f) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Áudio e Equalizador", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
                onClick = { controller.toggleKeyframeAtPlayhead(setOf(AnimatableProperty.VOLUME)) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Rounded.Diamond,
                    contentDescription = "Keyframe de Volume",
                    tint = if (hasVolKf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = { controller.toggleSelectedClipMute() }, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Silenciar",
                    tint = if (clip.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    InspectorSlider("Volume", vol, 0f..2f, "${(vol * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipVolume(v)
    }

    InspectorSlider("Fade In", cfg.fadeInMs.toFloat(), 0f..10_000f, "${(cfg.fadeInMs / 100f).roundToInt() / 10f}s", controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(fadeInMs = v.toLong()) }
    }
    InspectorSlider("Fade Out", cfg.fadeOutMs.toFloat(), 0f..10_000f, "${(cfg.fadeOutMs / 100f).roundToInt() / 10f}s", controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(fadeOutMs = v.toLong()) }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        FadeCurve.entries.forEach { curve ->
            DesktopStudioChoiceChip(
                label = curve.name.lowercase().replaceFirstChar { it.uppercase() },
                selected = cfg.fadeCurve == curve,
                onClick = { controller.updateSelectedClipAudio { it.copy(fadeCurve = curve) } },
                modifier = Modifier.weight(1f)
            )
        }
    }

    InspectorSlider("Tom (Pitch)", cfg.pitchSemitones, -12f..12f, "${cfg.pitchSemitones.roundToInt()} st", controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(pitchSemitones = v) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(-6f, -3f, 0f, 3f, 6f).forEach { st ->
            DesktopStudioChoiceChip(
                label = if (st > 0f) "+${st.toInt()}" else "${st.toInt()}",
                selected = abs(cfg.pitchSemitones - st) < 0.35f,
                onClick = { controller.updateSelectedClipAudio { it.copy(pitchSemitones = st) } },
                modifier = Modifier.weight(1f)
            )
        }
    }

    InspectorSlider("Balanço (Pan)", cfg.pan, -1f..1f, if (abs(cfg.pan) < 0.05f) "Centro" else "${(cfg.pan * 100).roundToInt()}%", controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(pan = v) }
    }

    Text("Equalizador 3 Bandas (DSP Real)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    val eqRows = AudioEqPreset.entries.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        eqRows.forEach { rowPresets ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowPresets.forEach { preset ->
                    DesktopStudioChoiceChip(
                        label = preset.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                        selected = cfg.eqPreset == preset,
                        onClick = { controller.applyEqPreset(preset) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
    InspectorSlider("Graves (140 Hz)", cfg.bassDb, -12f..12f, String.format(Locale.US, "%+.1f dB", cfg.bassDb), controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(bassDb = v, eqPreset = AudioEqPreset.FLAT) }
    }
    InspectorSlider("Médios (1 kHz)", cfg.midDb, -12f..12f, String.format(Locale.US, "%+.1f dB", cfg.midDb), controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(midDb = v, eqPreset = AudioEqPreset.FLAT) }
    }
    InspectorSlider("Agudos (6.5 kHz)", cfg.trebleDb, -12f..12f, String.format(Locale.US, "%+.1f dB", cfg.trebleDb), controller) { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(trebleDb = v, eqPreset = AudioEqPreset.FLAT) }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                    Text("Detector de Batidas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                if (cfg.beatMarkersMs.isNotEmpty()) {
                    Text("${cfg.beatMarkersMs.size} batidas", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFD54F), fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1.65f to "Suave", 1.35f to "Normal", 1.15f to "Intenso").forEach { (sens, lbl) ->
                    DesktopStudioChoiceChip(
                        label = lbl,
                        selected = abs(beatSensitivity - sens) < 0.05f,
                        onClick = { beatSensitivity = sens },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { controller.detectBeatsForSelectedClip(beatSensitivity) },
                    enabled = !state.isDetectingBeats,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isDetectingBeats) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Analisando...")
                    } else {
                        Text("Detectar Batidas")
                    }
                }
                if (cfg.beatMarkersMs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { controller.clearBeatsForSelectedClip() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Limpar")
                    }
                }
            }
        }
    }

    if (clip.kind == MediaKind.VIDEO) {
        OutlinedButton(
            onClick = { controller.extractAudioFromSelectedClip() },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Extrair Áudio para Faixa Separada")
        }
    }
}

@Composable
private fun InspectorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formatted: String,
    controller: DesktopStudioController,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(formatted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        DesktopStudioSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            onDragStart = { controller.beginTransientEdit() },
            onValueChangeFinished = { controller.commitTransientEdit() },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun formatSignedPercent(v: Float): String {
    val pct = (v * 100).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}

@Composable
private fun ProjectDetailsInspector(
    project: CalyProject,
    controller: DesktopStudioController
) {
    val (resW, resH) = project.aspectRatio.resolveDimensions(project.exportSettings.resolution.shortEdgePx)
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detalhes do Projeto",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "${project.aspectRatio.label} · ${project.frameRate} fps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = project.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectSpecTile(
                        label = "Resolução",
                        value = "${resW}x${resH}",
                        modifier = Modifier.weight(1f)
                    )
                    ProjectSpecTile(
                        label = "Duração",
                        value = formatDurationShort(project.totalDurationMs),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectSpecTile(
                        label = "Faixas",
                        value = "${project.tracks.size}",
                        modifier = Modifier.weight(1f)
                    )
                    ProjectSpecTile(
                        label = "Clipes",
                        value = "${project.clipCount}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = "Proporção do Canvas",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                DesktopSegmentedSelector(
                    options = AspectRatio.entries,
                    selected = project.aspectRatio,
                    labelOf = { it.label },
                    onSelect = { controller.setAspectRatio(it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Atalhos do Estúdio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ShortcutHintRow("Play / Pause", "Espaço")
                    ShortcutHintRow("Dividir na agulha", "Ctrl + B")
                    ShortcutHintRow("Duplicar clipe", "Ctrl + D")
                    ShortcutHintRow("Desfazer / Refazer", "Ctrl + Z / Y")
                    ShortcutHintRow("Avançar 1 quadro", "← / →")
                    ShortcutHintRow("Zoom na timeline", "Ctrl + Scroll")
                    ShortcutHintRow("Exportar MP4", "Ctrl + E")
                }
            }
        }
    }
}

@Composable
private fun ProjectSpecTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ShortcutHintRow(action: String, keys: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = action,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = keys,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}
