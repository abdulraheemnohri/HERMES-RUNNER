package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuntimePayloadInstallerTest {
    @Test
    fun rejectsNonHttpsPayloadUrls() {
        val installer = RuntimePayloadInstaller(File("build/test-runtime"))
        try {
            installer.install(
                RuntimePayloadInstaller.Payload(
                    url = "http://example.invalid/runtime.zip",
                    sha256 = "0".repeat(64),
                    version = "test"
                )
            )
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("HTTPS"))
            return
        }
        throw AssertionError("HTTP payload URL should be rejected")
    }

    @Test
    fun rejectsMalformedSha256Pins() {
        val installer = RuntimePayloadInstaller(File("build/test-runtime"))
        try {
            installer.install(
                RuntimePayloadInstaller.Payload(
                    url = "https://example.invalid/runtime.zip",
                    sha256 = "not-a-hash",
                    version = "test"
                )
            )
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("SHA-256"))
            return
        }
        throw AssertionError("Malformed digest should be rejected")
    }

    @Test
    fun versionLabelCannotContainPathTraversal() {
        val installer = RuntimePayloadInstaller(File("build/test-runtime"))
        try {
            installer.install(
                RuntimePayloadInstaller.Payload(
                    url = "https://example.invalid/runtime.zip",
                    sha256 = "0".repeat(64),
                    version = "../escape"
                )
            )
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("version"))
            return
        }
        throw AssertionError("Unsafe version should be rejected")
    }
}
