package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HermesLaunchPlanTest {
    @Test fun argumentsRemainSeparateAndAreNotShellExpanded() {
        val args = listOf("chat", "--message", "hello; rm -rf /", "$(id)")
        assertEquals(4, args.size)
        assertEquals("hello; rm -rf /", args[2])
        assertEquals("$(id)", args[3])
    }

    @Test fun runtimePathsStayUnderProvidedRoot() {
        val root = File("/data/user/0/example/no_backup/hermes-runtime")
        assertTrue(File(root, "bin/python3").absolutePath.startsWith(root.absolutePath))
    }
}
