package com.abdulraheem.hermesrunner.runtime

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class DebianEnvironmentManifestTest {
    @Test
    fun verifiesDetachedSignatureAndDebianArm64Contract() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val publicPem = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(pair.public.encoded) +
            "\n-----END PUBLIC KEY-----"
        val manifest = DebianEnvironmentManifest(
            schemaVersion = 1,
            version = "debian13-test",
            distribution = "debian",
            suite = "trixie",
            architecture = "arm64",
            androidAbi = "arm64-v8a",
            prootArchiveUrl = "https://example.invalid/proot.zip",
            prootArchiveSha256 = "a".repeat(64),
            rootfsArchiveUrl = "https://example.invalid/rootfs.tar.xz",
            rootfsArchiveSha256 = "b".repeat(64)
        )
        val bytes = Gson().toJson(manifest).toByteArray(Charsets.UTF_8)
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(pair.private)
        signer.update(bytes)
        val signature = signer.sign()

        val verified = DebianEnvironmentManifestVerifier(publicPem).verify(bytes, signature, "arm64-v8a")
        assertEquals("trixie", verified.suite)
        assertEquals("debian13-test", verified.version)
    }

    @Test
    fun rejectsTamperedManifestBytes() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val publicPem = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getEncoder().encodeToString(pair.public.encoded) +
            "\n-----END PUBLIC KEY-----"
        val original = """{"schemaVersion":1,"version":"test","distribution":"debian","suite":"trixie","architecture":"arm64","androidAbi":"arm64-v8a","prootArchiveUrl":"https://example.invalid/p.zip","prootArchiveSha256":"${"a".repeat(64)}","rootfsArchiveUrl":"https://example.invalid/r.tar.xz","rootfsArchiveSha256":"${"b".repeat(64)}"}"""
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(pair.private)
        signer.update(original.toByteArray())
        val signature = signer.sign()
        try {
            DebianEnvironmentManifestVerifier(publicPem).verify(
                original.replace("\"version\":\"test\"", "\"version\":\"tampered\"").toByteArray(),
                signature,
                "arm64-v8a"
            )
            throw AssertionError("Tampered manifest must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("signature"))
        }
    }
    @Test
    fun rejectsUnsafeExecutablePathInSignedManifest() {
        val manifest = DebianEnvironmentManifest(
            schemaVersion = 1,
            version = "debian13-test",
            distribution = "debian",
            suite = "trixie",
            architecture = "arm64",
            androidAbi = "arm64-v8a",
            prootArchiveUrl = "https://example.invalid/proot.zip",
            prootArchiveSha256 = "a".repeat(64),
            rootfsArchiveUrl = "https://example.invalid/rootfs.tar.xz",
            rootfsArchiveSha256 = "b".repeat(64),
            prootExecutablePaths = listOf("bin/proot", "../../outside")
        )
        try {
            manifest.validate("arm64-v8a")
            throw AssertionError("Unsafe executable path must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("unsafe path"))
        }
    }

}
