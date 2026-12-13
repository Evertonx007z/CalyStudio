package com.caly.studio.engine.media

import android.content.Context
import android.net.Uri
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.CalyProjectSerializer
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ProjectRepository(private val context: Context) {
    private val projectsDir: File
        get() = File(context.filesDir, "projects").apply { if (!exists()) mkdirs() }

    suspend fun listProjects(): List<CalyProject> = withContext(Dispatchers.IO) {
        projectsDir.listFiles { file -> file.extension == "caly" }
            ?.mapNotNull { file ->
                runCatching { CalyProjectSerializer.decode(file.readText()) }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtEpochMs }
            ?: emptyList()
    }

    suspend fun loadProject(projectId: String): CalyProject? = withContext(Dispatchers.IO) {
        val file = File(projectsDir, "$projectId.caly")
        if (!file.exists()) return@withContext null
        runCatching { CalyProjectSerializer.decode(file.readText()) }.getOrNull()
    }

    suspend fun saveProject(project: CalyProject): CalyProject = withContext(Dispatchers.IO) {
        val stamped = project.copy(updatedAtEpochMs = System.currentTimeMillis())
        val file = File(projectsDir, "${stamped.id}.caly")
        file.writeText(CalyProjectSerializer.encode(stamped))
        stamped
    }

    suspend fun createProject(
        name: String,
        aspectRatio: AspectRatio,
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
            exportSettings = ExportSettings(
                resolution = resolution,
                frameRate = frameRate
            )
        )
        return saveProject(project)
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        File(projectsDir, "$projectId.caly").delete()
    }

    suspend fun duplicateProject(project: CalyProject, suffix: String = "Copy"): CalyProject {
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = "caly_${UUID.randomUUID().toString().take(8)}",
            name = "${project.name} ($suffix)",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        return saveProject(copy)
    }

    suspend fun exportProjectJsonToUri(project: CalyProject, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(CalyProjectSerializer.encode(project).toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
        }

    suspend fun importProjectJsonFromUri(sourceUri: Uri): CalyProject? =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(sourceUri)?.use {
                    it.bufferedReader().readText()
                } ?: return@withContext null
                val parsed = CalyProjectSerializer.decode(raw)
                val now = System.currentTimeMillis()
                val imported = parsed.copy(
                    id = "caly_${UUID.randomUUID().toString().take(8)}",
                    updatedAtEpochMs = now
                )
                saveProject(imported)
            }.getOrNull()
        }
}
