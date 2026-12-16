package com.caly.studio.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.theme.CalyDesktopTheme
import com.caly.studio.desktop.ui.DesktopCustomTitleBar
import com.caly.studio.desktop.ui.DesktopDropZoneOverlay
import com.caly.studio.desktop.ui.DesktopEditorScreen
import com.caly.studio.desktop.ui.DesktopExpressiveButton
import com.caly.studio.desktop.ui.DesktopFilePicker
import com.caly.studio.desktop.ui.DesktopHomeScreen
import com.caly.studio.desktop.ui.DesktopSettingsDialog
import kotlinx.coroutines.delay
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Component
import java.awt.Container
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.dnd.DropTargetListener
import java.io.File
import javax.swing.SwingUtilities

fun main(args: Array<String>) = application {
    val controller = remember { DesktopStudioController() }
    val windowIcon = remember {
        runCatching {
            val stream = DesktopStudioController::class.java.classLoader.getResourceAsStream("caly_icon.png")
            stream?.use { BitmapPainter(SkiaImage.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
        }.getOrNull()
    }
    val windowState = rememberWindowState(
        placement = WindowPlacement.Maximized,
        size = DpSize(1440.dp, 900.dp),
        position = WindowPosition(Alignment.Center)
    )

    LaunchedEffect(Unit) {
        val calyArg = args.firstOrNull { it.endsWith(".caly", ignoreCase = true) }
        if (calyArg != null) {
            val f = File(calyArg)
            if (f.exists()) controller.importCalyFile(f)
        }
    }

    Window(
        onCloseRequest = {
            controller.shutdown()
            exitApplication()
        },
        state = windowState,
        icon = windowIcon,
        undecorated = true,
        title = "CalyStudio Desktop",
        onPreviewKeyEvent = { event ->
            if (event.type != KeyEventType.KeyDown) return@Window false
            val st = controller.state.value
            if (st.activeProject == null) return@Window false
            if (event.key == Key.Escape) {
                when {
                    st.imageCompareClipId != null -> {
                        controller.openImageCompareDialog(null)
                        return@Window true
                    }
                    st.showExportDialog && !st.exportProgress.isRunning -> {
                        controller.setShowExportDialog(false)
                        return@Window true
                    }
                    st.showSettingsDialog -> {
                        controller.setShowSettingsDialog(false)
                        return@Window true
                    }
                }
            }
            if (st.showExportDialog || st.showSettingsDialog || st.imageCompareClipId != null || st.isTextInputFocused) {
                return@Window false
            }
            when {
                event.key == Key.Spacebar && !event.isCtrlPressed -> {
                    controller.togglePlayback()
                    true
                }
                event.isCtrlPressed && event.key == Key.Z && event.isShiftPressed -> {
                    controller.redo()
                    true
                }
                event.isCtrlPressed && event.key == Key.Z -> {
                    controller.undo()
                    true
                }
                event.isCtrlPressed && event.key == Key.Y -> {
                    controller.redo()
                    true
                }
                event.isCtrlPressed && event.key == Key.B -> {
                    controller.splitSelectedAtPlayhead()
                    true
                }
                event.isCtrlPressed && event.key == Key.D -> {
                    controller.duplicateSelectedClip()
                    true
                }
                event.isCtrlPressed && event.key == Key.E -> {
                    controller.setShowExportDialog(true)
                    true
                }
                event.key == Key.Delete -> {
                    controller.deleteSelectedClip()
                    true
                }
                event.key == Key.DirectionLeft -> {
                    controller.stepFrames(-1)
                    true
                }
                event.key == Key.DirectionRight -> {
                    controller.stepFrames(1)
                    true
                }
                else -> false
            }
        }
    ) {
        var isDraggingFiles by remember { mutableStateOf(false) }

        LaunchedEffect(window) {
            val listener = object : DropTargetListener {
                override fun dragEnter(dtde: DropTargetDragEvent) {
                    if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.acceptDrag(DnDConstants.ACTION_COPY)
                        isDraggingFiles = true
                    } else {
                        dtde.rejectDrag()
                    }
                }

                override fun dragOver(dtde: DropTargetDragEvent) {
                    if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.acceptDrag(DnDConstants.ACTION_COPY)
                        if (!isDraggingFiles) isDraggingFiles = true
                    } else {
                        dtde.rejectDrag()
                    }
                }

                override fun dropActionChanged(dtde: DropTargetDragEvent) {
                    if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.acceptDrag(DnDConstants.ACTION_COPY)
                    }
                }

                override fun dragExit(dte: DropTargetEvent) {
                    isDraggingFiles = false
                }

                override fun drop(dtde: DropTargetDropEvent) {
                    isDraggingFiles = false
                    runCatching {
                        if (!dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            dtde.rejectDrop()
                            return
                        }
                        dtde.acceptDrop(DnDConstants.ACTION_COPY)
                        val data = dtde.transferable.getTransferData(DataFlavor.javaFileListFlavor)
                        @Suppress("UNCHECKED_CAST")
                        val files = (data as? List<File>).orEmpty().filter { it.exists() && it.isFile }
                        if (files.isNotEmpty()) {
                            val calyFile = files.firstOrNull { it.extension.equals("caly", ignoreCase = true) }
                            when {
                                calyFile != null -> controller.importCalyFile(calyFile)
                                controller.state.value.activeProject == null -> controller.quickCreateProjectFromFiles(files)
                                else -> controller.importFiles(files, autoAddToTimeline = true)
                            }
                        }
                        dtde.dropComplete(true)
                    }.onFailure {
                        runCatching { dtde.dropComplete(false) }
                    }
                }
            }

            fun attachRecursively(comp: Component) {
                runCatching {
                    comp.dropTarget = DropTarget(comp, DnDConstants.ACTION_COPY, listener, true)
                }
                if (comp is Container) {
                    comp.components.forEach { child -> attachRecursively(child) }
                }
            }

            SwingUtilities.invokeLater { attachRecursively(window) }
            delay(300)
            SwingUtilities.invokeLater { attachRecursively(window) }
            delay(1000)
            SwingUtilities.invokeLater { attachRecursively(window) }
        }

        val state by controller.state.collectAsState()
        val activeProject = state.activeProject

        CalyDesktopTheme(preferences = state.preferences) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                border = if (windowState.placement == WindowPlacement.Floating) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                } else null
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        DesktopCustomTitleBar(
                            title = activeProject?.name ?: "CalyStudio Desktop",
                            subtitle = activeProject?.let { "${it.aspectRatio.label} - ${it.frameRate} fps" },
                            isMaximized = windowState.placement == WindowPlacement.Maximized,
                            onMinimize = { windowState.isMinimized = true },
                            onToggleMaximize = {
                                windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Maximized
                                }
                            },
                            onClose = {
                                controller.shutdown()
                                exitApplication()
                            },
                            leadingContent = {
                                if (activeProject != null) {
                                    IconButton(
                                        onClick = { controller.closeProjectToHome() },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Voltar aos projetos",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            trailingContent = {
                                if (activeProject != null) {
                                    IconButton(
                                        onClick = {
                                            DesktopFilePicker.pickCalyProjectToSave(activeProject.name)?.let {
                                                controller.exportCalyFile(activeProject, it)
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.SaveAlt, contentDescription = "Salvar .caly", modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { controller.setShowSettingsDialog(true) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Configurações", modifier = Modifier.size(17.dp))
                                    }
                                    DesktopExpressiveButton(
                                        icon = Icons.Rounded.FileUpload,
                                        label = "Exportar",
                                        onClick = { controller.setShowExportDialog(true) },
                                        compact = true
                                    )
                                }
                            }
                        )

                        AnimatedContent(
                            targetState = activeProject != null,
                            transitionSpec = {
                                (fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.985f)) togetherWith fadeOut(tween(150))
                            },
                            modifier = Modifier.weight(1f).fillMaxSize().background(MaterialTheme.colorScheme.background)
                        ) { inEditor ->
                            if (inEditor) {
                                DesktopEditorScreen(state = state, controller = controller)
                            } else {
                                DesktopHomeScreen(state = state, controller = controller)
                            }
                        }
                    }

                    if (state.showSettingsDialog) {
                        DesktopSettingsDialog(
                            state = state,
                            controller = controller,
                            onDismiss = { controller.setShowSettingsDialog(false) }
                        )
                    }

                    DesktopDropZoneOverlay(
                        visible = isDraggingFiles,
                        isHomeScreen = activeProject == null
                    )

                    AnimatedVisibility(
                        visible = state.statusToast != null,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
                    ) {
                        state.statusToast?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.inverseSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
