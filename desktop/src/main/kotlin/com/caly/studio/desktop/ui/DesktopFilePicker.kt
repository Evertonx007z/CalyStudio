package com.caly.studio.desktop.ui

import com.caly.studio.desktop.engine.DesktopPaths
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale

object DesktopFilePicker {
    fun pickMediaFiles(
        parent: Frame? = null,
        title: String = "Importar mídia",
        audioOnly: Boolean = false
    ): List<File> {
        val pattern = if (audioOnly) {
            "*.mp3;*.wav;*.aac;*.m4a;*.flac;*.ogg;*.opus"
        } else {
            "*.mp4;*.mov;*.mkv;*.webm;*.avi;*.m4v;*.png;*.jpg;*.jpeg;*.webp;*.bmp;*.mp3;*.wav;*.aac;*.m4a"
        }
        val dialog = FileDialog(parent, title, FileDialog.LOAD).apply {
            isMultipleMode = true
            file = pattern
            isVisible = true
        }
        val selected = dialog.files?.filter { it.exists() && it.isFile }.orEmpty()
        if (selected.isNotEmpty()) return selected
        val dir = dialog.directory ?: return emptyList()
        val name = dialog.file ?: return emptyList()
        val single = File(dir, name)
        return if (single.exists() && single.isFile) listOf(single) else emptyList()
    }

    fun pickCalyProjectToOpen(parent: Frame? = null): File? {
        val dialog = FileDialog(parent, "Abrir projeto CalyStudio (.caly)", FileDialog.LOAD).apply {
            file = "*.caly"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file).takeIf { it.exists() }
    }

    fun pickCalyProjectToSave(defaultName: String, parent: Frame? = null): File? {
        val safe = defaultName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "projeto" }
        val dialog = FileDialog(parent, "Salvar projeto (.caly)", FileDialog.SAVE).apply {
            file = if (safe.endsWith(".caly")) safe else "$safe.caly"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        val out = File(dir, file)
        return if (out.extension.lowercase() == "caly") out else File("${out.absolutePath}.caly")
    }

    fun pickCustomFontFile(parent: Frame? = null): File? {
        val dialog = FileDialog(parent, "Escolher fonte (.ttf / .otf)", FileDialog.LOAD).apply {
            file = "*.ttf;*.otf"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return File(dir, file).takeIf { it.exists() }
    }

    fun pickExportMp4Destination(projectName: String, parent: Frame? = null): File? {
        val safe = projectName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "CalyStudio_Export" }
        val dialog = FileDialog(parent, "Exportar vídeo MP4", FileDialog.SAVE).apply {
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
