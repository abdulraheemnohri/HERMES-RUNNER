package com.abdulraheem.hermesrunner.runtime

import android.content.Context
import android.os.Build
import com.google.gson.Gson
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

    fun environment(workspace: File? = null): Map<String, String> = buildMap {
        val selectedHome = workspace?.let { File(it, "home") } ?: home
        val selectedTemp = workspace?.let { File(it, "tmp") } ?: temp
        listOf(selectedHome, selectedTemp).forEach { check(it.mkdirs() || it.isDirectory) }

        put("HOME", selectedHome.absolutePath)
        put("HERMES_HOME", selectedHome.absolutePath)
        put("TMPDIR", selectedTemp.absolutePath)
        put("TEMP", selectedTemp.absolutePath)
        put("TMP", selectedTemp.absolutePath)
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

    /**
     * Resolve only the paths declared in the verified bundle descriptor.
     * This prevents silently launching an unrelated executable from a stale
     * directory when a runtime update changes its internal layout.
     */
    private fun descriptor(): RuntimeBundleDescriptor? = runCatching {
        val file = File(root, RuntimeBundleVerifier.DESCRIPTOR_FILE)
        require(file.isFile && file.length() in 1..RuntimeBundleVerifier.MAX_DESCRIPTOR_BYTES)
        Gson().fromJson(file.readText(Charsets.UTF_8), RuntimeBundleDescriptor::class.java)
    }.getOrNull()

    private fun resolveDeclared(relative: String?): File? {
        if (relative.isNullOrBlank() || relative.startsWith("/") || relative.contains(92.toChar())) return null
        val segments = relative.split("/")
        if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
        val base = root.canonicalFile
        val candidate = File(root, relative).canonicalFile
        if (!candidate.toPath().startsWith(base.toPath())) return null
        return candidate.takeIf { it.isFile && it.canExecute() }
    }

    fun locatePython(): File? = resolveDeclared(descriptor()?.pythonExecutable)

    /** The Hermes console-script wrapper is a Python script, not a native ELF binary. */
    fun locateHermesCli(): File? = resolveDeclared(descriptor()?.hermesExecutable)

    fun isInstalled(): Boolean = File(root, ".hermes-runner-runtime-version").isFile
}

data class HermesLaunchPlan(
    val executable: File,
    val arguments: List<String>,
    val workingDirectory: File,
    val environment: Map<String, String>
)

class HermesLauncher(private val runtime: HermesRuntime) {
    fun createPlan(arguments: List<String> = emptyList(), workspace: File? = null): HermesLaunchPlan {
        check(runtime.isInstalled()) { "Hermes runtime is not installed" }
        val python = runtime.locatePython()
            ?: error("Android-compatible Python executable is missing from the installed runtime")
        val cliScript = runtime.locateHermesCli()
            ?: error("Hermes CLI entry-point script is missing from the installed runtime")
        // Hermes is installed as a Python console-script wrapper. Invoke it
        // through the bundled interpreter instead of relying on a desktop
        // shebang such as /usr/bin/env python3.
        return HermesLaunchPlan(
            python,
            listOf(cliScript.absolutePath) + arguments,
            workspace ?: runtime.home,
            runtime.environment(workspace)
        )
    }
}
