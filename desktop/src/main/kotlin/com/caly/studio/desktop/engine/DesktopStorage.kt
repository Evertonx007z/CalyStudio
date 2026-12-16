package com.caly.studio.desktop.engine

import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.CalyProjectSerializer
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.StudioPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

object DesktopPaths {
    val rootDir: File
        get() = File(System.getProperty("user.home"), ".calystudio").apply { mkdirs() }

    val projectsDir: File
        get() = File(rootDir, "projects").apply { mkdirs() }

    val voiceModelsDir: File
        get() = File(rootDir, "ai_voice_models").apply { mkdirs() }

    val imageModelsDir: File
        get() = File(rootDir, "ai_image_models").apply { mkdirs() }

    val voiceCacheDir: File
        get() = File(rootDir, "voice_ai_cache").apply { mkdirs() }

    val imageCacheDir: File
        get() = File(rootDir, "image_ai_cache").apply { mkdirs() }

    val fontsDir: File
        get() = File(rootDir, "fonts").apply { mkdirs() }

    val prefsFile: File
        get() = File(rootDir, "preferences.json")

    val defaultExportsDir: File
        get() = File(System.getProperty("user.home"), "Videos/CalyStudio").apply { mkdirs() }
}

class DesktopProjectRepository {
    suspend fun listProjects(): List<CalyProject> = withContext(Dispatchers.IO) {
        DesktopPaths.projectsDir.listFiles { f -> f.extension == "caly" }
            ?.mapNotNull { file ->
                runCatching { CalyProjectSerializer.decode(file.readText()) }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtEpochMs }
            ?: emptyList()
    }

    suspend fun loadProject(projectId: String): CalyProject? = withContext(Dispatchers.IO) {
        val file = File(DesktopPaths.projectsDir, "$projectId.caly")
        if (!file.exists()) return@withContext null
        runCatching { CalyProjectSerializer.decode(file.readText()) }.getOrNull()
    }

    suspend fun saveProject(project: CalyProject): CalyProject = withContext(Dispatchers.IO) {
        val stamped = project.copy(updatedAtEpochMs = System.currentTimeMillis())
        val file = File(DesktopPaths.projectsDir, "${stamped.id}.caly")
        file.writeText(CalyProjectSerializer.encode(stamped))
        stamped
    }

    suspend fun createProject(
        name: String,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16_9,
        frameRate: Int = 30,
        resolution: ExportResolution = ExportResolution.FHD_1080P
    ): CalyProject {
        val now = System.currentTimeMillis()
        val project = CalyProject(
            id = "caly_${UUID.randomUUID().toString().take(8)}",
            name = name.ifBlank { "Novo Projeto" },
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            aspectRatio = aspectRatio,
            frameRate = frameRate,
            exportSettings = ExportSettings(resolution = resolution, frameRate = frameRate)
        )
        return saveProject(project)
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        File(DesktopPaths.projectsDir, "$projectId.caly").delete()
    }

    suspend fun duplicateProject(project: CalyProject): CalyProject {
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = "caly_${UUID.randomUUID().toString().take(8)}",
            name = "${project.name} (Cópia)",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        return saveProject(copy)
    }

    suspend fun exportProjectFile(project: CalyProject, destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            destFile.writeText(CalyProjectSerializer.encode(project))
            true
        }.getOrDefault(false)
    }

    suspend fun importProjectFile(sourceFile: File): CalyProject? = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = CalyProjectSerializer.decode(sourceFile.readText())
            val imported = parsed.copy(
                id = "caly_${UUID.randomUUID().toString().take(8)}",
                updatedAtEpochMs = System.currentTimeMillis()
            )
            saveProject(imported)
        }.getOrNull()
    }
}

class DesktopPreferencesRepository {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): StudioPreferences = runCatching {
        val file = DesktopPaths.prefsFile
        if (!file.exists()) StudioPreferences() else json.decodeFromString<StudioPreferences>(file.readText())
    }.getOrDefault(StudioPreferences())

    suspend fun save(prefs: StudioPreferences) = withContext(Dispatchers.IO) {
        runCatching {
            DesktopPaths.prefsFile.writeText(json.encodeToString(prefs))
        }
    }
}
