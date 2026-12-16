package com.caly.studio.desktop.ui

import com.caly.studio.desktop.engine.DesktopPaths
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

object DesktopFilePicker {
    fun pickMediaFiles(title: String = "Importar mídia"): List<File> {
        val chooser = JFileChooser().apply {
            dialogTitle = title
            isMultiSelectionEnabled = true
            fileFilter = FileNameExtensionFilter(
                "Vídeos, Fotos e Áudios",
                "mp4", "mov", "mkv", "webm", "avi", "m4v",
                "png", "jpg", "jpeg", "webp", "bmp",
                "mp3", "wav", "aac", "m4a", "flac", "ogg"
            )
        }
        return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            chooser.selectedFiles.toList()
        } else {
            emptyList()
        }
    }

    fun pickCalyProjectToOpen(): File? {
        val dialog = FileDialog(null as Frame?, "Abrir projeto CalyStudio (.caly)", FileDialog.LOAD).apply {
            setFilenameFilter { _, name -> name.lowercase().endsWith(".caly") }
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file)
    }

    fun pickCalyProjectToSave(defaultName: String): File? {
        val safe = defaultName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "projeto" }
        val dialog = FileDialog(null as Frame?, "Salvar projeto (.caly)", FileDialog.SAVE).apply {
            file = if (safe.endsWith(".caly")) safe else "$safe.caly"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        val out = File(dir, file)
        return if (out.extension.lowercase() == "caly") out else File("${out.absolutePath}.caly")
    }

    fun pickCustomFontFile(): File? {
        val dialog = FileDialog(null as Frame?, "Escolher fonte (.ttf / .otf)", FileDialog.LOAD).apply {
            setFilenameFilter { _, name ->
                val lower = name.lowercase()
                lower.endsWith(".ttf") || lower.endsWith(".otf")
            }
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file)
    }

    fun pickExportMp4Destination(projectName: String): File? {
        val safe = projectName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "CalyStudio_Export" }
        val dialog = FileDialog(null as Frame?, "Exportar vídeo MP4", FileDialog.SAVE).apply {
            directory = DesktopPaths.defaultExportsDir.absolutePath
            file = "$safe.mp4"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        val out = File(dir, file)
        return if (out.extension.lowercase() == "mp4") out else File("${out.absolutePath}.mp4")
    }

    fun revealInExplorer(file: File) {
        runCatching {
            val os = System.getProperty("os.name").lowercase()
            if (os.contains("win")) {
                ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start()
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file.parentFile ?: file)
            }
        }
    }
}

fun formatTimecodeMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val centis = (safe % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
}

fun formatDurationShort(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val secs = safe / 1000L
    val mins = secs / 60L
    val rem = secs % 60L
    return if (mins > 0) String.format(Locale.US, "%d:%02d", mins, rem) else "${rem}s"
}
