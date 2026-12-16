package com.caly.studio.desktop.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.caly.studio.core.model.AudioEqPreset
import com.caly.studio.core.model.BezierEasing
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
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Inspetor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Selecione um clipe na linha do tempo para ajustar cor, movimento, texto, áudio ou IA.",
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

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { controller.setInspectorTab(tab) }
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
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
                        DesktopInspectorTab.AUDIO -> AudioInspectorSection(clip, localMs, controller)
                        DesktopInspectorTab.TEXT -> TextInspectorSection(clip, controller)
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

    InspectorSlider("Escala", tr.scale, 0.15f..3.5f, "${(tr.scale * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipTransform { it.copy(scale = v) }
    }
    InspectorSlider("Posição X", tr.translationX, -1.2f..1.2f, "${(tr.translationX * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipTransform { it.copy(translationX = v) }
    }
    InspectorSlider("Posição Y", tr.translationY, -1.2f..1.2f, "${(tr.translationY * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipTransform { it.copy(translationY = v) }
    }
    InspectorSlider("Rotação", tr.rotationDegrees, -180f..180f, "${tr.rotationDegrees.roundToInt()}°") { v ->
        controller.updateSelectedClipTransform { it.copy(rotationDegrees = v) }
    }
    InspectorSlider("Opacidade", tr.opacity, 0f..1f, "${(tr.opacity * 100).roundToInt()}%") { v ->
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
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Ajuste de Cor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = { controller.updateSelectedClipColor(recordHistory = true) { ClipColorGrade() } }) {
            Text("Resetar")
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
            FilterChip(
                selected = false,
                onClick = { controller.updateSelectedClipColor(recordHistory = true) { preset } },
                label = { Text(label) }
            )
        }
    }

    InspectorSlider("Exposição", grade.exposure, -1f..1f, formatSignedPercent(grade.exposure)) { v ->
        controller.updateSelectedClipColor { it.copy(exposure = v) }
    }
    InspectorSlider("Contraste", grade.contrast, -1f..1f, formatSignedPercent(grade.contrast)) { v ->
        controller.updateSelectedClipColor { it.copy(contrast = v) }
    }
    InspectorSlider("Saturação", grade.saturation, -1f..1f, formatSignedPercent(grade.saturation)) { v ->
        controller.updateSelectedClipColor { it.copy(saturation = v) }
    }
    InspectorSlider("Temperatura", grade.temperature, -1f..1f, formatSignedPercent(grade.temperature)) { v ->
        controller.updateSelectedClipColor { it.copy(temperature = v) }
    }
    InspectorSlider("Vinheta", grade.vignette, 0f..1f, "${(grade.vignette * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipColor { it.copy(vignette = v) }
    }
}

@Composable
private fun SpeedInspectorSection(
    clip: Clip,
    controller: DesktopStudioController
) {
    Text("Velocidade do Clipe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    InspectorSlider("Velocidade", clip.speed, 0.25f..4f, String.format(Locale.US, "%.2fx", clip.speed)) { v ->
        controller.updateSelectedClipSpeed(v)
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

@Composable
private fun KeyframeInspectorSection(
    clip: Clip,
    localMs: Long,
    controller: DesktopStudioController
) {
    val allProps = setOf(
        AnimatableProperty.SCALE,
        AnimatableProperty.POS_X,
        AnimatableProperty.POS_Y,
        AnimatableProperty.ROTATION,
        AnimatableProperty.OPACITY
    )
    val easing = clip.activeSegmentEasingAt(localMs)
    val kfs = clip.allKeyframeTimestampsMs()
    val hasKfNow = clip.hasKeyframeAt(localMs)

    Text("Animação e Curvas Bezier", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { controller.jumpToAdjacentKeyframe(next = false) }) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Anterior")
        }
        Button(
            onClick = { controller.toggleKeyframeAtPlayhead(allProps) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (hasKfNow) "Remover Keyframe" else "Adicionar Keyframe")
        }
        IconButton(onClick = { controller.jumpToAdjacentKeyframe(next = true) }) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo")
        }
    }

    Text(
        text = "${kfs.size} ponto(s) de animação neste clipe",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    BezierGraphEditor(
        easing = easing,
        onEasingChange = { controller.updateKeyframeEasing(it) }
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val presets = listOf(
            "Linear" to BezierEasing.LINEAR,
            "Suave" to BezierEasing.EASE_IN_OUT,
            "Rápido" to BezierEasing.SNAPPY,
            "Elástico" to BezierEasing.OVERSHOOT,
            "Expressivo" to BezierEasing.EXPRESSIVE
        )
        presets.forEach { (label, preset) ->
            FilterChip(
                selected = false,
                onClick = { controller.updateKeyframeEasing(preset) },
                label = { Text(label) }
            )
        }
    }

    if (kfs.isNotEmpty()) {
        TextButton(onClick = { controller.clearSelectedClipKeyframes() }) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Limpar todos os keyframes", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun BezierGraphEditor(
    easing: BezierEasing,
    onEasingChange: (BezierEasing) -> Unit
) {
    var activeHandle by remember { mutableStateOf(0) }
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, grid),
        modifier = Modifier.fillMaxWidth().height(150.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .pointerInput(easing) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val p1 = Offset(easing.x1.coerceIn(0f, 1f) * w, (1f - easing.y1.coerceIn(-0.4f, 1.4f)) * h)
                            val p2 = Offset(easing.x2.coerceIn(0f, 1f) * w, (1f - easing.y2.coerceIn(-0.4f, 1.4f)) * h)
                            val d1 = (offset - p1).getDistance()
                            val d2 = (offset - p2).getDistance()
                            activeHandle = if (d1 <= d2) 1 else 2
                        },
                        onDragEnd = { activeHandle = 0 }
                    ) { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val nx = (change.position.x / w).coerceIn(0f, 1f)
                        val ny = (1f - change.position.y / h).coerceIn(-0.35f, 1.45f)
                        if (activeHandle == 1) {
                            onEasingChange(easing.copy(x1 = nx, y1 = ny))
                        } else if (activeHandle == 2) {
                            onEasingChange(easing.copy(x2 = nx, y2 = ny))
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

            drawLine(tertiary.copy(alpha = 0.6f), p0, p1, 2f)
            drawLine(tertiary.copy(alpha = 0.6f), p3, p2, 2f)

            val path = Path().apply {
                moveTo(p0.x, p0.y)
                cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
            }
            drawPath(path, primary, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            drawCircle(tertiary, radius = 7f, center = p1)
            drawCircle(tertiary, radius = 7f, center = p2)
        }
    }
}

@Composable
private fun AudioInspectorSection(
    clip: Clip,
    localMs: Long,
    controller: DesktopStudioController
) {
    val cfg = clip.audioConfig
    val vol = clip.evaluateVolumeAt(localMs)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Áudio e Equalizador", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        IconButton(onClick = { controller.toggleSelectedClipMute() }, modifier = Modifier.size(30.dp)) {
            Icon(
                if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Silenciar",
                tint = if (clip.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }

    InspectorSlider("Volume", vol, 0f..2f, "${(vol * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipVolume(v)
    }

    InspectorSlider("Fade In", cfg.fadeInMs.toFloat(), 0f..5000f, "${(cfg.fadeInMs / 100f).roundToInt() / 10f}s") { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(fadeInMs = v.toLong()) }
    }
    InspectorSlider("Fade Out", cfg.fadeOutMs.toFloat(), 0f..5000f, "${(cfg.fadeOutMs / 100f).roundToInt() / 10f}s") { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(fadeOutMs = v.toLong()) }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        FadeCurve.entries.forEach { curve ->
            FilterChip(
                selected = cfg.fadeCurve == curve,
                onClick = { controller.updateSelectedClipAudio { it.copy(fadeCurve = curve) } },
                label = { Text(curve.name.lowercase().replaceFirstChar { it.uppercase() }) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    InspectorSlider("Tom (Pitch)", cfg.pitchSemitones, -12f..12f, "${cfg.pitchSemitones.roundToInt()} st") { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(pitchSemitones = v) }
    }
    InspectorSlider("Balanço (Pan)", cfg.pan, -1f..1f, if (abs(cfg.pan) < 0.05f) "Centro" else "${(cfg.pan * 100).roundToInt()}%") { v ->
        controller.updateSelectedClipAudio(recordHistory = false) { it.copy(pan = v) }
    }

    Text("Equalizador Rápido", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AudioEqPreset.entries.forEach { preset ->
            FilterChip(
                selected = cfg.eqPreset == preset,
                onClick = { controller.applyEqPreset(preset) },
                label = { Text(preset.name.replace('_', ' ')) }
            )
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
private fun TextInspectorSection(
    clip: Clip,
    controller: DesktopStudioController
) {
    val cfg = clip.textConfig ?: ClipTextConfig()

    OutlinedTextField(
        value = cfg.text,
        onValueChange = { txt -> controller.updateSelectedClipText(recordHistory = false) { it.copy(text = txt) } },
        label = { Text("Conteúdo do texto") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )

    Text("Estilos Prontos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextStylePreset.entries.forEach { preset ->
            FilterChip(
                selected = false,
                onClick = { controller.updateSelectedClipText { it.withPreset(preset) } },
                label = { Text(preset.label) }
            )
        }
    }

    Text("Fonte e Alinhamento", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextFontStyle.entries.forEach { style ->
            FilterChip(
                selected = cfg.fontStyle == style && cfg.customFontPath == null,
                onClick = { controller.updateSelectedClipText { it.copy(fontStyle = style, customFontPath = null, customFontName = null) } },
                label = { Text(style.label) }
            )
        }
    }

    OutlinedButton(
        onClick = { DesktopFilePicker.pickCustomFontFile()?.let { controller.importCustomFontForSelectedText(it) } },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(cfg.customFontName?.let { "Fonte: $it" } ?: "Importar Fonte (.ttf / .otf)")
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        TextAlignment.entries.forEach { align ->
            FilterChip(
                selected = cfg.alignment == align,
                onClick = { controller.updateSelectedClipText { it.copy(alignment = align) } },
                label = { Text(align.name) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    InspectorSlider("Tamanho", cfg.fontSizeSp, 18f..120f, "${cfg.fontSizeSp.roundToInt()}pt") { v ->
        controller.updateSelectedClipText(recordHistory = false) { it.copy(fontSizeSp = v) }
    }
    InspectorSlider("Espaçamento", cfg.letterSpacingEm, -0.05f..0.45f, String.format(Locale.US, "%.2f", cfg.letterSpacingEm)) { v ->
        controller.updateSelectedClipText(recordHistory = false) { it.copy(letterSpacingEm = v) }
    }
    InspectorSlider("Curva Arco", cfg.curveDegrees, -140f..140f, "${cfg.curveDegrees.roundToInt()}°") { v ->
        controller.updateSelectedClipText(recordHistory = false) { it.copy(curveDegrees = v) }
    }

    Text("Cor do Texto", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    val palette = listOf(0xFFFFFFFFL, 0xFF000000L, 0xFFFFEA00L, 0xFF00F0FFL, 0xFFFF3D5AL, 0xFF7C4DFFL, 0xFF69F0AEL, 0xFFFF6D00L)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        palette.forEach { argb ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .clickable { controller.updateSelectedClipText { it.copy(textColorArgb = argb) } }
            )
        }
    }

    InspectorToggleRow("Gradiente", cfg.useGradient) { enabled ->
        controller.updateSelectedClipText { it.copy(useGradient = enabled) }
    }
    InspectorSlider("Contorno", cfg.strokeWidthDp, 0f..10f, "${cfg.strokeWidthDp.roundToInt()}px") { v ->
        controller.updateSelectedClipText(recordHistory = false) { it.copy(strokeWidthDp = v) }
    }
    InspectorToggleRow("Brilho Neon (Glow)", cfg.glowEnabled) { enabled ->
        controller.updateSelectedClipText { it.copy(glowEnabled = enabled) }
    }
    InspectorToggleRow("Caixa de Fundo", cfg.bgEnabled) { enabled ->
        controller.updateSelectedClipText { it.copy(bgEnabled = enabled) }
    }

    Text("Animação de Entrada", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextAnimationType.entries.forEach { anim ->
            FilterChip(
                selected = cfg.inAnimation == anim,
                onClick = { controller.updateSelectedClipText { it.copy(inAnimation = anim) } },
                label = { Text(anim.label) }
            )
        }
    }

    Text("Animação Contínua (Loop)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextLoopAnimation.entries.forEach { loop ->
            FilterChip(
                selected = cfg.loopAnimation == loop,
                onClick = { controller.updateSelectedClipText { it.copy(loopAnimation = loop) } },
                label = { Text(loop.label) }
            )
        }
    }
}

@Composable
private fun InspectorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formatted: String,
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
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun InspectorToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatSignedPercent(v: Float): String {
    val pct = (v * 100).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}
