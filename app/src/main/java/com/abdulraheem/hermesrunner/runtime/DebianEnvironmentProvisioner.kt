package com.abdulraheem.hermesrunner.runtime

import com.google.gson.Gson
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class DebianEnvironmentManifest(
    val schemaVersion: Int,
    val version: String,
    val distribution: String,
    val suite: String,
    val architecture: String,
    val androidAbi: String,
    val prootArchiveUrl: String,
    val prootArchiveSha256: String,
    val rootfsArchiveUrl: String,
    val rootfsArchiveSha256: String,
    val prootExecutablePaths: List<String>? = null
) {
    fun validate(deviceAbi: String) {
        require(schemaVersion == 1) { "Unsupported Debian environment manifest schema" }
        require(distribution == "debian" && suite == "trixie") {
            "Only the pinned Debian 13 (trixie) distribution is currently supported"
        }
        require(architecture == "arm64" && androidAbi == "arm64-v8a" && deviceAbi == androidAbi) {
            "Debian environment is only published for Android ARM64 devices"
        }
        require(version.matches(Regex("^[A-Za-z0-9._+-]{1,64}$"))) { "Invalid Debian environment version" }
        require(prootArchiveUrl.startsWith("https://") && rootfsArchiveUrl.startsWith("https://")) {
            "PRoot and Debian artifacts must use HTTPS"
        }
        require(prootArchiveSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            "Invalid PRoot archive SHA-256"
        }
        require(rootfsArchiveSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            "Invalid Debian rootfs SHA-256"
        }
        val executablePaths = prootExecutablePaths ?: listOf("bin/proot")
        require("bin/proot" in executablePaths && executablePaths.isNotEmpty()) {
            "PRoot archive must declare bin/proot as an executable"
        }
        require(executablePaths.all { path ->
            path.isNotBlank() && !path.startsWith("/") && !path.contains(92.toChar()) &&
                path.split("/").none { it.isBlank() || it == "." || it == ".." }
        }) { "PRoot executable list contains an unsafe path" }
    }
}

/** RSA/SHA-256 detached signature verifier for the exact UTF-8 manifest bytes. */
class DebianEnvironmentManifestVerifier(
    private val publicKeyPem: String,
    private val gson: Gson = Gson()
) {
    fun verify(bytes: ByteArray, signatureBytes: ByteArray, deviceAbi: String): DebianEnvironmentManifest {
        require(bytes.isNotEmpty() && bytes.size <= MAX_MANIFEST_BYTES) { "Debian manifest is empty or too large" }
        require(signatureBytes.isNotEmpty() && signatureBytes.size <= MAX_SIGNATURE_BYTES) {
            "Debian manifest signature is empty or too large"
        }
        val keyText = publicKeyPem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .filterNot { it.isWhitespace() }
        require(keyText.isNotBlank()) { "Debian signing public key is not configured" }
        val key = KeyFactory.getInstance("RSA").generatePublic(
            X509EncodedKeySpec(Base64.getDecoder().decode(keyText))
        )
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(key)
        verifier.update(bytes)
        require(verifier.verify(signatureBytes)) { "Debian environment manifest signature is invalid" }
        val manifest = gson.fromJson(String(bytes, Charsets.UTF_8), DebianEnvironmentManifest::class.java)
            ?: error("Debian environment manifest is empty")
        manifest.validate(deviceAbi)
        return manifest
    }

    companion object {
        const val MAX_MANIFEST_BYTES = 64 * 1024
        const val MAX_SIGNATURE_BYTES = 16 * 1024
    }
}

class SignedDebianEnvironmentManifestClient(
    private val verifier: DebianEnvironmentManifestVerifier
) {
    fun fetch(manifestUrl: String, signatureUrl: String, deviceAbi: String): DebianEnvironmentManifest {
        require(manifestUrl.startsWith("https://") && signatureUrl.startsWith("https://")) {
            "Debian manifest and signature URLs must use HTTPS"
        }
        return verifier.verify(
            read(manifestUrl, DebianEnvironmentManifestVerifier.MAX_MANIFEST_BYTES),
            read(signatureUrl, DebianEnvironmentManifestVerifier.MAX_SIGNATURE_BYTES),
            deviceAbi
        )
    }

    private fun read(url: String, limit: Int): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = false
            requestMethod = "GET"
        }
        try {
            check(connection.responseCode in 200..299) {
                "Debian release metadata request failed: HTTP ${connection.responseCode}"
            }
            val declared = connection.contentLengthLong
            require(declared < 0 || declared <= limit) { "Debian release metadata exceeds size limit" }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= limit) { "Debian release metadata exceeds size limit" }
                    output.write(buffer, 0, count)
                }
            }
            return output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Installs a signed PRoot archive and a separately pinned Debian rootfs.
 * No default URLs or public keys are embedded in the application.
 */
class DebianEnvironmentProvisioner(
    private val manifestClient: SignedDebianEnvironmentManifestClient,
    private val appData: File,
    private val deviceAbi: String
) {
    data class Result(
        val version: String,
        val prootExecutable: File,
        val rootfs: File,
        val rootfsExpandedBytes: Long
    )

    fun install(manifestUrl: String, signatureUrl: String): Result {
        val manifest = manifestClient.fetch(manifestUrl, signatureUrl, deviceAbi)
        check(deviceAbi == "arm64-v8a") { "Unsupported device ABI: $deviceAbi" }
        check(appData.mkdirs() || appData.isDirectory) { "Cannot create Debian app data directory" }
        val completionMarker = File(appData, ".hermes-debian-environment")
        if (completionMarker.exists() || java.nio.file.Files.isSymbolicLink(completionMarker.toPath())) {
            check(completionMarker.delete()) { "Could not invalidate previous Debian environment marker" }
        }

        val prootBundle = File(appData, "proot-bundle")
        val prootInstaller = RuntimePayloadInstaller(prootBundle)
        prootInstaller.install(
            RuntimePayloadInstaller.Payload(
                url = manifest.prootArchiveUrl,
                sha256 = manifest.prootArchiveSha256,
                version = manifest.version + "-proot",
                executablePaths = manifest.prootExecutablePaths ?: listOf("bin/proot")
            )
        )
        val proot = File(prootBundle, "bin/proot").canonicalFile
        require(proot.path.startsWith(prootBundle.canonicalPath + File.separator) &&
            proot.isFile && proot.canExecute()) {
            "Signed PRoot bundle must contain an executable bin/proot"
        }

        val rootfs = File(appData, "rootfs")
        val installedRootfs = DebianRootfsInstaller(rootfs).install(
            manifest.rootfsArchiveUrl,
            manifest.rootfsArchiveSha256
        )
        File(appData, ".hermes-debian-environment").writeText(
            "version=${manifest.version}\n" +
                "suite=${manifest.suite}\n" +
                "abi=${manifest.androidAbi}\n" +
                "proot_sha256=${manifest.prootArchiveSha256}\n" +
                "rootfs_sha256=${manifest.rootfsArchiveSha256}\n"
        )
        return Result(manifest.version, proot, installedRootfs.rootfs, installedRootfs.expandedBytes)
    }
}
