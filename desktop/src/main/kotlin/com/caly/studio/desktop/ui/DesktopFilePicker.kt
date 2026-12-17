package com.caly.studio.desktop.ui

import com.caly.studio.desktop.engine.DesktopPaths
import com.caly.studio.engine.nativecore.CalyNativeEngine
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale

object DesktopFilePicker {
    private val isWindows: Boolean =
        System.getProperty("os.name").lowercase().contains("win")

    fun pickMediaFiles(
        parent: Frame? = null,
        title: String = "Importar mídia",
        audioOnly: Boolean = false
    ): List<File> {
        val label = if (audioOnly) {
            "Arquivos de Áudio (*.mp3; *.wav; *.aac; *.m4a; *.flac)"
        } else {
            "Vídeos, Fotos e Áudios"
        }
        val pattern = if (audioOnly) {
            "*.mp3;*.wav;*.aac;*.m4a;*.flac;*.ogg;*.opus"
        } else {
            "*.mp4;*.mov;*.mkv;*.webm;*.avi;*.m4v;*.png;*.jpg;*.jpeg;*.webp;*.bmp;*.mp3;*.wav;*.aac;*.m4a"
        }
        if (isWindows && CalyNativeEngine.isLoaded) {
            val nativePicked = CalyNativeEngine.winOpenFiles(
                title = title,
                filterLabel = label,
                filterSpec = pattern,
                multiSelect = true
            )
            if (nativePicked != null) {
                return nativePicked.map(::File).filter { it.exists() && it.isFile }
            }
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
        if (isWindows && CalyNativeEngine.isLoaded) {
            val nativePicked = CalyNativeEngine.winOpenFiles(
                title = "Abrir projeto CalyStudio (.caly)",
                filterLabel = "Projeto CalyStudio (*.caly)",
                filterSpec = "*.caly",
                multiSelect = false
            )
            if (nativePicked != null) {
                return nativePicked.firstOrNull()?.let(::File)?.takeIf { it.exists() }
            }
        }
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
        val fileName = if (safe.endsWith(".caly")) safe else "$safe.caly"
        if (isWindows && CalyNativeEngine.isLoaded) {
            val path = CalyNativeEngine.winSaveFile(
                title = "Salvar projeto (.caly)",
                defaultDir = DesktopPaths.projectsDir.absolutePath,
                defaultFileName = fileName,
                filterLabel = "Projeto CalyStudio (*.caly)",
                filterSpec = "*.caly",
                defaultExt = "caly"
            )
            return path?.let {
                val out = File(it)
                if (out.extension.lowercase() == "caly") out else File("${out.absolutePath}.caly")
            }
        }
        val dialog = FileDialog(parent, "Salvar projeto (.caly)", FileDialog.SAVE).apply {
            file = fileName
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val file = dialog.file ?: return null
        val out = File(dir, file)
        return if (out.extension.lowercase() == "caly") out else File("${out.absolutePath}.caly")
    }

    fun pickCustomFontFile(parent: Frame? = null): File? {
        if (isWindows && CalyNativeEngine.isLoaded) {
            val nativePicked = CalyNativeEngine.winOpenFiles(
                title = "Escolher fonte (.ttf / .otf)",
                filterLabel = "Fontes TrueType / OpenType (*.ttf; *.otf)",
                filterSpec = "*.ttf;*.otf",
                multiSelect = false
            )
            if (nativePicked != null) {
                return nativePicked.firstOrNull()?.let(::File)?.takeIf { it.exists() }
            }
        }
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
        if (isWindows && CalyNativeEngine.isLoaded) {
            val path = CalyNativeEngine.winSaveFile(
                title = "Exportar vídeo MP4",
                defaultDir = DesktopPaths.defaultExportsDir.absolutePath,
                defaultFileName = "$safe.mp4",
                filterLabel = "Vídeo MP4 (*.mp4)",
                filterSpec = "*.mp4",
                defaultExt = "mp4"
            )
            return path?.let {
                val out = File(it)
                if (out.extension.lowercase() == "mp4") out else File("${out.absolutePath}.mp4")
            }
        }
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
            if (isWindows) {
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
