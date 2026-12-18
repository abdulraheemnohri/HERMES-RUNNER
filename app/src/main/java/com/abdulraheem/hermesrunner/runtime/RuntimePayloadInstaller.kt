package com.abdulraheem.hermesrunner.runtime

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.nio.file.Files
import java.util.zip.ZipInputStream

/**
 * Installs a ZIP runtime payload into app-private storage.
 *
 * The caller must invoke this from Dispatchers.IO (or another worker thread).
 * Artifacts are never trusted by URL alone: the expected SHA-256 must come
 * from a separately reviewed/pinned release manifest.
 */
class RuntimePayloadInstaller(
    private val runtimeRoot: File,
    private val maxDownloadBytes: Long = 512L * 1024L * 1024L,
    private val maxExpandedBytes: Long = 1024L * 1024L * 1024L,
    private val maxEntries: Int = 20_000
) {
    data class Payload(
        val url: String,
        val sha256: String,
        val version: String,
        val expectedAbi: String? = null,
        val expectedUpstreamCommit: String? = null,
        val executablePaths: List<String> = emptyList()
    )

    data class Result(
        val installedDirectory: File,
        val version: String,
        val sha256: String
    )

    fun install(payload: Payload): Result {
        require(payload.url.startsWith("https://")) { "Runtime downloads must use HTTPS" }
        require(payload.sha256.matches(Regex("^[a-fA-F0-9]{64}$"))) { "Invalid SHA-256 pin" }
        require(payload.version.matches(Regex("^[A-Za-z0-9._+-]{1,64}$"))) { "Invalid version label" }

        val parent = runtimeRoot.absoluteFile.parentFile
            ?: error("Runtime directory has no parent")
        check(parent.mkdirs() || parent.isDirectory) { "Cannot create runtime parent" }
        val download = File(parent, ".runtime-${payload.version}.download")
        val staging = File(parent, ".runtime-${payload.version}.staging")
        val backup = File(parent, ".${runtimeRoot.name}.backup")
        if (!runtimeRoot.exists() && backup.exists()) {
            check(backup.renameTo(runtimeRoot)) { "Could not recover previous runtime installation" }
        } else if (runtimeRoot.exists()) {
            deleteRecursively(backup)
        }
        deleteRecursively(download)
        deleteRecursively(staging)

        try {
            download(payload.url, download)
            val actualHash = sha256(download)
            check(actualHash.equals(payload.sha256, ignoreCase = true)) {
                "Runtime archive SHA-256 mismatch"
            }
            extractZip(download, staging)
            markAdditionalExecutables(staging, payload.executablePaths)
            if (payload.expectedAbi != null && payload.expectedUpstreamCommit != null) {
                val bundleVerifier = RuntimeBundleVerifier()
                bundleVerifier.prepareExecutablePermissions(staging)
                bundleVerifier.verify(staging, payload.expectedAbi, payload.expectedUpstreamCommit)
            }

            // The version marker is written only after the complete extraction.
            File(staging, ".hermes-runner-runtime-version").writeText(payload.version)
            if (runtimeRoot.exists()) {
                check(runtimeRoot.renameTo(backup)) { "Could not move previous runtime aside" }
            }
            if (!staging.renameTo(runtimeRoot)) {
                if (backup.exists()) backup.renameTo(runtimeRoot)
                error("Could not activate staged runtime")
            }
            deleteRecursively(backup)
            return Result(runtimeRoot, payload.version, actualHash)
        } finally {
            download.delete()
            deleteRecursively(staging)
        }
    }

    private fun download(url: String, destination: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            requestMethod = "GET"
        }
        try {
            check(connection.responseCode in 200..299) {
                "Runtime download failed: HTTP ${connection.responseCode}"
            }
            val declaredLength = connection.contentLengthLong
            require(declaredLength <= maxDownloadBytes || declaredLength < 0) {
                "Runtime archive exceeds download limit"
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= maxDownloadBytes) { "Runtime archive exceeds download limit" }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractZip(archive: File, destination: File) {
        check(destination.mkdirs() || destination.isDirectory) { "Cannot create staging directory" }
        val canonicalRoot = destination.canonicalFile
        var expanded = 0L
        var entries = 0

        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                require(entries <= maxEntries) { "Runtime archive contains too many entries" }

                val target = File(canonicalRoot, entry.name).canonicalFile
                require(target.toPath().startsWith(canonicalRoot.toPath())) {
                    "Unsafe path in runtime archive: ${entry.name}"
                }

                if (entry.isDirectory) {
                    check(target.mkdirs() || target.isDirectory) { "Cannot create runtime directory" }
                } else {
                    check(target.parentFile?.let { it.mkdirs() || it.isDirectory } == true) {
                        "Cannot create runtime file parent"
                    }
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            expanded += count
                            require(expanded <= maxExpandedBytes) {
                                "Expanded runtime exceeds extraction limit"
                            }
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
                zip.closeEntry()
            }
        }

        // Executable permission is limited to files under bin/; never chmod the
        // whole extracted tree. Android still enforces ABI/linker constraints.
        val bin = File(destination, "bin")
        if (bin.isDirectory) {
            bin.walkTopDown().filter { it.isFile }.forEach { file ->
                check(file.setExecutable(true, true) || file.canExecute()) {
                    "Cannot mark runtime executable: ${file.name}"
                }
            }
        }
    }

    private fun markAdditionalExecutables(root: File, paths: List<String>) {
        val canonicalRoot = root.canonicalFile
        paths.forEach { relative ->
            require(relative.isNotBlank() && !relative.startsWith("/") && !relative.contains(92.toChar())) {
                "Runtime executable path must be relative"
            }
            require(relative.split("/").none { it.isBlank() || it == "." || it == ".." }) {
                "Runtime executable path contains an unsafe segment"
            }
            val file = File(root, relative).canonicalFile
            require(file.toPath().startsWith(canonicalRoot.toPath()) && file.isFile) {
                "Declared runtime executable is missing or outside bundle: $relative"
            }
            check(file.setExecutable(true, true) || file.canExecute()) {
                "Cannot mark runtime executable: $relative"
            }
        }
    }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory && !Files.isSymbolicLink(file.toPath())) {
            file.listFiles()?.forEach(::deleteRecursively)
        }
        if (file.exists() || Files.isSymbolicLink(file.toPath())) {
            check(file.delete()) { "Cannot remove temporary runtime data" }
        }
    }
}
