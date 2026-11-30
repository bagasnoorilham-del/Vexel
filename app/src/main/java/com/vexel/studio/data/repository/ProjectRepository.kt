package com.vexel.studio.data.repository

import android.content.Context
import android.net.Uri
import com.vexel.studio.domain.model.VexelProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ProjectRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val projectsDir: File by lazy {
        File(context.filesDir, "vexel_projects").apply { mkdirs() }
    }

    private val _projects = MutableStateFlow<List<VexelProject>>(emptyList())
    val projects: Flow<List<VexelProject>> = _projects.asStateFlow()

    suspend fun loadAllProjects(): List<VexelProject> = withContext(Dispatchers.IO) {
        val loaded = projectsDir.listFiles { file -> file.extension == "json" }
            ?.mapNotNull { file ->
                runCatching {
                    json.decodeFromString<VexelProject>(file.readText())
                }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtMs }
            ?: emptyList()
        _projects.value = loaded
        loaded
    }

    suspend fun getProjectById(id: String): VexelProject? = withContext(Dispatchers.IO) {
        val file = projectFile(id)
        if (!file.exists()) return@withContext null
        runCatching {
            json.decodeFromString<VexelProject>(file.readText())
        }.getOrNull()
    }

    suspend fun createNewProject(name: String? = null): VexelProject = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existingCount = projectsDir.listFiles { f -> f.extension == "json" }?.size ?: 0
        val resolvedName = name?.takeIf { it.isNotBlank() } ?: "Vexel Project ${existingCount + 1}"
        val project = VexelProject(
            id = UUID.randomUUID().toString(),
            name = resolvedName,
            createdAtMs = now,
            updatedAtMs = now
        )
        saveProjectInternal(project)
        project
    }

    suspend fun saveProject(project: VexelProject): VexelProject = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        saveProjectInternal(updated)
        updated
    }

    suspend fun renameProject(id: String, newName: String): VexelProject? = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext null
        val existing = getProjectById(id) ?: return@withContext null
        val updated = existing.copy(name = trimmed, updatedAtMs = System.currentTimeMillis())
        saveProjectInternal(updated)
        updated
    }

    suspend fun deleteProject(id: String): Boolean = withContext(Dispatchers.IO) {
        val deleted = projectFile(id).delete()
        loadAllProjects()
        deleted
    }

    fun isUriAccessible(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun serializeProject(project: VexelProject): String = json.encodeToString(project)

    fun deserializeProject(rawJson: String): VexelProject = json.decodeFromString(rawJson)

    private suspend fun saveProjectInternal(project: VexelProject) {
        projectFile(project.id).writeText(json.encodeToString(project))
        loadAllProjects()
    }

    private fun projectFile(id: String): File {
        val safeId = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(projectsDir, "$safeId.json")
    }
}
