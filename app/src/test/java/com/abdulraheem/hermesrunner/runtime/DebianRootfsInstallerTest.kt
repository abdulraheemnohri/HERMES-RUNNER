package com.abdulraheem.hermesrunner.runtime

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class DebianRootfsInstallerTest {
    private fun archive(entries: List<Pair<TarArchiveEntry, ByteArray>>): File {
        val output = ByteArrayOutputStream()
        XZCompressorOutputStream(output).use { xz ->
            TarArchiveOutputStream(xz).use { tar ->
                entries.forEach { (entry, bytes) ->
                    if (entry.isFile) entry.size = bytes.size.toLong()
                    tar.putArchiveEntry(entry)
                    if (entry.isFile) tar.write(bytes)
                    tar.closeArchiveEntry()
                }
                tar.finish()
            }
        }
        return Files.createTempFile("debian-rootfs", ".tar.xz").toFile().apply {
            writeBytes(output.toByteArray())
        }
    }

    @Test
    fun extractsDebianFilesAndConvertsAbsoluteGuestSymlinks() {
        val archive = archive(listOf(
            TarArchiveEntry("etc/").apply { setMode(0b111101101) } to byteArrayOf(),
            TarArchiveEntry("etc/os-release") to "ID=debian\n".toByteArray(),
            TarArchiveEntry("usr/") to byteArrayOf(),
            TarArchiveEntry("usr/bin/") to byteArrayOf(),
            TarArchiveEntry("bin").apply { linkName = "/usr/bin"; setLinkFlag(TarArchiveEntry.LF_SYMLINK) } to byteArrayOf(),
            TarArchiveEntry("usr/bin/sh") to "#!/bin/sh\n".toByteArray()
        ))
        val root = Files.createTempDirectory("debian-rootfs-out").toFile()
        try {
            val stats = DebianRootfsInstaller(File(root, "rootfs")).extractTarXz(archive, File(root, "staging"))
            val staging = File(root, "staging")
            assertTrue(File(staging, "etc/os-release").isFile)
            assertTrue(File(staging, "usr/bin/sh").isFile)
            assertTrue(Files.isSymbolicLink(File(staging, "bin").toPath()))
            assertEquals("sh", File(staging, "bin/sh").name)
            assertTrue(stats.first > 0)
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsArchivePathTraversal() {
        val archive = archive(listOf(
            TarArchiveEntry("../escape") to "bad".toByteArray()
        ))
        val root = Files.createTempDirectory("debian-rootfs-out").toFile()
        try {
            try {
                DebianRootfsInstaller(File(root, "rootfs")).extractTarXz(archive, File(root, "staging"))
                throw AssertionError("Traversal entry must be rejected")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("escapes"))
            }
            assertTrue(!File(root.parentFile, "escape").exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsSymlinkTargetsOutsideRoot() {
        val archive = archive(listOf(
            TarArchiveEntry("escape").apply {
                linkName = "../../outside"
                setLinkFlag(TarArchiveEntry.LF_SYMLINK)
            } to byteArrayOf()
        ))
        val root = Files.createTempDirectory("debian-rootfs-out").toFile()
        try {
            try {
                DebianRootfsInstaller(File(root, "rootfs")).extractTarXz(archive, File(root, "staging"))
                throw AssertionError("Escaping symlink must be rejected")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("Symlink target escapes"))
            }
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }
}
