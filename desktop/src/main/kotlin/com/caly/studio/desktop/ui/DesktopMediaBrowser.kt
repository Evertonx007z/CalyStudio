package com.caly.studio.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TextStylePreset
import com.caly.studio.core.model.TrackType
import com.caly.studio.desktop.engine.DesktopProbedMedia
import com.caly.studio.desktop.state.DesktopBrowserTab
import com.caly.studio.desktop.state.DesktopInspectorTab
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopCalyIcons
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences

@Composable
fun DesktopMediaBrowser(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(68.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpressiveRailButton(
                    icon = Icons.Rounded.Movie,
                    label = "Mídia",
                    selected = state.browserTab == DesktopBrowserTab.MEDIA,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.MEDIA) }
                )
                ExpressiveRailButton(
                    icon = Icons.Rounded.Audiotrack,
                    label = "Áudio",
                    selected = state.browserTab == DesktopBrowserTab.AUDIO,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.AUDIO) }
                )
                ExpressiveRailButton(
                    icon = Icons.Rounded.TextFields,
                    label = "Texto",
                    selected = state.browserTab == DesktopBrowserTab.TEXT,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.TEXT) }
                )
                ExpressiveRailButton(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "IA",
                    selected = state.browserTab == DesktopBrowserTab.AI,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.AI) }
                )
            }

            AnimatedContent(
                targetState = state.browserTab,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 16 }) togetherWith fadeOut(tween(120))
                },
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) { tab ->
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tab) {
                        DesktopBrowserTab.MEDIA -> MediaLibraryContent(state, controller, audioOnly = false)
                        DesktopBrowserTab.AUDIO -> MediaLibraryContent(state, controller, audioOnly = true)
                        DesktopBrowserTab.TEXT -> TextLibraryContent(controller)
                        DesktopBrowserTab.AI -> AiStudioShortcutContent(state, controller)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveRailButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else if (hovered) 1.05f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 14.dp else 20.dp,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            hovered -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )

    Column(
        modifier = Modifier
            .width(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun MediaLibraryContent(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    audioOnly: Boolean
) {
    val filtered = if (audioOnly) {
        state.mediaBin.filter { it.kind == MediaKind.AUDIO }
    } else {
        state.mediaBin.filter { it.kind != MediaKind.AUDIO }
    }

    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else if (hovered) 1.018f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (hovered) 0.85f else 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null) {
                val files = DesktopFilePicker.pickMediaFiles(
                    title = if (audioOnly) "Importar áudios" else "Importar vídeos e fotos",
                    audioOnly = audioOnly
                )
                if (files.isNotEmpty()) {
                    controller.importFiles(
                        files = files,
                        autoAddToTimeline = true,
                        preferredTrackType = if (audioOnly) TrackType.AUDIO else null
                    )
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (hovered) 0.24f else 0.14f),
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.FileUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = if (audioOnly) "Importar Áudio" else "Importar Mídia",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Explorer nativo ou arraste aqui",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (audioOnly) "Arraste músicas ou narrações para cá" else "Arraste vídeos e fotos do Windows Explorer ou clique acima",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.path }) { item ->
                MediaBinTile(
                    item = item,
                    thumb = state.mediaBinThumbnails[item.path],
                    onAdd = { controller.addProbedMediaToTimeline(item, atPlayhead = true) }
                )
            }
        }
    }
}

@Composable
private fun MediaBinTile(
    item: DesktopProbedMedia,
    thumb: ImageBitmap?,
    onAdd: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else if (hovered) 1.03f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (hovered) 1.5.dp else 1.dp,
            color = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onAdd)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (item.kind) {
                            MediaKind.AUDIO -> Icons.Rounded.Audiotrack
                            MediaKind.IMAGE -> Icons.Rounded.Image
                            else -> Icons.Rounded.Movie
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Adicionar",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (item.kind == MediaKind.IMAGE) "${item.width}x${item.height}" else formatDurationShort(item.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TextLibraryContent(controller: DesktopStudioController) {
    DesktopExpressiveButton(
        icon = Icons.Rounded.Add,
        label = "Adicionar Texto",
        onClick = { controller.addTextClip(TextStylePreset.VIRAL_BOLD, "Seu texto") },
        modifier = Modifier.fillMaxWidth(),
        compact = true
    )

    Text(
        text = "Estilos prontos com animação",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(TextStylePreset.entries) { preset ->
            TextPresetCard(preset) { controller.addTextClip(preset, preset.label) }
        }
    }
}

@Composable
private fun TextPresetCard(preset: TextStylePreset, onClick: () -> Unit) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else if (hovered) 1.04f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val previewAccent = when (preset) {
        TextStylePreset.NEON_CYBER -> Color(0xFF00F0FF)
        TextStylePreset.FIRE_GRADIENT -> Color(0xFFFF6D00)
        TextStylePreset.VIRAL_BOLD -> Color(0xFFFFFFFF)
        TextStylePreset.GLITCH_TECH -> Color(0xFF69F0AE)
        TextStylePreset.IMPACT_3D -> Color(0xFFFFEA00)
        TextStylePreset.WAVE_ARC -> Color(0xFF7C4DFF)
        TextStylePreset.LUXURY_SERIF -> Color(0xFFF7E7CE)
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (hovered) 1.5.dp else 1.dp,
            color = if (hovered) previewAccent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = previewAccent,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun AiStudioShortcutContent(
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                text = "Estúdios de IA Offline",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        item {
            AiShortcutCard(
                icon = DesktopCalyIcons.VoiceAi,
                title = "Voz IA",
                subtitle = "Voz Clara e Voz de Estúdio para áudio limpo sem ruído.",
                actionLabel = "Abrir Voz IA",
                enabled = state.selectedClip?.kind == MediaKind.VIDEO || state.selectedClip?.kind == MediaKind.AUDIO,
                helperHint = "Selecione um vídeo ou áudio na timeline",
                onClick = { controller.setInspectorTab(DesktopInspectorTab.VOICE_AI) }
            )
        }
        item {
            AiShortcutCard(
                icon = DesktopCalyIcons.ImageUpscaleAi,
                title = "Melhorar Foto IA",
                subtitle = "Nitidez Rápida, Detalhe Real e Logos & Arte com comparador Antes/Depois.",
                actionLabel = "Abrir Foto IA",
                enabled = state.selectedClip?.kind == MediaKind.IMAGE,
                helperHint = "Selecione uma foto ou logo na timeline",
                onClick = { controller.setInspectorTab(DesktopInspectorTab.IMAGE_AI) }
            )
        }
    }
}

@Composable
private fun AiShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    helperHint: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (enabled) {
                DesktopExpressiveButton(
                    icon = icon,
                    label = actionLabel,
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            } else {
                Text(
                    text = helperHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
