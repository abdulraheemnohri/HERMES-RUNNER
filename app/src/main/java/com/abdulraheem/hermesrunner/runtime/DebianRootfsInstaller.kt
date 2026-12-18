package com.abdulraheem.hermesrunner.runtime

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Installs a Debian ARM64 rootfs TAR.XZ into app-private storage.
 *
 * The caller must supply a SHA-256 obtained from a separately authenticated
 * release manifest. Never pass a digest scraped from the same unauthenticated
 * download location.
 *
 * Device nodes and FIFOs are intentionally not recreated. PRoot binds the
 * Android /dev, /proc and /sys views into the guest instead.
 */
class DebianRootfsInstaller(
    private val rootfsDirectory: File,
    private val maxDownloadBytes: Long = 2L * 1024L * 1024L * 1024L,
    private val maxExpandedBytes: Long = 6L * 1024L * 1024L * 1024L,
    private val maxEntries: Int = 250_000
) {
    data class Result(val rootfs: File, val sha256: String, val expandedBytes: Long, val entries: Int)

    private data class PendingHardLink(val destination: Path, val targetName: String)

    fun install(url: String, expectedSha256: String): Result {
        require(url.startsWith("https://")) { "Debian rootfs must be downloaded over HTTPS" }
        require(expectedSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            "A pinned SHA-256 digest is required"
        }

        val parent = rootfsDirectory.absoluteFile.parentFile
            ?: error("Rootfs destination has no parent")
        check(parent.mkdirs() || parent.isDirectory) { "Cannot create rootfs parent" }
        val archive = File(parent, ".debian-rootfs.download")
        val staging = File(parent, ".debian-rootfs.staging")
        val backup = File(parent, ".debian-rootfs.backup")
        if (!rootfsDirectory.exists() && backup.exists()) {
            check(backup.renameTo(rootfsDirectory)) { "Could not recover previous Debian rootfs" }
        } else if (rootfsDirectory.exists()) {
            deleteTree(backup)
        }
        deleteTree(archive)
        deleteTree(staging)

        try {
            download(url, archive)
            val actual = sha256(archive)
            check(actual.equals(expectedSha256, ignoreCase = true)) {
                "Debian rootfs SHA-256 mismatch"
            }
            val stats = extractTarXz(archive, staging)
            val release = File(staging, "etc/os-release")
            require(release.isFile && release.readText().contains("ID=debian")) {
                "Archive is not a Debian root filesystem"
            }
            require(File(staging, "usr").isDirectory && File(staging, "bin").exists()) {
                "Debian root filesystem is incomplete"
            }

            File(staging, ".hermes-debian-rootfs").writeText("sha256=$actual\n")
            if (rootfsDirectory.exists()) {
                check(rootfsDirectory.renameTo(backup)) { "Could not move previous Debian rootfs aside" }
            }
            if (!staging.renameTo(rootfsDirectory)) {
                if (backup.exists()) backup.renameTo(rootfsDirectory)
                error("Could not activate Debian rootfs")
            }
            deleteTree(backup)
            return Result(rootfsDirectory, actual, stats.first, stats.second)
        } finally {
            archive.delete()
            deleteTree(staging)
        }
    }

    private fun download(url: String, destination: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = false
            requestMethod = "GET"
        }
        try {
            check(connection.responseCode in 200..299) {
                "Debian rootfs download failed: HTTP ${connection.responseCode}"
            }
            val declared = connection.contentLengthLong
            require(declared < 0 || declared <= maxDownloadBytes) {
                "Debian rootfs archive exceeds download limit"
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= maxDownloadBytes) { "Debian rootfs archive exceeds download limit" }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun extractTarXz(archive: File, destination: File): Pair<Long, Int> {
        check(destination.mkdirs() || destination.isDirectory) { "Cannot create rootfs staging directory" }
        val root = destination.toPath().toAbsolutePath().normalize()
        val pendingLinks = mutableListOf<PendingHardLink>()
        var expanded = 0L
        var count = 0

        XZCompressorInputStream(BufferedInputStream(FileInputStream(archive)), true).use { xz ->
            TarArchiveInputStream(xz).use { tar ->
                while (true) {
                    val entry = tar.nextTarEntry ?: break
                    count++
                    require(count <= maxEntries) { "Debian archive contains too many entries" }
                    val target = safeArchivePath(root, entry.name)

                    when {
                        entry.isDirectory -> {
                            ensureDirectory(root, target)
                        }
                        entry.isSymbolicLink -> {
                            ensureDirectory(root, target.parent)
                            createSafeSymlink(root, target, entry.linkName)
                        }
                        entry.isLink -> {
                            ensureDirectory(root, target.parent)
                            pendingLinks += PendingHardLink(target, entry.linkName)
                        }
                        entry.isFile -> {
                            ensureDirectory(root, target.parent)
                            require(isInsideRoot(root, target.toFile().canonicalFile.toPath())) {
                                "Archive file path resolves outside rootfs: ${entry.name}"
                            }
                            require(!Files.isSymbolicLink(target)) {
                                "Archive attempts to overwrite a symlink: ${entry.name}"
                            }
                            FileOutputStream(target.toFile()).use { output ->
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                while (true) {
                                    val bytes = tar.read(buffer)
                                    if (bytes < 0) break
                                    expanded += bytes
                                    require(expanded <= maxExpandedBytes) {
                                        "Expanded Debian rootfs exceeds extraction limit"
                                    }
                                    output.write(buffer, 0, bytes)
                                }
                                output.fd.sync()
                            }
                            if ((entry.mode and 0b001001001) != 0) {
                                target.toFile().setExecutable(true, false)
                            }
                        }
                        else -> {
                            // Character/block devices and FIFOs are supplied by
                            // PRoot bind mounts, not materialized as app-owned nodes.
                        }
                    }
                }
            }
        }

        // Resolve hard links after extraction so their target can appear later
        // in the tar stream. Only links inside the staging root are accepted.
        pendingLinks.forEach { link ->
            val source = safeArchivePath(root, link.targetName)
            require(isInsideRoot(root, source.toFile().canonicalFile.toPath())) {
                "Hard link target escapes rootfs"
            }
            require(Files.isRegularFile(source) && !Files.isSymbolicLink(source)) {
                "Hard link target is missing or is not a regular file: ${link.targetName}"
            }
            require(!Files.exists(link.destination)) { "Hard link destination already exists" }
            Files.createLink(link.destination, source)
        }

        return expanded to count
    }

    private fun safeArchivePath(root: Path, raw: String): Path {
        require(raw.isNotBlank() && !raw.startsWith("/") && '\\' !in raw) {
            "Unsafe absolute or malformed TAR path: $raw"
        }
        val normalized = root.resolve(raw).normalize()
        require(isInsideRoot(root, normalized)) { "TAR path escapes Debian rootfs: $raw" }
        return normalized
    }

    private fun createSafeSymlink(root: Path, link: Path, rawTarget: String) {
        require(rawTarget.isNotBlank() && '\\' !in rawTarget) { "Invalid symlink target" }
        val resolved = if (rawTarget.startsWith("/")) {
            root.resolve(rawTarget.removePrefix("/")).normalize()
        } else {
            link.parent.resolve(rawTarget).normalize()
        }
        require(isInsideRoot(root, resolved)) { "Symlink target escapes Debian rootfs: $rawTarget" }
        require(!Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            "Duplicate TAR symlink path"
        }
        val relativeTarget = link.parent.relativize(resolved).let { if (it.toString().isEmpty()) java.nio.file.Paths.get(".") else it }
        Files.createSymbolicLink(link, relativeTarget)
    }

    private fun ensureDirectory(root: Path, directory: Path?) {
        if (directory == null) return
        require(isInsideRoot(root, directory.normalize())) { "TAR directory escapes Debian rootfs" }
        Files.createDirectories(directory)
        require(isInsideRoot(root, directory.toFile().canonicalFile.toPath())) {
            "TAR directory resolves outside Debian rootfs"
        }
    }

    private fun isInsideRoot(root: Path, candidate: Path): Boolean =
        candidate.normalize().startsWith(root.normalize())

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

    private fun deleteTree(file: File) {
        if (file.isDirectory && !Files.isSymbolicLink(file.toPath())) {
            file.listFiles()?.forEach(::deleteTree)
        }
        if (file.exists() || Files.isSymbolicLink(file.toPath())) {
            check(file.delete()) { "Cannot remove temporary rootfs data: ${file.name}" }
        }
    }
}
