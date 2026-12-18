package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProotDebianRuntimeTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun refusesToLaunchWithoutProotAndRootfs() {
        val base = temp.newFolder("app")
        val runtime = ProotDebianRuntime(
            base,
            File(base, "bin/proot"),
            File(base, "debian/rootfs")
        )
        val status = runtime.inspect()
        assertFalse(status.ready)
        assertFalse(status.prootAvailable)
        try {
            runtime.createShellPlan()
            fail("Launch must be blocked when runtime components are missing")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("PRoot"))
        }
    }

    @Test fun buildsArgumentVectorWithoutShellInterpolation() {
        val base = temp.newFolder("app")
        val proot = File(base, "bin/proot").apply {
            parentFile.mkdirs()
            writeText("#!/bin/sh\nexit 0\n")
            setExecutable(true)
        }
        val rootfs = File(base, "debian/rootfs").apply {
            resolve("etc").mkdirs()
            resolve("usr/bin").mkdirs()
            resolve("bin").mkdirs()
            resolve("etc/os-release").writeText("ID=debian\n")
            resolve(".hermes-debian-rootfs").writeText("sha256=test\n")
        }
        File(base, ".hermes-debian-environment").writeText("version=test\\n")
        val runtime = ProotDebianRuntime(base, proot, rootfs)
        val plan = runtime.createShellPlan(listOf("/bin/echo", "hello; touch /tmp/pwned"))
        assertEquals(proot, plan.executable)
        assertTrue(plan.arguments.contains("-r"))
        assertTrue(plan.arguments.contains(rootfs.absolutePath))
        assertTrue(plan.arguments.contains("hello; touch /tmp/pwned"))
        assertFalse(plan.arguments.any { it == "sh" || it == "-c" })
        assertTrue(plan.arguments.contains("HOME=/root"))
    }
}
