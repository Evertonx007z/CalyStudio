package com.caly.studio.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.theme.CalyDesktopTheme
import com.caly.studio.desktop.ui.DesktopEditorScreen
import com.caly.studio.desktop.ui.DesktopHomeScreen
import com.caly.studio.desktop.ui.DesktopSettingsDialog
import org.jetbrains.skia.Image as SkiaImage
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File

fun main(args: Array<String>) = application {
    val controller = remember { DesktopStudioController() }
    val windowIcon = remember {
        runCatching {
            val stream = DesktopStudioController::class.java.classLoader.getResourceAsStream("caly_icon.png")
            stream?.use { BitmapPainter(SkiaImage.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
        }.getOrNull()
    }
    val windowState = rememberWindowState(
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
            if (st.showExportDialog || st.showSettingsDialog || st.imageCompareClipId != null) {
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
        DisposableEffect(window) {
            val dropTarget = DropTarget(
                window,
                DnDConstants.ACTION_COPY,
                object : DropTargetAdapter() {
                    override fun drop(dtde: DropTargetDropEvent) {
                        runCatching {
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            val data = dtde.transferable.getTransferData(DataFlavor.javaFileListFlavor)
                            @Suppress("UNCHECKED_CAST")
                            val files = (data as? List<File>).orEmpty()
                            val calyFile = files.firstOrNull { it.extension.equals("caly", ignoreCase = true) }
                            if (calyFile != null) {
                                controller.importCalyFile(calyFile)
                            } else if (files.isNotEmpty() && controller.state.value.activeProject != null) {
                                controller.importFiles(files, autoAddToTimeline = true)
                            }
                            dtde.dropComplete(true)
                        }
                    }
                },
                true
            )
            window.dropTarget = dropTarget
            onDispose {
                window.dropTarget = null
            }
        }

        val state by controller.state.collectAsState()
        CalyDesktopTheme(preferences = state.preferences) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (state.activeProject == null) {
                    DesktopHomeScreen(state = state, controller = controller)
                } else {
                    DesktopEditorScreen(state = state, controller = controller)
                }

                if (state.showSettingsDialog) {
                    DesktopSettingsDialog(
                        state = state,
                        controller = controller,
                        onDismiss = { controller.setShowSettingsDialog(false) }
                    )
                }

                state.statusToast?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
