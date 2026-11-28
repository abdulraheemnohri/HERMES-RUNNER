package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PythonRuntimeProbeTest {
    @Test
    fun reportsMissingRuntimeWithoutLaunchingAnything() {
        val missing = File("build/nonexistent-hermes-python-runtime")
        missing.deleteRecursively()
        val report = PythonRuntimeProbe(missing).run()

        assertFalse(report.isUsable)
        assertTrue(report.failedChecks.contains("runtime-installed"))
    }

    @Test
    fun reportRequiresExecutableAndNoFailedChecks() {
        val report = PythonRuntimeProbe.Report(
            executable = "/app/private/python",
            version = "3.12.1",
            architecture = "aarch64",
            passedChecks = listOf("python-startup"),
            failedChecks = emptyList(),
            details = "ok"
        )
        assertTrue(report.isUsable)
    }

    @Test
    fun failedCheckMakesReportUnusable() {
        val report = PythonRuntimeProbe.Report(
            executable = "/app/private/python",
            version = "3.12.1",
            architecture = "aarch64",
            passedChecks = listOf("python-startup"),
            failedChecks = listOf("subprocess"),
            details = "child process failed"
        )
        assertFalse(report.isUsable)
    }
}
