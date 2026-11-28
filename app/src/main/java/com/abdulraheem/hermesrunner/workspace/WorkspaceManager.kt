package com.abdulraheem.hermesrunner.workspace

import java.io.File
import java.util.UUID

/**
 * App-private workspace registry.
 *
 * Workspaces are deliberately confined to the supplied app files directory.
 * This class does not grant broad storage access and never accepts arbitrary
 * external paths. SAF document-tree support can be layered on separately.
 */
class WorkspaceManager(private val filesDirectory: File) {
    private val root = File(filesDirectory, "workspaces").canonicalFile
    private val registry = File(root, "workspaces.properties")

    data class Workspace(val id: String, val name: String, val directory: File)

    @Synchronized
    fun list(): List<Workspace> {
        if (!root.exists()) return emptyList()
        return root.listFiles()
            .orEmpty()
            .filter { it.isDirectory && it.name != ".staging" }
            .mapNotNull { directory ->
                val metadata = File(directory, "workspace.properties")
                if (!metadata.isFile) return@mapNotNull null
                val properties = java.util.Properties()
                runCatching { metadata.inputStream().use(properties::load) }.getOrNull()
                    ?: return@mapNotNull null
                val id = properties.getProperty("id") ?: return@mapNotNull null
                val name = properties.getProperty("name") ?: return@mapNotNull null
                Workspace(id, name, directory.canonicalFile)
            }.sortedBy { it.name.lowercase() }
    }

    @Synchronized
    fun create(name: String): Workspace {
        val safeName = name.trim()
        require(safeName.isNotEmpty()) { "Workspace name is required" }
        require(safeName.length <= 48) { "Workspace name must be 48 characters or fewer" }
        require(safeName.none { it.isISOControl() }) { "Workspace name contains control characters" }
        check(root.mkdirs() || root.isDirectory) { "Cannot create workspace storage" }
        val id = UUID.randomUUID().toString()
        val directory = File(root, id).canonicalFile
        check(directory.parentFile == root) { "Workspace escaped app-private root" }
        check(directory.mkdirs()) { "Cannot create workspace directory" }
        val properties = java.util.Properties().apply {
            setProperty("id", id)
            setProperty("name", safeName)
        }
        File(directory, "workspace.properties").outputStream().use {
            properties.store(it, "Hermes Runner workspace")
        }
        File(directory, "home").mkdirs()
        File(directory, "tmp").mkdirs()
        return Workspace(id, safeName, directory)
    }

    @Synchronized
    fun resolve(id: String): Workspace? {
        if (!id.matches(Regex("[0-9a-fA-F-]{36}"))) return null
        return list().firstOrNull { it.id == id }?.takeIf {
            it.directory.canonicalPath.startsWith(root.canonicalPath + File.separator)
        }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        val workspace = resolve(id) ?: return false
        return workspace.directory.deleteRecursively()
    }
}
