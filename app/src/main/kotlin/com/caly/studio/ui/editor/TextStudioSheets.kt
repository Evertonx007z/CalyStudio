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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.SpaceBar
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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

private data class VisualEffectPreset(
    val id: String,
    val label: String,
    val apply: (ClipTextConfig) -> ClipTextConfig
)

private val visualEffectPresets = listOf(
    VisualEffectPreset("clean", "Limpo") { c ->
        c.copy(
            useGradient = false,
            textColorArgb = 0xFFFFFFFFL,
            strokeWidthDp = 0f,
            shadowEnabled = true,
            shadowColorArgb = 0xAA000000L,
            shadowBlurDp = 8f,
            shadowOffsetX = 0f,
            shadowOffsetY = 3f,
            glowEnabled = false,
            bgEnabled = false
        )
    },
    VisualEffectPreset("neon_cyan", "Neon Ciano") { c ->
        c.copy(
            useGradient = false,
            textColorArgb = 0xFFE0FCFFL,
            strokeWidthDp = 1.5f,
            strokeColorArgb = 0xFF00E5FFL,
            shadowEnabled = false,
            glowEnabled = true,
            glowColorArgb = 0xFF00E5FFL,
            glowRadiusDp = 24f,
            glowIntensity = 1.45f,
            bgEnabled = false
        )
    },
    VisualEffectPreset("neon_pink", "Neon Pink") { c ->
        c.copy(
            useGradient = true,
            textColorArgb = 0xFFFFB3F6L,
            gradientEndColorArgb = 0xFFFF2EE6L,
            gradientAngleDeg = 90f,
            strokeWidthDp = 1.2f,
            strokeColorArgb = 0xFFFFFFFFL,
            shadowEnabled = false,
            glowEnabled = true,
            glowColorArgb = 0xFFFF2EE6L,
            glowRadiusDp = 26f,
            glowIntensity = 1.45f,
            bgEnabled = false
        )
    },
    VisualEffectPreset("fire", "Fogo") { c ->
        c.copy(
            useGradient = true,
            textColorArgb = 0xFFFFEA00L,
            gradientEndColorArgb = 0xFFFF3D5AL,
            gradientAngleDeg = 90f,
            strokeWidthDp = 2.0f,
            strokeColorArgb = 0xFF2B070BL,
            shadowEnabled = false,
            glowEnabled = true,
            glowColorArgb = 0xFFFF6D00L,
            glowRadiusDp = 20f,
            glowIntensity = 1.2f,
            bgEnabled = false
        )
    },
    VisualEffectPreset("chrome", "Cromo") { c ->
        c.copy(
            useGradient = true,
            textColorArgb = 0xFFFFFFFFL,
            gradientEndColorArgb = 0xFF78909CL,
            gradientAngleDeg = 90f,
            strokeWidthDp = 1.8f,
            strokeColorArgb = 0xFF101820L,
            shadowEnabled = true,
            shadowColorArgb = 0xCC000000L,
            shadowBlurDp = 10f,
            shadowOffsetX = 0f,
            shadowOffsetY = 5f,
            glowEnabled = false,
            bgEnabled = false
        )
    },
    VisualEffectPreset("hq_bold", "HQ Bold") { c ->
        c.copy(
            useGradient = false,
            textColorArgb = 0xFFFFEA00L,
            strokeWidthDp = 4.5f,
            strokeColorArgb = 0xFF080A0FL,
            shadowEnabled = true,
            shadowColorArgb = 0xFF000000L,
            shadowBlurDp = 1f,
            shadowOffsetX = 4f,
            shadowOffsetY = 6f,
            glowEnabled = false,
            bgEnabled = false
        )
    },
    VisualEffectPreset("shadow_3d", "Sombra 3D") { c ->
        c.copy(
            useGradient = false,
            textColorArgb = 0xFFFFFFFFL,
            strokeWidthDp = 2.0f,
            strokeColorArgb = 0xFF1A1E28L,
            shadowEnabled = true,
            shadowColorArgb = 0xFF00E5FFL,
            shadowBlurDp = 2f,
            shadowOffsetX = 6f,
            shadowOffsetY = 8f,
            glowEnabled = false,
            bgEnabled = false
        )
    },
    VisualEffectPreset("glass_box", "Caixa Vidro") { c ->
        c.copy(
            useGradient = false,
            textColorArgb = 0xFFFFFFFFL,
            strokeWidthDp = 0f,
            shadowEnabled = false,
            glowEnabled = false,
            bgEnabled = true,
            bgColorArgb = 0xFF0E121AL,
            bgAlpha = 0.80f,
            bgCornerRadiusDp = 14f,
            bgPaddingH = 20f,
            bgPaddingV = 10f
        )
    }
)

@Composable
internal fun TextPresetsInspectorBody(
    clip: Clip,
    isPlaying: Boolean = false,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onTriggerAnimPreview: () -> Unit = {}
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    val sharedClockMs = remember { mutableLongStateOf(900L) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) return@LaunchedEffect
        val startNs = System.nanoTime()
        while (isActive) {
            sharedClockMs.longValue = (System.nanoTime() - startNs) / 1_000_000L
            delay(33L)
        }
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(TextStylePreset.entries, key = { it.name }) { preset ->
            val targetCfg = remember(preset) { ClipTextConfig(text = "Caly").withPreset(preset) }
            val previewClip = remember(preset) {
                val demoText = if (targetCfg.inAnimation == TextAnimationType.KINETIC_WORD_POP) "Caly Pro" else "Caly"
                val presetCfg = targetCfg.copy(
                    text = demoText,
                    fontSizeSp = if (demoText.length > 5) 92f else 112f,
                    inDurationMs = 760L,
                    outAnimation = TextAnimationType.NONE
                )
                Clip(
                    id = "preset_${preset.name}",
                    mediaUri = "caly://text/preset",
                    displayName = preset.label,
                    kind = MediaKind.TEXT,
                    startPositionMs = 0L,
                    trimEndMs = 2_200L,
                    sourceDurationMs = 2_200L,
                    textConfig = presetCfg
                )
            }
            val isMatch = cfg.inAnimation == targetCfg.inAnimation &&
                cfg.fontStyle == targetCfg.fontStyle &&
                cfg.glowEnabled == targetCfg.glowEnabled &&
                cfg.useGradient == targetCfg.useGradient &&
                cfg.bgEnabled == targetCfg.bgEnabled

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0E1117),
                border = BorderStroke(
                    width = if (isMatch) 2.dp else 1.dp,
                    color = if (isMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .width(98.dp)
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
                            .clipToBounds()
                    ) {
                        val cycleMs = sharedClockMs.longValue % 2_200L
                        drawIntoCanvas { canvas ->
                            CalyTextRenderer.drawTextClip(
                                canvas = canvas.nativeCanvas,
                                clip = previewClip,
                                localMs = cycleMs,
                                canvasWidth = size.width,
                                canvasHeight = size.height
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                            )
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isMatch) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "import_custom_font") {
                val hasCustom = !cfg.customFontPath.isNullOrBlank()
                val customPreviewClip = remember(cfg.customFontPath) {
                    if (!hasCustom) null else Clip(
                        id = "font_custom",
                        mediaUri = "caly://text/font",
                        displayName = cfg.customFontName ?: "Custom",
                        kind = MediaKind.TEXT,
                        startPositionMs = 0L,
                        trimEndMs = 2_000L,
                        sourceDurationMs = 2_000L,
                        textConfig = ClipTextConfig(
                            text = "Aa",
                            customFontPath = cfg.customFontPath,
                            customFontName = cfg.customFontName,
                            fontSizeSp = 155f,
                            shadowEnabled = false,
                            inAnimation = TextAnimationType.NONE,
                            outAnimation = TextAnimationType.NONE
                        )
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasCustom) Color(0xFF0E1117) else MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(
                        width = if (hasCustom) 2.dp else 1.dp,
                        color = if (hasCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .width(92.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onPickCustomFont)
                ) {
                    if (hasCustom && customPreviewClip != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clipToBounds()
                                ) {
                                    drawIntoCanvas { canvas ->
                                        CalyTextRenderer.drawTextClip(
                                            canvas = canvas.nativeCanvas,
                                            clip = customPreviewClip,
                                            localMs = 500L,
                                            canvasWidth = size.width,
                                            canvasHeight = size.height,
                                            bypassInOutAnimation = true
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 4.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cfg.customFontName?.take(12) ?: "Fonte",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onUpdateClip(true) { c ->
                                            val cur = c.textConfig ?: ClipTextConfig()
                                            c.copy(textConfig = cur.copy(customFontPath = null, customFontName = null))
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Importar",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            items(TextFontStyle.entries, key = { it.name }) { style ->
                val selected = cfg.customFontPath.isNullOrBlank() && cfg.fontStyle == style
                val fontPreviewClip = remember(style) {
                    Clip(
                        id = "font_${style.name}",
                        mediaUri = "caly://text/font",
                        displayName = style.label,
                        kind = MediaKind.TEXT,
                        startPositionMs = 0L,
                        trimEndMs = 2_000L,
                        sourceDurationMs = 2_000L,
                        textConfig = ClipTextConfig(
                            text = "Aa",
                            fontStyle = style,
                            fontWeight = when (style) {
                                TextFontStyle.BOLD_DISPLAY, TextFontStyle.CONDENSED_IMPACT -> 900
                                TextFontStyle.CINEMA_SERIF -> 400
                                else -> 700
                            },
                            italic = style == TextFontStyle.EDITORIAL_ITALIC,
                            fontSizeSp = 155f,
                            textColorArgb = 0xFFFFFFFFL,
                            shadowEnabled = false,
                            inAnimation = TextAnimationType.NONE,
                            outAnimation = TextAnimationType.NONE
                        )
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0E1117),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .width(84.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateClip(true) { c ->
                                val cur = c.textConfig ?: ClipTextConfig()
                                c.copy(textConfig = cur.copy(fontStyle = style, customFontPath = null, customFontName = null))
                            }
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
                                .clipToBounds()
                        ) {
                            drawIntoCanvas { canvas ->
                                CalyTextRenderer.drawTextClip(
                                    canvas = canvas.nativeCanvas,
                                    clip = fontPreviewClip,
                                    localMs = 500L,
                                    canvasWidth = size.width,
                                    canvasHeight = size.height,
                                    bypassInOutAnimation = true
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                                )
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val metricTabs = listOf(
            TextSubTab("Tamanho", Icons.Rounded.FormatSize),
            TextSubTab("Peso", Icons.Rounded.LineWeight),
            TextSubTab("Espaço", Icons.Rounded.SpaceBar),
            TextSubTab("Linha", Icons.Rounded.FormatLineSpacing),
            TextSubTab("Curva", Icons.Rounded.Gesture)
        )
        ExpressiveChipTabStrip(
            tabs = metricTabs,
            selectedIndex = metricTab,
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
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    var styleTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val styleTabs = listOf(
            TextSubTab("Efeitos", Icons.Rounded.AutoAwesome),
            TextSubTab("Cor", Icons.Rounded.Palette),
            TextSubTab("Borda", Icons.Rounded.BorderColor),
            TextSubTab("Sombra", Icons.Rounded.BlurOn),
            TextSubTab("Glow", Icons.Rounded.Flare),
            TextSubTab("Fundo", Icons.Rounded.RoundedCorner)
        )
        ExpressiveChipTabStrip(
            tabs = styleTabs,
            selectedIndex = styleTab,
            onSelect = { styleTab = it }
        )

        AnimatedContent(
            targetState = styleTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "textStyleSub"
        ) { tab ->
            when (tab) {
                0 -> LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(visualEffectPresets, key = { it.id }) { fx ->
                        val previewClip = remember(fx.id) {
                            val base = fx.apply(
                                ClipTextConfig(
                                    text = "Aa",
                                    fontStyle = TextFontStyle.BOLD_DISPLAY,
                                    fontWeight = 900,
                                    fontSizeSp = 136f,
                                    inAnimation = TextAnimationType.NONE,
                                    outAnimation = TextAnimationType.NONE
                                )
                            )
                            Clip(
                                id = "fx_${fx.id}",
                                mediaUri = "caly://text/fx",
                                displayName = fx.label,
                                kind = MediaKind.TEXT,
                                startPositionMs = 0L,
                                trimEndMs = 2_000L,
                                sourceDurationMs = 2_000L,
                                textConfig = base
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0E1117),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .width(88.dp)
                                .height(78.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (prefs.hapticFeedbackEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onUpdateClip(true) { c ->
                                        val cur = c.textConfig ?: ClipTextConfig()
                                        c.copy(textConfig = fx.apply(cur))
                                    }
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
                                        .clipToBounds()
                                ) {
                                    drawIntoCanvas { canvas ->
                                        CalyTextRenderer.drawTextClip(
                                            canvas = canvas.nativeCanvas,
                                            clip = previewClip,
                                            localMs = 500L,
                                            canvasWidth = size.width,
                                            canvasHeight = size.height,
                                            bypassInOutAnimation = true
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                                        .padding(vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = fx.label,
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
                1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                3 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                4 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    isPlaying: Boolean = false,
    onUpdateClip: (Boolean, (Clip) -> Clip) -> Unit,
    onTriggerAnimPreview: () -> Unit = {}
) {
    val cfg = clip.textConfig ?: ClipTextConfig()
    val haptic = LocalHapticFeedback.current
    val prefs = LocalStudioPreferences.current
    var animTab by remember { mutableIntStateOf(0) }
    val sharedClockMs = remember { mutableLongStateOf(780L) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) return@LaunchedEffect
        val startNs = System.nanoTime()
        while (isActive) {
            sharedClockMs.longValue = (System.nanoTime() - startNs) / 1_000_000L
            delay(33L)
        }
    }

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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TextAnimationType.entries, key = { "in_${it.name}" }) { anim ->
                        val selected = cfg.inAnimation == anim
                        val demoClip = remember(anim) {
                            buildInOutDemoClip(anim = anim, isOut = false)
                        }
                        AnimatedPreviewCard(
                            label = anim.label,
                            selected = selected,
                            demoClip = demoClip,
                            localMsProvider = { sharedClockMs.longValue % 1_550L },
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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TextAnimationType.entries, key = { "out_${it.name}" }) { anim ->
                        val selected = cfg.outAnimation == anim
                        val demoClip = remember(anim) {
                            buildInOutDemoClip(anim = anim, isOut = true)
                        }
                        AnimatedPreviewCard(
                            label = anim.label,
                            selected = selected,
                            demoClip = demoClip,
                            localMsProvider = { sharedClockMs.longValue % 1_550L },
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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TextLoopAnimation.entries, key = { "loop_${it.name}" }) { loop ->
                        val selected = cfg.loopAnimation == loop
                        val demoClip = remember(loop) {
                            buildLoopDemoClip(loop)
                        }
                        AnimatedPreviewCard(
                            label = loop.label,
                            selected = selected,
                            demoClip = demoClip,
                            localMsProvider = { sharedClockMs.longValue % 60_000L },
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

private fun buildInOutDemoClip(anim: TextAnimationType, isOut: Boolean): Clip {
    val demoText = when (anim) {
        TextAnimationType.KINETIC_WORD_POP -> "Caly Pro"
        TextAnimationType.TRACKING_EXPAND,
        TextAnimationType.KINETIC_CHAR_UP,
        TextAnimationType.TYPEWRITER,
        TextAnimationType.DECODE_SCRAMBLE -> "CALY"
        else -> "Caly"
    }
    val size = when (anim) {
        TextAnimationType.KINETIC_WORD_POP -> 88f
        TextAnimationType.TRACKING_EXPAND -> 94f
        else -> 112f
    }
    val demoCfg = ClipTextConfig(
        text = demoText,
        fontStyle = if (anim == TextAnimationType.DECODE_SCRAMBLE || anim == TextAnimationType.TYPEWRITER) {
            TextFontStyle.MONO_TECH
        } else {
            TextFontStyle.BOLD_DISPLAY
        },
        fontWeight = 800,
        fontSizeSp = size,
        textColorArgb = when (anim) {
            TextAnimationType.GLITCH_RGB -> 0xFF00F0FFL
            TextAnimationType.DECODE_SCRAMBLE -> 0xFF69F0AEL
            else -> 0xFFFFFFFFL
        },
        shadowEnabled = false,
        inAnimation = if (isOut) TextAnimationType.NONE else anim,
        inDurationMs = 780L,
        outAnimation = if (isOut) anim else TextAnimationType.NONE,
        outDurationMs = 780L,
        loopAnimation = TextLoopAnimation.NONE
    )
    return Clip(
        id = "anim_demo_${if (isOut) "out" else "in"}_${anim.name}",
        mediaUri = "caly://text/anim",
        displayName = anim.label,
        kind = MediaKind.TEXT,
        startPositionMs = 0L,
        trimEndMs = 1_550L,
        sourceDurationMs = 1_550L,
        textConfig = demoCfg
    )
}

private fun buildLoopDemoClip(loop: TextLoopAnimation): Clip {
    val demoCfg = ClipTextConfig(
        text = if (loop == TextLoopAnimation.WAVE_CHARS) "CALY" else "Caly",
        fontStyle = TextFontStyle.BOLD_DISPLAY,
        fontWeight = 800,
        fontSizeSp = 110f,
        textColorArgb = when (loop) {
            TextLoopAnimation.NEON_FLICKER -> 0xFF00F0FFL
            TextLoopAnimation.RAINBOW_SHIFT -> 0xFFFF3D5AL
            else -> 0xFFFFFFFFL
        },
        glowEnabled = loop == TextLoopAnimation.NEON_FLICKER,
        glowColorArgb = 0xFF00E5FFL,
        glowRadiusDp = 18f,
        glowIntensity = 1.25f,
        shadowEnabled = false,
        inAnimation = TextAnimationType.NONE,
        outAnimation = TextAnimationType.NONE,
        loopAnimation = loop,
        loopSpeed = 1.15f,
        loopIntensity = 1.1f
    )
    return Clip(
        id = "loop_demo_${loop.name}",
        mediaUri = "caly://text/loop",
        displayName = loop.label,
        kind = MediaKind.TEXT,
        startPositionMs = 0L,
        trimEndMs = 60_000L,
        sourceDurationMs = 60_000L,
        textConfig = demoCfg
    )
}

@Composable
private fun AnimatedPreviewCard(
    label: String,
    selected: Boolean,
    demoClip: Clip,
    localMsProvider: () -> Long,
    onClick: () -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 18.dp,
        animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
        label = "animCardCorner"
    )
    val borderCol by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "animCardBorder"
    )
    val labelBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "animCardLabelBg"
    )
    val labelFg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
        label = "animCardLabelFg"
    )
    val safeCorner = corner.coerceAtLeast(4.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = Color(0xFF0E1117),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderCol),
        modifier = Modifier
            .width(94.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(safeCorner))
            .clickable(onClick = onClick)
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
                    .clipToBounds()
            ) {
                val tMs = localMsProvider()
                drawIntoCanvas { canvas ->
                    CalyTextRenderer.drawTextClip(
                        canvas = canvas.nativeCanvas,
                        clip = demoClip,
                        localMs = tMs,
                        canvasWidth = size.width,
                        canvasHeight = size.height
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(labelBg)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = labelFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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

private data class TextSubTab(
    val label: String,
    val icon: ImageVector
)

@Composable
private fun ExpressiveChipTabStrip(
    tabs: List<TextSubTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val prefs = LocalStudioPreferences.current
    val haptic = LocalHapticFeedback.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(tabs, key = { idx, t -> "${idx}_${t.label}" }) { idx, tab ->
            val selected = idx == selectedIndex
            val corner by animateDpAsState(
                targetValue = if (selected) 12.dp else 18.dp,
                animationSpec = CalyMotion.spatialSpring(prefs.motionPreference),
                label = "subTabCorner"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "subTabBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = CalyMotion.effectsSpring(prefs.motionPreference),
                label = "subTabFg"
            )
            val safeCorner = corner.coerceAtLeast(4.dp)

            Surface(
                shape = RoundedCornerShape(safeCorner),
                color = bg,
                border = if (!selected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                } else null,
                modifier = Modifier
                    .clip(RoundedCornerShape(safeCorner))
                    .clickable {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect(idx)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
