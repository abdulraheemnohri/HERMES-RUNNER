package com.abdulraheem.hermesrunner.workspace

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WorkspaceManagerTest {
    @Test fun createsListsResolvesAndDeletesWorkspace() {
        val root = createTempDir(prefix = "hermes-workspaces")
        try {
            val manager = WorkspaceManager(root)
            val created = manager.create("Electrical Projects")
            assertTrue(created.directory.isDirectory)
            assertTrue(File(created.directory, "home").isDirectory)
            assertTrue(File(created.directory, "tmp").isDirectory)
            assertEquals(created, manager.resolve(created.id))
            assertEquals("Electrical Projects", manager.list().single().name)
            assertTrue(manager.delete(created.id))
            assertNull(manager.resolve(created.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun rejectsBlankAndOversizedNames() {
        val root = createTempDir(prefix = "hermes-workspaces")
        try {
            val manager = WorkspaceManager(root)
            assertTrue(runCatching { manager.create("  ") }.isFailure)
            assertTrue(runCatching { manager.create("x".repeat(49)) }.isFailure)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun refusesUnknownOrMalformedIds() {
        val root = createTempDir(prefix = "hermes-workspaces")
        try {
            val manager = WorkspaceManager(root)
            assertNull(manager.resolve("../outside"))
            assertFalse(manager.delete("not-a-uuid"))
        } finally {
            root.deleteRecursively()
        }
    }
}
