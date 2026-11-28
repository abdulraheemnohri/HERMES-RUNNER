package com.abdulraheem.hermesrunner.runtime

import android.content.Context
import android.os.Build
import java.io.File

class HermesRuntime(context: Context) {
    val root = File(context.noBackupFilesDir, "hermes-runtime")
    val home = File(context.filesDir, "hermes-home")
    val workspaces = File(context.filesDir, "workspaces")
    val temp = File(context.cacheDir, "hermes-tmp")

    init {
        listOf(root, home, workspaces, temp).forEach {
            check(it.mkdirs() || it.isDirectory) { "Cannot create ${it.name}" }
        }
    }

    fun environment(): Map<String, String> = buildMap {
        put("HOME", home.absolutePath)
        put("HERMES_HOME", home.absolutePath)
        put("TMPDIR", temp.absolutePath)
        put("TEMP", temp.absolutePath)
        put("TMP", temp.absolutePath)
        put("PATH", listOf(File(root, "bin"), File(root, "usr/bin"))
            .filter { it.isDirectory }.joinToString(File.pathSeparator) +
            File.pathSeparator + System.getenv("PATH").orEmpty())
        put("LD_LIBRARY_PATH", listOf(
            File(root, "lib"),
            File(root, "runtime-libs/lib"),
            File(root, "tools/python/lib"),
            File(root, "tools/node/lib")
        ).filter { it.isDirectory }.joinToString(File.pathSeparator) +
            File.pathSeparator + System.getenv("LD_LIBRARY_PATH").orEmpty())
        put("HERMES_RUNTIME_DIR", File(root, "tools").absolutePath)
        put("PYTHONNOUSERSITE", "1")
        put("HERMES_RUNNER", "1")
        put("HERMES_RUNNER_ABI", Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
    }

    fun locatePython(): File? = listOf("bin/python3", "bin/python", "usr/bin/python3")
        .map { File(root, it) }.firstOrNull { it.isFile && it.canExecute() }

    fun locateHermesCli(): File? = listOf("bin/hermes", "usr/bin/hermes", "venv/bin/hermes")
        .map { File(root, it) }.firstOrNull { it.isFile && it.canExecute() }

    fun isInstalled(): Boolean = File(root, ".hermes-runner-runtime-version").isFile
}

data class HermesLaunchPlan(
    val executable: File,
    val arguments: List<String>,
    val workingDirectory: File,
    val environment: Map<String, String>
)

class HermesLauncher(private val runtime: HermesRuntime) {
    fun createPlan(arguments: List<String> = emptyList()): HermesLaunchPlan {
        check(runtime.isInstalled()) { "Hermes runtime is not installed" }
        val cli = runtime.locateHermesCli()
            ?: error("Hermes CLI is missing from the installed runtime")
        return HermesLaunchPlan(cli, arguments, runtime.home, runtime.environment())
    }
}
