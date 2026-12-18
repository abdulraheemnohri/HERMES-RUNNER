package com.abdulraheem.hermesrunner.workspace

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Bounded UTF-8 file API confined to one app-private workspace. */
class WorkspaceFiles(workspace: File) {
    private val root = workspace.canonicalFile

    init {
        require(root.isDirectory) { "Workspace root must already exist" }
    }

    data class Entry(val name: String, val directory: Boolean, val size: Long)

    fun list(relative: String = ""): List<Entry> {
        val directory = resolve(relative)
        require(directory.isDirectory) { "Workspace path is not a directory" }
        return directory.listFiles().orEmpty()
            .filter { child -> child.canonicalFile.parentFile == directory.canonicalFile }
            .sortedBy { it.name.lowercase() }
            .map { child ->
                Entry(child.name, child.isDirectory, if (child.isFile) child.length() else 0L)
            }
    }

    fun read(relative: String, maxBytes: Long = 1_000_000): String {
        require(maxBytes >= 0) { "Maximum read size cannot be negative" }
        val file = resolve(relative)
        require(file.isFile) { "Workspace file does not exist" }
        require(file.length() <= maxBytes) { "Workspace file exceeds read limit" }
        return file.readText(Charsets.UTF_8)
    }

    fun write(relative: String, content: String, maxBytes: Int = 1_000_000) {
        require(maxBytes >= 0) { "Maximum write size cannot be negative" }
        val bytes = content.toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes) { "Workspace content exceeds write limit" }

        val destination = resolve(relative)
        require(destination != root) { "Cannot replace workspace root" }
        require(!destination.exists() || destination.isFile) {
            "Workspace destination is not a regular file"
        }

        val parent = destination.parentFile
            ?: throw IllegalArgumentException("Workspace destination has no parent")
        check(parent.mkdirs() || parent.isDirectory) {
            "Cannot create workspace parent directory"
        }

        val temporary = Files.createTempFile(parent.toPath(), ".hermes-", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(
                    temporary,
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temporary,
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun delete(relative: String): Boolean {
        require(relative.isNotBlank()) { "Workspace path is required" }
        val file = resolve(relative)
        require(file != root) { "Cannot delete workspace root" }
        return file.deleteRecursively()
    }

    private fun resolve(relative: String): File {
        require(!relative.startsWith("/") && !relative.contains('\\')) {
            "Absolute paths and Windows separators are not allowed"
        }
        val file = File(root, relative).canonicalFile
        require(file == root || file.path.startsWith(root.path + File.separator)) {
            "Workspace path escapes the workspace root"
        }
        return file
    }
}
