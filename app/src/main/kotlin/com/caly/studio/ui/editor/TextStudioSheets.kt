package com.caly.studio.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caly.studio.InspectorTab
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.ExpressiveSegmentedSelector
import com.caly.studio.core.designsystem.LocalStudioPreferences
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TextAlignment
import com.caly.studio.core.model.TextAnimationType
import com.caly.studio.core.model.TextFontStyle
import com.caly.studio.core.model.TextLoopAnimation
import com.caly.studio.core.model.TextStylePreset
import com.caly.studio.engine.shaders.CalyTextRenderer
import java.util.Locale
import kotlin.math.roundToInt

private val proTextPalette = listOf(
    0xFFFFFFFFL,
    0xFF0A0C10L,
    0xFF00E5FFL,
    0xFFFF2EE6L,
    0xFFFFEA00L,
    0xFFFF6D00L,
    0xFFFF3D5AL,
    0xFF69F0AEL,
    0xFF7C4DFFL,
    0xFF2979FFL,
    0xFFF7E7CEL,
    0xFF90A4AEL
)

@Composable
fun ExpressiveTextComposerBar(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onSwitchTab: (InspectorTab) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var hasUnsavedTyping by remember(clip.id) { mutableStateOf(false) }
    var fieldValue by remember(clip.id) {
        val initial = cfg.text
        val selection = if (initial == "Seu texto") {
            TextRange(0, initial.length)
        } else {
            TextRange(initial.length)
        }
        mutableStateOf(TextFieldValue(text = initial, selection = selection))
    }

    LaunchedEffect(cfg.text) {
        if (cfg.text != fieldValue.text) {
            fieldValue = TextFieldValue(text = cfg.text, selection = TextRange(cfg.text.length))
        }
    }

    LaunchedEffect(clip.id) {
        kotlinx.coroutines.delay(90L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    DisposableEffect(clip.id) {
        onDispose {
            if (hasUnsavedTyping) {
                onUpdateClip(true) { it }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 10.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ComposerQuickTabPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Estilos",
                        onClick = {
                            keyboardController?.hide()
                            onSwitchTab(InspectorTab.TEXT_PRESETS)
                        }
                    )
                    ComposerQuickTabPill(
                        icon = Icons.Rounded.FontDownload,
                        label = "Fonte",
                        onClick = {
                            keyboardController?.hide()
                            onSwitchTab(InspectorTab.TEXT_FONT)
                        }
                    )
                    ComposerQuickTabPill(
                        icon = Icons.Rounded.FormatColorText,
                        label = "Visual",
                        onClick = {
                            keyboardController?.hide()
                            onSwitchTab(InspectorTab.TEXT_STYLE)
                        }
                    )
                    ComposerQuickTabPill(
                        icon = Icons.Rounded.Animation,
                        label = "Animação",
                        onClick = {
                            keyboardController?.hide()
                            onSwitchTab(InspectorTab.TEXT_ANIMATION)
                        }
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (prefs.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            keyboardController?.hide()
                            onDone()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (fieldValue.text.isEmpty()) {
                            Text(
                                text = "Digite seu texto...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { next ->
                                fieldValue = next
                                hasUnsavedTyping = true
                                onUpdateClip(false) { c ->
                                    val current = c.textConfig ?: ClipTextConfig()
                                    c.copy(
                                        displayName = next.text.replace('\n', ' ').ifBlank { "Texto" },
                                        textConfig = current.copy(text = next.text)
                                    )
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (fieldValue.text.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable {
                                    fieldValue = TextFieldValue("")
                                    hasUnsavedTyping = true
                                    onUpdateClip(false) { c ->
                                        val current = c.textConfig ?: ClipTextConfig()
                                        c.copy(displayName = "Texto", textConfig = current.copy(text = ""))
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextIconToggleChip(
                    icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                    selected = cfg.alignment == TextAlignment.LEFT,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.LEFT)) }
                    },
                    modifier = Modifier.weight(1f)
                )
                TextIconToggleChip(
                    icon = Icons.Rounded.FormatAlignCenter,
                    selected = cfg.alignment == TextAlignment.CENTER,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.CENTER)) }
                    },
                    modifier = Modifier.weight(1f)
                )
                TextIconToggleChip(
                    icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                    selected = cfg.alignment == TextAlignment.RIGHT,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.RIGHT)) }
                    },
                    modifier = Modifier.weight(1f)
                )
                TextLabelToggleChip(
                    label = "AA",
                    selected = cfg.allCaps,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateClip(true) { c ->
                            val cur = c.textConfig ?: ClipTextConfig()
                            c.copy(textConfig = cur.copy(allCaps = !cur.allCaps))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                TextIconToggleChip(
                    icon = Icons.Rounded.FormatItalic,
                    selected = cfg.italic,
                    onClick = {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateClip(true) { c ->
                            val cur = c.textConfig ?: ClipTextConfig()
                            c.copy(textConfig = cur.copy(italic = !cur.italic))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ComposerQuickTabPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun TextEditInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    var hasUnsavedTyping by remember(clip.id) { mutableStateOf(false) }

    DisposableEffect(clip.id) {
        onDispose {
            if (hasUnsavedTyping) {
                onUpdateClip(true) { it }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = cfg.text,
            onValueChange = { typed ->
                hasUnsavedTyping = true
                onUpdateClip(false) { c ->
                    val current = c.textConfig ?: ClipTextConfig()
                    c.copy(
                        displayName = typed.replace('\n', ' ').ifBlank { "Texto" },
                        textConfig = current.copy(text = typed)
                    )
                }
            },
            placeholder = { Text("Digite seu texto...") },
            maxLines = 3,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextIconToggleChip(
                icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                selected = cfg.alignment == TextAlignment.LEFT,
                onClick = {
                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.LEFT)) }
                },
                modifier = Modifier.weight(1f)
            )
            TextIconToggleChip(
                icon = Icons.Rounded.FormatAlignCenter,
                selected = cfg.alignment == TextAlignment.CENTER,
                onClick = {
                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.CENTER)) }
                },
                modifier = Modifier.weight(1f)
            )
            TextIconToggleChip(
                icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                selected = cfg.alignment == TextAlignment.RIGHT,
                onClick = {
                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(alignment = TextAlignment.RIGHT)) }
                },
                modifier = Modifier.weight(1f)
            )
            TextLabelToggleChip(
                label = "AA",
                selected = cfg.allCaps,
                onClick = {
                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateClip(true) { c ->
                        val cur = c.textConfig ?: ClipTextConfig()
                        c.copy(textConfig = cur.copy(allCaps = !cur.allCaps))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            TextIconToggleChip(
                icon = Icons.Rounded.FormatItalic,
                selected = cfg.italic,
                onClick = {
                    if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateClip(true) { c ->
                        val cur = c.textConfig ?: ClipTextConfig()
                        c.copy(textConfig = cur.copy(italic = !cur.italic))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun TextPresetsInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onTriggerAnimPreview: () -> Unit = {}
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TextStylePreset.entries.forEach { preset ->
            val previewClip = remember(preset) {
                val presetCfg = ClipTextConfig(text = "Aa").withPreset(preset).copy(
                    fontSizeSp = 128f,
                    inAnimation = TextAnimationType.NONE,
                    outAnimation = TextAnimationType.NONE,
                    loopAnimation = TextLoopAnimation.NONE
                )
                Clip(
                    id = "preset_${preset.name}",
                    mediaUri = "caly://text/preset",
                    displayName = preset.label,
                    kind = MediaKind.TEXT,
                    startPositionMs = 0L,
                    trimEndMs = 3_000L,
                    sourceDurationMs = 3_000L,
                    textConfig = presetCfg
                )
            }
            val isMatch = cfg.inAnimation == previewClip.textConfig?.inAnimation &&
                cfg.fontStyle == previewClip.textConfig?.fontStyle &&
                cfg.glowEnabled == previewClip.textConfig?.glowEnabled &&
                cfg.useGradient == previewClip.textConfig?.useGradient &&
                cfg.bgEnabled == previewClip.textConfig?.bgEnabled

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0E1117),
                border = BorderStroke(
                    width = if (isMatch) 2.dp else 1.dp,
                    color = if (isMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .width(96.dp)
                    .height(86.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onUpdateClip(true) { c ->
                            val cur = c.textConfig ?: ClipTextConfig()
                            c.copy(textConfig = cur.withPreset(preset))
                        }
                        onTriggerAnimPreview()
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        drawIntoCanvas { canvas ->
                            CalyTextRenderer.drawTextClip(
                                canvas = canvas.nativeCanvas,
                                clip = previewClip,
                                localMs = 1_500L,
                                canvasWidth = size.width,
                                canvasHeight = size.height
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextFontInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onPickCustomFont: () -> Unit
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    var metricTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (!cfg.customFontPath.isNullOrBlank()) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPickCustomFont)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = cfg.customFontName?.take(14) ?: "Importar .ttf",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1
                    )
                    if (!cfg.customFontPath.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable {
                                    onUpdateClip(true) { c ->
                                        val cur = c.textConfig ?: ClipTextConfig()
                                        c.copy(textConfig = cur.copy(customFontPath = null, customFontName = null))
                                    }
                                }
                        )
                    }
                }
            }

            TextFontStyle.entries.forEach { style ->
                val selected = cfg.customFontPath.isNullOrBlank() && cfg.fontStyle == style
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateClip(true) { c ->
                                val cur = c.textConfig ?: ClipTextConfig()
                                c.copy(textConfig = cur.copy(fontStyle = style, customFontPath = null, customFontName = null))
                            }
                        }
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }

        val metricOptions = listOf("Tamanho", "Peso", "Espaço", "Linha", "Curva")
        ExpressiveSegmentedSelector(
            options = metricOptions.indices.toList(),
            selected = metricTab,
            labelOf = { metricOptions[it] },
            onSelect = { metricTab = it }
        )

        when (metricTab) {
            0 -> TextParamSlider(
                label = "Tamanho",
                valueText = "${cfg.fontSizeSp.roundToInt()} pt",
                value = cfg.fontSizeSp,
                range = 18f..140f,
                onChange = { v, commit ->
                    onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(fontSizeSp = v)) }
                }
            )
            1 -> TextParamSlider(
                label = "Peso da Fonte",
                valueText = "${cfg.fontWeight}",
                value = cfg.fontWeight.toFloat(),
                range = 300f..900f,
                onChange = { v, commit ->
                    val snapped = ((v / 100f).roundToInt() * 100).coerceIn(300, 900)
                    onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(fontWeight = snapped)) }
                }
            )
            2 -> TextParamSlider(
                label = "Tracking (Letras)",
                valueText = String.format(Locale.US, "%+.2f", cfg.letterSpacingEm),
                value = cfg.letterSpacingEm,
                range = -0.08f..0.48f,
                onChange = { v, commit ->
                    onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(letterSpacingEm = v)) }
                }
            )
            3 -> TextParamSlider(
                label = "Altura da Linha",
                valueText = String.format(Locale.US, "%.2fx", cfg.lineHeightMultiplier),
                value = cfg.lineHeightMultiplier,
                range = 0.85f..2.0f,
                onChange = { v, commit ->
                    onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(lineHeightMultiplier = v)) }
                }
            )
            else -> TextParamSlider(
                label = "Curva / Arco",
                valueText = "${cfg.curveDegrees.roundToInt()}°",
                value = cfg.curveDegrees,
                range = -160f..160f,
                onChange = { v, commit ->
                    val snapped = if (kotlin.math.abs(v) < 6f) 0f else v
                    onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(curveDegrees = snapped)) }
                }
            )
        }
    }
}

@Composable
internal fun TextStyleInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    var styleTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val styleOptions = listOf("Cor", "Borda", "Sombra", "Glow", "Fundo")
        ExpressiveSegmentedSelector(
            options = styleOptions.indices.toList(),
            selected = styleTab,
            labelOf = { styleOptions[it] },
            onSelect = { styleTab = it }
        )

        AnimatedContent(
            targetState = styleTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "textStyleSub"
        ) { tab ->
            when (tab) {
                0 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorSwatchStrip(
                        selectedArgb = cfg.textColorArgb,
                        onPick = { col ->
                            onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(textColorArgb = col)) }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gradiente 2 Cores",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = cfg.useGradient,
                            onCheckedChange = { enabled ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(useGradient = enabled)) }
                            }
                        )
                    }
                    if (cfg.useGradient) {
                        ColorSwatchStrip(
                            selectedArgb = cfg.gradientEndColorArgb,
                            onPick = { col ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(gradientEndColorArgb = col)) }
                            }
                        )
                        TextParamSlider(
                            label = "Ângulo",
                            valueText = "${cfg.gradientAngleDeg.roundToInt()}°",
                            value = cfg.gradientAngleDeg,
                            range = 0f..360f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(gradientAngleDeg = v)) }
                            }
                        )
                    }
                }
                1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextParamSlider(
                        label = "Espessura do Contorno",
                        valueText = String.format(Locale.US, "%.1f", cfg.strokeWidthDp),
                        value = cfg.strokeWidthDp,
                        range = 0f..9f,
                        onChange = { v, commit ->
                            onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(strokeWidthDp = v)) }
                        }
                    )
                    ColorSwatchStrip(
                        selectedArgb = cfg.strokeColorArgb,
                        onPick = { col ->
                            onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(strokeColorArgb = col)) }
                        }
                    )
                }
                2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sombra Projetada", style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = cfg.shadowEnabled,
                            onCheckedChange = { on ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(shadowEnabled = on)) }
                            }
                        )
                    }
                    if (cfg.shadowEnabled) {
                        TextParamSlider(
                            label = "Desfoque",
                            valueText = "${cfg.shadowBlurDp.roundToInt()}",
                            value = cfg.shadowBlurDp,
                            range = 0f..32f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(shadowBlurDp = v)) }
                            }
                        )
                        TextParamSlider(
                            label = "Distância Y",
                            valueText = "${cfg.shadowOffsetY.roundToInt()}",
                            value = cfg.shadowOffsetY,
                            range = -16f..20f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(shadowOffsetY = v)) }
                            }
                        )
                    }
                }
                3 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Neon Deep Glow", style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = cfg.glowEnabled,
                            onCheckedChange = { on ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(glowEnabled = on)) }
                            }
                        )
                    }
                    if (cfg.glowEnabled) {
                        ColorSwatchStrip(
                            selectedArgb = cfg.glowColorArgb,
                            onPick = { col ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(glowColorArgb = col)) }
                            }
                        )
                        TextParamSlider(
                            label = "Raio do Brilho",
                            valueText = "${cfg.glowRadiusDp.roundToInt()}",
                            value = cfg.glowRadiusDp,
                            range = 4f..42f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(glowRadiusDp = v)) }
                            }
                        )
                        TextParamSlider(
                            label = "Intensidade",
                            valueText = "${(cfg.glowIntensity * 100).roundToInt()}%",
                            value = cfg.glowIntensity,
                            range = 0.25f..2.0f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(glowIntensity = v)) }
                            }
                        )
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Caixa / Fundo", style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = cfg.bgEnabled,
                            onCheckedChange = { on ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(bgEnabled = on)) }
                            }
                        )
                    }
                    if (cfg.bgEnabled) {
                        ColorSwatchStrip(
                            selectedArgb = cfg.bgColorArgb,
                            onPick = { col ->
                                onUpdateClip(true) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(bgColorArgb = col)) }
                            }
                        )
                        TextParamSlider(
                            label = "Opacidade",
                            valueText = "${(cfg.bgAlpha * 100).roundToInt()}%",
                            value = cfg.bgAlpha,
                            range = 0.15f..1.0f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(bgAlpha = v)) }
                            }
                        )
                        TextParamSlider(
                            label = "Arredondamento",
                            valueText = "${cfg.bgCornerRadiusDp.roundToInt()}",
                            value = cfg.bgCornerRadiusDp,
                            range = 0f..36f,
                            onChange = { v, commit ->
                                onUpdateClip(commit) { c -> c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(bgCornerRadiusDp = v)) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextAnimationInspectorBody(
    clip: Clip,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onTriggerAnimPreview: () -> Unit = {}
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    var animTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val animOptions = listOf("Entrada", "Saída", "Loop")
        ExpressiveSegmentedSelector(
            options = animOptions.indices.toList(),
            selected = animTab,
            labelOf = { animOptions[it] },
            onSelect = { animTab = it }
        )

        when (animTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextAnimationType.entries.forEach { anim ->
                        val selected = cfg.inAnimation == anim
                        AnimationOptionPill(
                            label = anim.label,
                            selected = selected,
                            onClick = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateClip(true) { c ->
                                    c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(inAnimation = anim))
                                }
                                onTriggerAnimPreview()
                            }
                        )
                    }
                }
                if (cfg.inAnimation != TextAnimationType.NONE) {
                    TextParamSlider(
                        label = "Duração da Entrada",
                        valueText = String.format(Locale.US, "%.2fs", cfg.inDurationMs / 1000f),
                        value = cfg.inDurationMs.toFloat(),
                        range = 150f..2500f,
                        onChange = { v, commit ->
                            onUpdateClip(commit) { c ->
                                c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(inDurationMs = v.toLong()))
                            }
                        }
                    )
                }
            }
            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextAnimationType.entries.forEach { anim ->
                        val selected = cfg.outAnimation == anim
                        AnimationOptionPill(
                            label = anim.label,
                            selected = selected,
                            onClick = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateClip(true) { c ->
                                    c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(outAnimation = anim))
                                }
                                onTriggerAnimPreview()
                            }
                        )
                    }
                }
                if (cfg.outAnimation != TextAnimationType.NONE) {
                    TextParamSlider(
                        label = "Duração da Saída",
                        valueText = String.format(Locale.US, "%.2fs", cfg.outDurationMs / 1000f),
                        value = cfg.outDurationMs.toFloat(),
                        range = 150f..2500f,
                        onChange = { v, commit ->
                            onUpdateClip(commit) { c ->
                                c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(outDurationMs = v.toLong()))
                            }
                        }
                    )
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextLoopAnimation.entries.forEach { loop ->
                        val selected = cfg.loopAnimation == loop
                        AnimationOptionPill(
                            label = loop.label,
                            selected = selected,
                            onClick = {
                                if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateClip(true) { c ->
                                    c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(loopAnimation = loop))
                                }
                                onTriggerAnimPreview()
                            }
                        )
                    }
                }
                if (cfg.loopAnimation != TextLoopAnimation.NONE) {
                    TextParamSlider(
                        label = "Velocidade",
                        valueText = String.format(Locale.US, "%.1fx", cfg.loopSpeed),
                        value = cfg.loopSpeed,
                        range = 0.3f..3.0f,
                        onChange = { v, commit ->
                            onUpdateClip(commit) { c ->
                                c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(loopSpeed = v))
                            }
                        }
                    )
                    TextParamSlider(
                        label = "Intensidade",
                        valueText = "${(cfg.loopIntensity * 100).roundToInt()}%",
                        value = cfg.loopIntensity,
                        range = 0.2f..2.0f,
                        onChange = { v, commit ->
                            onUpdateClip(commit) { c ->
                                c.copy(textConfig = (c.textConfig ?: ClipTextConfig()).copy(loopIntensity = v))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimationOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val corner by animateDpAsState(
        targetValue = if (selected) 12.dp else 18.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "animPillCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "animPillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "animPillFg"
    )

    Surface(
        shape = RoundedCornerShape(corner.coerceAtLeast(4.dp)),
        color = bg,
        modifier = Modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(4.dp)))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun ColorSwatchStrip(
    selectedArgb: Long,
    onPick: (Long) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        proTextPalette.forEach { argb ->
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(if (selected) 32.dp else 28.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.28f),
                        shape = CircleShape
                    )
                    .clickable {
                        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPick(argb)
                    }
            )
        }
    }
}

@Composable
private fun TextParamSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange(it, false) },
            onValueChangeFinished = { onChange(value.coerceIn(range.start, range.endInclusive), true) },
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TextIconToggleChip(
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TextLabelToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
