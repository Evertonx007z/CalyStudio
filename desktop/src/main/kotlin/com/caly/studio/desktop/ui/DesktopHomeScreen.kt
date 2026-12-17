package com.caly.studio.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences

@Composable
fun DesktopHomeScreen(
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    var showNewProjectDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 36.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val logo = rememberBrandLogoBitmap()
                if (logo != null) {
                    Image(
                        bitmap = logo,
                        contentDescription = "CalyStudio",
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "CalyStudio",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Estúdio de edição multipista com IA offline",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DesktopMorphingPill(
                checked = false,
                icon = Icons.Rounded.Settings,
                label = "Configurações",
                onCheckedChange = { controller.setShowSettingsDialog(true) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioHeroNewProjectCard(
                onClick = { showNewProjectDialog = true },
                modifier = Modifier.weight(1.38f)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryStudioActionCard(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "Abrir Mídia Direto",
                    subtitle = "Escolha vídeos ou fotos no Explorer e edite na hora",
                    onClick = {
                        val picked = DesktopFilePicker.pickMediaFiles(title = "Escolher vídeos ou fotos")
                        if (picked.isNotEmpty()) controller.quickCreateProjectFromFiles(picked)
                    }
                )
                SecondaryStudioActionCard(
                    icon = Icons.Rounded.FileOpen,
                    title = "Importar Projeto (.caly)",
                    subtitle = "Continue no PC um projeto salvo no celular",
                    onClick = {
                        DesktopFilePicker.pickCalyProjectToOpen()?.let { controller.importCalyFile(it) }
                    }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "COMEÇAR POR FORMATO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FormatTemplateCard(
                    title = "YouTube 16:9",
                    spec = "1080p · 60 fps",
                    ratio = AspectRatio.LANDSCAPE_16_9,
                    onClick = {
                        controller.createAndOpenProject("YouTube 16:9", AspectRatio.LANDSCAPE_16_9, 60, ExportResolution.FHD_1080P)
                    },
                    modifier = Modifier.weight(1f)
                )
                FormatTemplateCard(
                    title = "Reels / Shorts",
                    spec = "9:16 · 60 fps",
                    ratio = AspectRatio.PORTRAIT_9_16,
                    onClick = {
                        controller.createAndOpenProject("Reels 9:16", AspectRatio.PORTRAIT_9_16, 60, ExportResolution.FHD_1080P)
                    },
                    modifier = Modifier.weight(1f)
                )
                FormatTemplateCard(
                    title = "Quadrado 1:1",
                    spec = "Feed · 30 fps",
                    ratio = AspectRatio.SQUARE_1_1,
                    onClick = {
                        controller.createAndOpenProject("Feed 1:1", AspectRatio.SQUARE_1_1, 30, ExportResolution.FHD_1080P)
                    },
                    modifier = Modifier.weight(1f)
                )
                FormatTemplateCard(
                    title = "Cinema 21:9",
                    spec = "Ultrawide · 24 fps",
                    ratio = AspectRatio.CINEMA_21_9,
                    onClick = {
                        controller.createAndOpenProject("Cinema 21:9", AspectRatio.CINEMA_21_9, 24, ExportResolution.FHD_1080P)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Projetos recentes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "${state.projects.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (state.projects.isEmpty()) {
            StudioEmptyProjectsDropzone(
                onPickMedia = {
                    val picked = DesktopFilePicker.pickMediaFiles(title = "Escolher vídeos ou fotos")
                    if (picked.isNotEmpty()) controller.quickCreateProjectFromFiles(picked)
                },
                onNewEmptyProject = { showNewProjectDialog = true },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 278.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(state.projects, key = { it.id }) { project ->
                    ExpressiveProjectCard(
                        project = project,
                        cover = state.projectCovers[project.id],
                        onOpen = { controller.openProject(project) },
                        onDuplicate = { controller.duplicateProject(project) },
                        onExportCaly = {
                            DesktopFilePicker.pickCalyProjectToSave(project.name)?.let {
                                controller.exportCalyFile(project, it)
                            }
                        },
                        onDelete = { controller.deleteProject(project.id) }
                    )
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectExpressiveModal(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { name, ratio, fps, res ->
                showNewProjectDialog = false
                controller.createAndOpenProject(name, ratio, fps, res)
            },
            onCreateAndImport = { name, ratio, fps, res ->
                val files = DesktopFilePicker.pickMediaFiles(title = "Selecionar mídia para $name")
                showNewProjectDialog = false
                controller.createProjectAndImport(name, ratio, fps, res, files)
            }
        )
    }
}

@Composable
private fun StudioHeroNewProjectCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 18.dp else 24.dp,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderCol by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (hovered) 90f else 0f,
        animationSpec = DesktopMotion.spatialSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        border = BorderStroke(1.2.dp, borderCol),
        modifier = modifier
            .height(164.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(corner))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "WORKSPACE PRO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Novo Projeto",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Configure proporção, FPS e resolução ou comece direto com seus clipes, texto cinético e IA.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(20.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = plusRotation }
                    )
                    Text(
                        text = "Criar",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryStudioActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderCol by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FormatTemplateCard(
    title: String,
    spec: String,
    ratio: AspectRatio,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val bg by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val borderCol by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.50f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    val frameColor = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .height(66.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val r = ratio.ratio.coerceIn(0.45f, 2.4f)
                    val fw: Float
                    val fh: Float
                    if (r >= 1f) {
                        fw = size.width * 0.92f
                        fh = (fw / r).coerceAtLeast(size.height * 0.36f)
                    } else {
                        fh = size.height * 0.92f
                        fw = (fh * r).coerceAtLeast(size.width * 0.42f)
                    }
                    val left = (size.width - fw) * 0.5f
                    val top = (size.height - fh) * 0.5f
                    drawRoundRect(
                        color = frameColor,
                        topLeft = Offset(left, top),
                        size = Size(fw, fh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StudioEmptyProjectsDropzone(
    onPickMedia: () -> Unit,
    onNewEmptyProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
            drawRoundRect(
                color = borderColor,
                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Arraste seus vídeos, fotos ou projetos .caly aqui",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Seus projetos ficam salvos localmente e abrem tanto no PC quanto no celular",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopExpressiveButton(
                    icon = Icons.Rounded.VideoLibrary,
                    label = "Escolher Mídia",
                    onClick = onPickMedia,
                    compact = true
                )
                OutlinedButton(
                    onClick = onNewEmptyProject,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text("Projeto Vazio", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ExpressiveProjectCard(
    project: CalyProject,
    cover: ImageBitmap?,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onExportCaly: () -> Unit,
    onDelete: () -> Unit
) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = DesktopMotion.snappyPressSpring(prefs.motionPreference)
    )
    val borderColor by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (hovered) 1.4.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(20.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover,
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent, Color.Black.copy(alpha = 0.58f))
                                )
                            )
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = "${project.aspectRatio.label} · ${project.frameRate}fps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                ) {
                    Text(
                        text = formatDurationShort(project.totalDurationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${project.clipCount} clipe(s) · ${project.tracks.size} faixas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicar", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onExportCaly, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.SaveAlt, contentDescription = "Salvar .caly", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Excluir",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewProjectExpressiveModal(
    onDismiss: () -> Unit,
    onCreate: (String, AspectRatio, Int, ExportResolution) -> Unit,
    onCreateAndImport: (String, AspectRatio, Int, ExportResolution) -> Unit
) {
    var name by remember { mutableStateOf("Meu Vídeo") }
    var aspectRatio by remember { mutableStateOf(AspectRatio.LANDSCAPE_16_9) }
    var fps by remember { mutableStateOf(60) }
    var resolution by remember { mutableStateOf(ExportResolution.FHD_1080P) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Novo Projeto", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.width(460.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do projeto") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Proporção", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = AspectRatio.entries,
                        selected = aspectRatio,
                        labelOf = { it.label },
                        onSelect = { aspectRatio = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Taxa de quadros (FPS)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = listOf(24, 30, 60),
                        selected = fps,
                        labelOf = { "$it fps" },
                        onSelect = { fps = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Resolução padrão", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = ExportResolution.entries,
                        selected = resolution,
                        labelOf = { it.label },
                        onSelect = { resolution = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onCreate(name, aspectRatio, fps, resolution) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Criar Vazio")
                }
                DesktopExpressiveButton(
                    icon = Icons.Rounded.VideoLibrary,
                    label = "Criar e Importar",
                    onClick = { onCreateAndImport(name, aspectRatio, fps, resolution) },
                    compact = true
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
