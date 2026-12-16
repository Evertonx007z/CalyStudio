package com.caly.studio.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.TextAlignment
import com.caly.studio.core.model.TextAnimationType
import com.caly.studio.core.model.TextFontStyle
import com.caly.studio.core.model.TextLoopAnimation
import com.caly.studio.core.model.TextStylePreset
import com.caly.studio.desktop.state.DesktopStudioController
import java.util.Locale
import kotlin.math.roundToInt

private enum class TextSubTab(val label: String) {
    CONTENT("Texto"),
    STYLE("Estilo"),
    EFFECTS("Efeitos"),
    ANIMATION("Animação")
}

private val TEXT_COLOR_PALETTE = listOf(
    0xFFFFFFFFL,
    0xFF000000L,
    0xFFFFEA00L,
    0xFF00F0FFL,
    0xFFFF3D5AL,
    0xFF7C4DFFL,
    0xFF69F0AEL,
    0xFFFF6D00L,
    0xFFFF2EE6L,
    0xFF2979FFL,
    0xFFD4AF37L,
    0xFF141824L
)

@Composable
fun DesktopTextInspectorSection(
    clip: Clip,
    controller: DesktopStudioController
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    var subTab by remember(clip.id) { mutableStateOf(TextSubTab.CONTENT) }
    var lastPreset by remember(clip.id) { mutableStateOf<TextStylePreset?>(null) }

    DisposableEffect(clip.id) {
        onDispose { controller.setTextInputFocused(false) }
    }

    DesktopSegmentedSelector(
        options = TextSubTab.entries,
        selected = subTab,
        labelOf = { it.label },
        onSelect = { subTab = it },
        modifier = Modifier.fillMaxWidth()
    )

    when (subTab) {
        TextSubTab.CONTENT -> {
            OutlinedTextField(
                value = cfg.text,
                onValueChange = { txt -> controller.updateSelectedClipText(recordHistory = false) { it.copy(text = txt) } },
                label = { Text("Conteúdo do texto") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { fs ->
                        controller.setTextInputFocused(fs.isFocused)
                        if (fs.isFocused) controller.beginTransientEdit() else controller.commitTransientEdit()
                    }
            )

            Text("Estilos Prontos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextStylePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = lastPreset == preset,
                        onClick = {
                            lastPreset = preset
                            controller.updateSelectedClipText { it.withPreset(preset) }
                        },
                        label = { Text(preset.label) }
                    )
                }
            }

            Text("Fonte", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                    val label = when (align) {
                        TextAlignment.LEFT -> "Esq."
                        TextAlignment.CENTER -> "Centro"
                        TextAlignment.RIGHT -> "Dir."
                    }
                    FilterChip(
                        selected = cfg.alignment == align,
                        onClick = { controller.updateSelectedClipText { it.copy(alignment = align) } },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        TextSubTab.STYLE -> {
            TextStudioSlider("Tamanho", cfg.fontSizeSp, 18f..140f, "${cfg.fontSizeSp.roundToInt()}pt", controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(fontSizeSp = v) }
            }
            TextStudioSlider("Peso da Fonte", cfg.fontWeight.toFloat(), 300f..900f, "${(cfg.fontWeight / 100) * 100}", controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(fontWeight = ((v / 100f).roundToInt() * 100).coerceIn(300, 900)) }
            }
            TextStudioSlider("Espaçamento", cfg.letterSpacingEm, -0.05f..0.45f, String.format(Locale.US, "%.2f", cfg.letterSpacingEm), controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(letterSpacingEm = v) }
            }
            TextStudioSlider("Altura de Linha", cfg.lineHeightMultiplier, 0.85f..2.0f, String.format(Locale.US, "%.2fx", cfg.lineHeightMultiplier), controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(lineHeightMultiplier = v) }
            }
            TextStudioSlider("Curva Arco", cfg.curveDegrees, -140f..140f, "${cfg.curveDegrees.roundToInt()}°", controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(curveDegrees = v) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = cfg.allCaps,
                    onClick = { controller.updateSelectedClipText { it.copy(allCaps = !it.allCaps) } },
                    label = { Text("MAIÚSCULAS") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = cfg.italic,
                    onClick = { controller.updateSelectedClipText { it.copy(italic = !it.italic) } },
                    label = { Text("Itálico") },
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Cor Principal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            ColorSwatchRow(selectedArgb = cfg.textColorArgb) { argb ->
                controller.updateSelectedClipText { it.copy(textColorArgb = argb) }
            }

            TextToggleRow("Gradiente", cfg.useGradient) { enabled ->
                controller.updateSelectedClipText { it.copy(useGradient = enabled) }
            }
            if (cfg.useGradient) {
                Text("2ª Cor do Gradiente", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ColorSwatchRow(selectedArgb = cfg.gradientEndColorArgb) { argb ->
                    controller.updateSelectedClipText { it.copy(gradientEndColorArgb = argb) }
                }
                TextStudioSlider("Ângulo do Gradiente", cfg.gradientAngleDeg, 0f..360f, "${cfg.gradientAngleDeg.roundToInt()}°", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(gradientAngleDeg = v) }
                }
            }
        }

        TextSubTab.EFFECTS -> {
            TextStudioSlider("Espessura do Contorno", cfg.strokeWidthDp, 0f..12f, "${cfg.strokeWidthDp.roundToInt()}px", controller) { v ->
                controller.updateSelectedClipText(recordHistory = false) { it.copy(strokeWidthDp = v) }
            }
            if (cfg.strokeWidthDp > 0.1f) {
                Text("Cor do Contorno", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ColorSwatchRow(selectedArgb = cfg.strokeColorArgb) { argb ->
                    controller.updateSelectedClipText { it.copy(strokeColorArgb = argb) }
                }
            }

            TextToggleRow("Sombra Projetada", cfg.shadowEnabled) { enabled ->
                controller.updateSelectedClipText { it.copy(shadowEnabled = enabled) }
            }
            if (cfg.shadowEnabled) {
                TextStudioSlider("Desfoque da Sombra", cfg.shadowBlurDp, 0f..32f, "${cfg.shadowBlurDp.roundToInt()}px", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(shadowBlurDp = v) }
                }
                TextStudioSlider("Deslocamento Y", cfg.shadowOffsetY, -24f..24f, "${cfg.shadowOffsetY.roundToInt()}px", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(shadowOffsetY = v) }
                }
            }

            TextToggleRow("Brilho Neon (Glow)", cfg.glowEnabled) { enabled ->
                controller.updateSelectedClipText { it.copy(glowEnabled = enabled) }
            }
            if (cfg.glowEnabled) {
                Text("Cor do Brilho", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ColorSwatchRow(selectedArgb = cfg.glowColorArgb) { argb ->
                    controller.updateSelectedClipText { it.copy(glowColorArgb = argb) }
                }
                TextStudioSlider("Raio do Glow", cfg.glowRadiusDp, 4f..42f, "${cfg.glowRadiusDp.roundToInt()}px", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(glowRadiusDp = v) }
                }
                TextStudioSlider("Intensidade Glow", cfg.glowIntensity, 0.2f..2.0f, "${(cfg.glowIntensity * 100).roundToInt()}%", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(glowIntensity = v) }
                }
            }

            TextToggleRow("Caixa de Fundo", cfg.bgEnabled) { enabled ->
                controller.updateSelectedClipText { it.copy(bgEnabled = enabled) }
            }
            if (cfg.bgEnabled) {
                Text("Cor da Caixa", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ColorSwatchRow(selectedArgb = cfg.bgColorArgb) { argb ->
                    controller.updateSelectedClipText { it.copy(bgColorArgb = argb) }
                }
                TextStudioSlider("Opacidade da Caixa", cfg.bgAlpha, 0.1f..1.0f, "${(cfg.bgAlpha * 100).roundToInt()}%", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(bgAlpha = v) }
                }
                TextStudioSlider("Raio da Borda", cfg.bgCornerRadiusDp, 0f..36f, "${cfg.bgCornerRadiusDp.roundToInt()}px", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(bgCornerRadiusDp = v) }
                }
            }
        }

        TextSubTab.ANIMATION -> {
            Text("Animação de Entrada (In)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextAnimationType.entries.forEach { anim ->
                    FilterChip(
                        selected = cfg.inAnimation == anim,
                        onClick = { controller.updateSelectedClipText { it.copy(inAnimation = anim) } },
                        label = { Text(anim.label) }
                    )
                }
            }
            if (cfg.inAnimation != TextAnimationType.NONE) {
                TextStudioSlider("Duração Entrada", cfg.inDurationMs.toFloat(), 150f..2500f, "${(cfg.inDurationMs / 100f).roundToInt() / 10f}s", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(inDurationMs = v.toLong()) }
                }
            }

            Text("Animação de Saída (Out)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextAnimationType.entries.forEach { anim ->
                    FilterChip(
                        selected = cfg.outAnimation == anim,
                        onClick = { controller.updateSelectedClipText { it.copy(outAnimation = anim) } },
                        label = { Text(anim.label) }
                    )
                }
            }
            if (cfg.outAnimation != TextAnimationType.NONE) {
                TextStudioSlider("Duração Saída", cfg.outDurationMs.toFloat(), 150f..2500f, "${(cfg.outDurationMs / 100f).roundToInt() / 10f}s", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(outDurationMs = v.toLong()) }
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
            if (cfg.loopAnimation != TextLoopAnimation.NONE) {
                TextStudioSlider("Velocidade Loop", cfg.loopSpeed, 0.25f..3.0f, String.format(Locale.US, "%.2fx", cfg.loopSpeed), controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(loopSpeed = v) }
                }
                TextStudioSlider("Intensidade Loop", cfg.loopIntensity, 0.2f..2.0f, "${(cfg.loopIntensity * 100).roundToInt()}%", controller) { v ->
                    controller.updateSelectedClipText(recordHistory = false) { it.copy(loopIntensity = v) }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selectedArgb: Long,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        TEXT_COLOR_PALETTE.forEach { argb ->
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.28f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

@Composable
private fun TextStudioSlider(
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

@Composable
private fun TextToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
