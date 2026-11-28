package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RuntimeBundleVerifierTest {
    private val commit = "0123456789abcdef0123456789abcdef01234567"

    private fun makeBundle(
        pythonVersion: String = "3.12.8",
        pythonPath: String = "bin/python3",
        hermesPath: String = "bin/hermes",
        abi: String = "arm64-v8a",
        upstreamCommit: String = commit
    ): File {
        val root = Files.createTempDirectory("hermes-bundle-test").toFile()
        val python = File(root, pythonPath)
        val hermes = File(root, hermesPath)
        python.parentFile.mkdirs()
        hermes.parentFile.mkdirs()
        python.writeText("#!/bin/sh\nexit 0\n")
        hermes.writeText("#!/bin/sh\nexit 0\n")
        python.setExecutable(true)
        hermes.setExecutable(true)
        val descriptor = RuntimeBundleDescriptor(
            formatVersion = 1,
            distribution = RuntimeBundleVerifier.DISTRIBUTION_ID,
            abi = abi,
            pythonVersion = pythonVersion,
            pythonExecutable = pythonPath,
            hermesExecutable = hermesPath,
            upstreamCommit = upstreamCommit
        )
        File(root, RuntimeBundleVerifier.DESCRIPTOR_FILE).writeText(
            com.google.gson.Gson().toJson(descriptor)
        )
        return root
    }

    @Test
    fun acceptsValidAndroidArm64Bundle() {
        val root = makeBundle()
        val result = RuntimeBundleVerifier().verify(root, "arm64-v8a", commit)
        assertEquals("3.12.8", result.descriptor.pythonVersion)
        assertEquals("hermes", result.hermes.name)
    }

    @Test
    fun rejectsPythonOutsideSupportedRange() {
        val root = makeBundle(pythonVersion = "3.10.14")
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeBundleVerifier().verify(root, "arm64-v8a", commit)
        }
    }

    @Test
    fun rejectsWrongAbi() {
        val root = makeBundle(abi = "x86_64")
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeBundleVerifier().verify(root, "arm64-v8a", commit)
        }
    }

    @Test
    fun rejectsCommitMismatch() {
        val root = makeBundle(upstreamCommit = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeBundleVerifier().verify(root, "arm64-v8a", commit)
        }
    }

    @Test
    fun rejectsPathTraversal() {
        val root = makeBundle(pythonPath = "../outside")
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeBundleVerifier().verify(root, "arm64-v8a", commit)
        }
    }
}
