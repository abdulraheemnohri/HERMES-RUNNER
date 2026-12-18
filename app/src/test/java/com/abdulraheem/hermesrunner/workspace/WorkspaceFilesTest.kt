package com.abdulraheem.hermesrunner.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class WorkspaceFilesTest {
    private fun workspace() = Files.createTempDirectory("hermes-workspace").toFile()

    @Test
    fun writeReadAndDelete() {
        val api = WorkspaceFiles(workspace())
        api.write("notes/a.txt", "hello")
        assertEquals("hello", api.read("notes/a.txt"))
        assertTrue(api.list().any { it.name == "notes" && it.directory })
        assertTrue(api.delete("notes"))
        assertFalse(api.list().any { it.name == "notes" })
    }

    @Test
    fun writeSupportsExistingParentAndAtomicReplacement() {
        val api = WorkspaceFiles(workspace())
        api.write("a.txt", "first")
        api.write("a.txt", "second")
        assertEquals("second", api.read("a.txt"))
    }

    @Test
    fun nestedWriteCreatesMissingDirectories() {
        val api = WorkspaceFiles(workspace())
        api.write("deep/nested/note.txt", "saved")
        assertEquals("saved", api.read("deep/nested/note.txt"))
    }

    @Test
    fun traversalRejected() {
        val api = WorkspaceFiles(workspace())
        try {
            api.write("../escape", "x")
            throw AssertionError("Traversal must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }

    @Test
    fun sizeLimitRejectsOversizedReadAndWrite() {
        val api = WorkspaceFiles(workspace())
        api.write("a", "123")
        try {
            api.read("a", 1)
            throw AssertionError("Oversized read must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
        try {
            api.write("b", "123", maxBytes = 2)
            throw AssertionError("Oversized write must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }
}
