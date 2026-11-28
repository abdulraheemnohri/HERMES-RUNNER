package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RuntimeArtifactContractTest {
    private val valid = RuntimeArtifact(
        version = "0.1.0",
        abi = "arm64-v8a",
        url = "https://downloads.example.invalid/runtime.zip",
        sha256 = "a".repeat(64),
        upstreamCommit = "0123456789abcdef0123456789abcdef01234567"
    )

    @Test
    fun acceptsPinnedArm64Artifact() {
        valid.validateFor("arm64-v8a")
        assertEquals("0.1.0", valid.asPayload().version)
    }

    @Test
    fun rejectsAbiMismatch() {
        assertThrows(IllegalArgumentException::class.java) {
            valid.validateFor("x86_64")
        }
    }

    @Test
    fun rejectsUnpinnedOrInsecureArtifact() {
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(url = "http://downloads.example.invalid/runtime.zip").validateFor("arm64-v8a")
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(sha256 = "not-a-real-pin").validateFor("arm64-v8a")
        }
    }

    @Test
    fun rejectsNonCommitRevision() {
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(upstreamCommit = "main").validateFor("arm64-v8a")
        }
    }
}
