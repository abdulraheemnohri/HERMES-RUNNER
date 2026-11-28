package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class RuntimeManifestVerifierTest {
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val publicPem = "-----BEGIN PUBLIC KEY-----\n" +
        Base64.getMimeEncoder(64, byteArrayOf(10)).encodeToString(pair.public.encoded) +
        "\n-----END PUBLIC KEY-----"

    private val json = "{\"schemaVersion\":1,\"version\":\"1.0.0\",\"abi\":\"arm64-v8a\"," +
        "\"archiveUrl\":\"https://example.invalid/runtime.zip\",\"archiveSha256\":\"" +
        "a".repeat(64) + "\",\"upstreamCommit\":\"0123456789abcdef0123456789abcdef01234567\"}"

    private fun sign(bytes: ByteArray): ByteArray {
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(pair.private)
        signer.update(bytes)
        return signer.sign()
    }

    @Test
    fun acceptsValidSignatureAndPinnedArtifact() {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val result = RuntimeManifestVerifier(publicPem).verify(bytes, sign(bytes), "arm64-v8a")
        assertEquals("1.0.0", result.manifest.version)
        assertEquals("arm64-v8a", result.artifact.abi)
    }

    @Test
    fun rejectsTamperedManifest() {
        val bytes = json.toByteArray(Charsets.UTF_8)
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifestVerifier(publicPem).verify(bytes + " ".toByteArray(), sign(bytes), "arm64-v8a")
        }
    }

    @Test
    fun rejectsAbiMismatchEvenWhenSignatureIsValid() {
        val bytes = json.toByteArray(Charsets.UTF_8)
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifestVerifier(publicPem).verify(bytes, sign(bytes), "x86_64")
        }
    }

    @Test
    fun rejectsUntrustedSignature() {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val invalid = sign("different".toByteArray())
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifestVerifier(publicPem).verify(bytes, invalid, "arm64-v8a")
        }
    }
}
