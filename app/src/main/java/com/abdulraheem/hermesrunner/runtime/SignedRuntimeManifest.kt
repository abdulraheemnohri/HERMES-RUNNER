package com.abdulraheem.hermesrunner.runtime

import com.google.gson.Gson
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class RuntimeReleaseManifest(
    val schemaVersion: Int,
    val version: String,
    val abi: String,
    val archiveUrl: String,
    val archiveSha256: String,
    val upstreamCommit: String
) {
    fun toArtifact(deviceAbi: String): RuntimeArtifact {
        require(schemaVersion == 1) { "Unsupported runtime manifest schema" }
        val artifact = RuntimeArtifact(version, abi, archiveUrl, archiveSha256, upstreamCommit)
        artifact.validateFor(deviceAbi)
        return artifact
    }
}

data class VerifiedRuntimeRelease(
    val manifest: RuntimeReleaseManifest,
    val artifact: RuntimeArtifact
)

/** Verifies RSA/SHA-256 over the exact manifest UTF-8 bytes before parsing JSON. */
class RuntimeManifestVerifier(
    private val publicKeyPem: String,
    private val gson: Gson = Gson()
) {
    fun verify(manifestBytes: ByteArray, signatureBytes: ByteArray, deviceAbi: String): VerifiedRuntimeRelease {
        require(manifestBytes.isNotEmpty() && manifestBytes.size <= MAX_MANIFEST_BYTES) {
            "Manifest is empty or exceeds size limit"
        }
        require(signatureBytes.isNotEmpty() && signatureBytes.size <= MAX_SIGNATURE_BYTES) {
            "Manifest signature is empty or exceeds size limit"
        }
        val keyText = publicKeyPem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .filterNot { it.isWhitespace() }
        require(keyText.isNotBlank()) { "Runtime signing public key is not configured" }
        val keyBytes = Base64.getDecoder().decode(keyText)
        val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(publicKey)
        verifier.update(manifestBytes)
        require(verifier.verify(signatureBytes)) { "Runtime manifest signature is invalid" }

        val parsed = gson.fromJson(String(manifestBytes, Charsets.UTF_8), RuntimeReleaseManifest::class.java)
            ?: error("Runtime manifest is empty")
        return VerifiedRuntimeRelease(parsed, parsed.toArtifact(deviceAbi))
    }

    companion object {
        const val MAX_MANIFEST_BYTES = 64 * 1024
        const val MAX_SIGNATURE_BYTES = 16 * 1024
    }
}

/** Fetches HTTPS manifest/signature resources with redirects disabled and strict size bounds. */
class SignedRuntimeManifestClient(
    private val verifier: RuntimeManifestVerifier,
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 20_000
) {
    fun fetch(manifestUrl: String, signatureUrl: String, deviceAbi: String): VerifiedRuntimeRelease {
        require(manifestUrl.startsWith("https://") && signatureUrl.startsWith("https://")) {
            "Manifest and signature URLs must use HTTPS"
        }
        val manifest = readHttps(manifestUrl, RuntimeManifestVerifier.MAX_MANIFEST_BYTES)
        val signature = readHttps(signatureUrl, RuntimeManifestVerifier.MAX_SIGNATURE_BYTES)
        return verifier.verify(manifest, signature, deviceAbi)
    }

    private fun readHttps(value: String, limit: Int): ByteArray {
        val connection = (URL(value).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = false
            requestMethod = "GET"
        }
        try {
            check(connection.responseCode in 200..299) {
                "Release metadata request failed with HTTP " + connection.responseCode
            }
            val length = connection.contentLengthLong
            require(length < 0 || length <= limit) { "Release metadata exceeds size limit" }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size().toLong() + count <= limit) {
                        "Release metadata exceeds size limit"
                    }
                    output.write(buffer, 0, count)
                }
            }
            return output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}
