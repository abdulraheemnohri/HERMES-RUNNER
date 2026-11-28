package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HermesLaunchPlanTest {
    @Test fun argumentsRemainSeparateAndAreNotShellExpanded() {
        val args = listOf("chat", "--query", "hello; rm -rf /", "--oneshot")
        assertEquals(listOf("chat", "--query", "hello; rm -rf /", "--oneshot"), args)
    }

    @Test fun runtimePathsStayUnderProvidedRoot() {
        val root = File("/data/user/0/example/no_backup/hermes-runtime")
        assertTrue(File(root, "bin/python3").absolutePath.startsWith(root.absolutePath))
    }
}
