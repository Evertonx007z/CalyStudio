package com.caly.studio.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

@Composable
fun DesktopMediaBrowser(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(66.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RailButton(
                    icon = Icons.Rounded.Movie,
                    label = "Mídia",
                    selected = state.browserTab == DesktopBrowserTab.MEDIA,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.MEDIA) }
                )
                RailButton(
                    icon = Icons.Rounded.Audiotrack,
                    label = "Áudio",
                    selected = state.browserTab == DesktopBrowserTab.AUDIO,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.AUDIO) }
                )
                RailButton(
                    icon = Icons.Rounded.TextFields,
                    label = "Texto",
                    selected = state.browserTab == DesktopBrowserTab.TEXT,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.TEXT) }
                )
                RailButton(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "IA",
                    selected = state.browserTab == DesktopBrowserTab.AI,
                    onClick = { controller.setBrowserTab(DesktopBrowserTab.AI) }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state.browserTab) {
                    DesktopBrowserTab.MEDIA -> MediaLibraryContent(state, controller, audioOnly = false)
                    DesktopBrowserTab.AUDIO -> MediaLibraryContent(state, controller, audioOnly = true)
                    DesktopBrowserTab.TEXT -> TextLibraryContent(controller)
                    DesktopBrowserTab.AI -> AiStudioShortcutContent(state, controller)
                }
            }
        }
    }
}

@Composable
private fun RailButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .width(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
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

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                val files = DesktopFilePicker.pickMediaFiles(
                    if (audioOnly) "Importar áudios" else "Importar vídeos e fotos"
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.FileUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
                    text = "Clique ou arraste arquivos aqui",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (filtered.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (audioOnly) "Nenhuma música ou voz importada" else "Seus vídeos e fotos aparecerão aqui",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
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
    thumb: androidx.compose.ui.graphics.ImageBitmap?,
    onAdd: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onAdd)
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
                        .padding(5.dp)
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
    Button(
        onClick = { controller.addTextClip(TextStylePreset.VIRAL_BOLD, "Seu texto") },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Adicionar Texto", fontWeight = FontWeight.Bold)
    }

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
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { controller.addTextClip(preset, preset.label) }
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
                subtitle = "Deixe sua fala limpa e com qualidade de estúdio (Voz Clara e Voz de Estúdio).",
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
                subtitle = "Aumente a nitidez em 2x ou 4x com comparador Antes/Depois (Nitidez Rápida, Detalhe Real, Logos & Arte).",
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (enabled) {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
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
