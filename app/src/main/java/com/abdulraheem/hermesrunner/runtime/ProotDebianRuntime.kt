package com.abdulraheem.hermesrunner.runtime

import java.io.File

/**
 * Builds safe, argument-vector based PRoot commands for a Debian rootfs.
 *
 * PRoot does not provide a real kernel or real root privileges. The -0 flag
 * emulates UID 0 inside the guest; Android still enforces app UID and SELinux.
 * This class deliberately refuses to bootstrap an unverified binary/rootfs.
 */
class ProotDebianRuntime(
    private val appData: File,
    private val prootExecutable: File,
    private val rootfs: File,
    private val home: File = File(appData, "debian-home"),
    private val tmp: File = File(appData, "debian-tmp")
) {
    data class LaunchPlan(
        val executable: File,
        val arguments: List<String>,
        val workingDirectory: File,
        val environment: Map<String, String>
    )

    data class Status(
        val prootAvailable: Boolean,
        val rootfsAvailable: Boolean,
        val debianReleaseAvailable: Boolean,
        val homeWritable: Boolean,
        val ready: Boolean,
        val detail: String
    )

    fun inspect(): Status {
        val appRoot = appData.canonicalFile
        fun isAppPrivate(file: File): Boolean = runCatching {
            val path = file.canonicalFile.toPath()
            path.startsWith(appRoot.toPath())
        }.getOrDefault(false)
        val environmentMarker = File(appData, ".hermes-debian-environment")
        val binaryOk = isAppPrivate(prootExecutable) && prootExecutable.isFile && prootExecutable.canExecute() && environmentMarker.isFile
        val rootOk = isAppPrivate(rootfs) && rootfs.isDirectory &&
            File(rootfs, "etc").isDirectory &&
            File(rootfs, "usr").isDirectory &&
            File(rootfs, "bin").exists()
        val releaseFile = File(rootfs, "etc/os-release")
        val releaseOk = releaseFile.isFile &&
            runCatching { releaseFile.readText().contains("ID=debian") }.getOrDefault(false) &&
            File(rootfs, ".hermes-debian-rootfs").isFile
        val homeOk = isAppPrivate(home) && (home.mkdirs() || home.isDirectory) && home.canWrite()
        val ready = binaryOk && rootOk && releaseOk && homeOk
        val detail = when {
            !binaryOk -> "Verified ARM64 PRoot executable is not installed"
            !rootOk -> "Debian root filesystem is not installed"
            !releaseOk -> "Debian release metadata is missing"
            !homeOk -> "Private Debian home directory is not writable"
            else -> "Signed Debian + PRoot environment is installed; run guest smoke tests"
        }
        return Status(binaryOk, rootOk, releaseOk, homeOk, ready, detail)
    }

    fun startShell(
        supervisor: RuntimeProcessSupervisor,
        command: List<String> = listOf("/bin/bash", "--login"),
        onOutput: (String) -> Unit,
        onExit: (RuntimeProcessSupervisor.ProcessResult) -> Unit,
        onStarted: (() -> Unit)? = null
    ) {
        val plan = createShellPlan(command)
        supervisor.start(
            executable = plan.executable,
            arguments = plan.arguments,
            workingDirectory = plan.workingDirectory,
            environment = plan.environment,
            onOutput = onOutput,
            onExit = onExit,
            onStarted = onStarted
        )
    }

    fun createShellPlan(command: List<String> = listOf("/bin/bash", "--login")): LaunchPlan {
        require(command.isNotEmpty()) { "Guest command cannot be empty" }
        require(command.none { it.indexOf('\u0000') >= 0 }) { "NUL is not allowed in guest arguments" }
        val status = inspect()
        check(status.ready) { status.detail }
        check(tmp.canonicalFile.toPath().startsWith(appData.canonicalFile.toPath()) &&
            (tmp.mkdirs() || tmp.isDirectory) && tmp.canWrite()) { "Private Debian tmp is not writable" }

        val guestHome = "/root"
        val guestTmp = "/tmp"
        val args = mutableListOf(
            "--link2symlink",
            "--kill-on-exit",
            "-0",
            "-r", rootfs.absolutePath,
            "-b", "${home.absolutePath}:$guestHome",
            "-b", "${tmp.absolutePath}:$guestTmp",
            "-w", guestHome,
            "/usr/bin/env", "-i",
            "HOME=$guestHome",
            "USER=root",
            "LOGNAME=root",
            "TMPDIR=$guestTmp",
            "TERM=${System.getenv("TERM") ?: "xterm-256color"}",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "LANG=C.UTF-8"
        )
        args.addAll(command)
        return LaunchPlan(
            executable = prootExecutable,
            arguments = args,
            workingDirectory = appData,
            environment = mapOf("HOME" to home.absolutePath, "TMPDIR" to tmp.absolutePath)
        )
    }
}
