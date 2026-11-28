package com.abdulraheem.hermesrunner.runtime

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Device-side probe for a provisioned Python runtime.
 * This validates a reviewed payload on the target Android device; it does not
 * download or select a runtime and does not claim full Hermes compatibility.
 */
class PythonRuntimeProbe(
    private val runtimeDirectory: File,
    private val timeoutSeconds: Long = 20
) {
    data class Report(
        val executable: String?,
        val version: String?,
        val architecture: String?,
        val passedChecks: List<String>,
        val failedChecks: List<String>,
        val details: String
    ) {
        val isUsable: Boolean
            get() = executable != null && failedChecks.isEmpty()
    }

    private val candidates = listOf(
        "bin/python3", "bin/python", "usr/bin/python3", "usr/bin/python"
    )

    fun run(): Report {
        val marker = File(runtimeDirectory, ".hermes-runner-runtime-version")
        if (!runtimeDirectory.isDirectory || !marker.isFile) {
            return Report(null, null, null, emptyList(), listOf("runtime-installed"),
                "No installed runtime marker was found.")
        }

        val executable = candidates.map { File(runtimeDirectory, it) }
            .firstOrNull { it.isFile && it.canExecute() }
            ?: return Report(null, null, null, emptyList(), listOf("python-executable"),
                "No executable Python was found in the expected runtime locations.")

        val versionResult = execute(executable, listOf("--version"))
        if (versionResult.exitCode != 0) {
            return Report(executable.absolutePath, null, null, emptyList(),
                listOf("python-startup"), versionResult.output)
        }

        val script = """
import sys, json, ssl, sqlite3, ctypes, subprocess, tempfile, pathlib, bz2, lzma, zlib, hashlib, readline
print(json.dumps({
  "version": list(sys.version_info[:3]),
  "machine": __import__("platform").machine()
}))
child = subprocess.run([sys.executable, "-c", "print('child-ok')"],
                       capture_output=True, text=True, timeout=10)
assert child.returncode == 0 and "child-ok" in child.stdout
""".trimIndent()

        val checks = execute(executable, listOf("-c", script))
        val output = versionResult.output + "\n" + checks.output
        if (checks.exitCode != 0) {
            return Report(executable.absolutePath, parseVersion(versionResult.output), null,
                emptyList(), listOf("stdlib-imports", "subprocess"), output)
        }

        val version = parseVersion(output)
        val architecture = Regex("""machine.{0,12}([A-Za-z0-9_]+)""")
            .find(output)?.groupValues?.getOrNull(1)
        val versionParts = version?.split(".")?.mapNotNull { it.toIntOrNull() }
        val versionAllowed = versionParts != null && versionParts.size >= 2 &&
            versionParts[0] == 3 && versionParts[1] in 11..14
        val archAllowed = architecture == "aarch64" || architecture == "arm64"

        val passed = mutableListOf("python-startup", "stdlib-imports", "subprocess")
        val failed = mutableListOf<String>()
        if (!versionAllowed) failed += "python-version-3.11-to-3.14"
        else passed += "python-version"
        if (!archAllowed) failed += "arm64-architecture"
        else passed += "arm64-architecture"

        return Report(executable.absolutePath, version, architecture, passed, failed, output)
    }

    private data class Execution(val exitCode: Int, val output: String)

    private fun execute(executable: File, args: List<String>): Execution {
        return try {
            val process = ProcessBuilder(listOf(executable.absolutePath) + args)
                .directory(runtimeDirectory)
                .redirectErrorStream(true)
                .apply {
                    environment()["HOME"] = runtimeDirectory.absolutePath
                    environment()["TMPDIR"] = File(runtimeDirectory, "tmp").apply { mkdirs() }.absolutePath
                    environment()["PATH"] = File(runtimeDirectory, "bin").absolutePath +
                        File.pathSeparator + (environment()["PATH"] ?: "")
                    environment()["LD_LIBRARY_PATH"] = listOf(
                        File(runtimeDirectory, "lib"),
                        File(runtimeDirectory, "runtime-libs/lib"),
                        File(runtimeDirectory, "tools/python/lib"),
                        File(runtimeDirectory, "tools/node/lib")
                    ).filter { it.isDirectory }.joinToString(File.pathSeparator) +
                        File.pathSeparator + (environment()["LD_LIBRARY_PATH"] ?: "")
                    environment()["HERMES_RUNTIME_DIR"] = File(runtimeDirectory, "tools").absolutePath
                    environment()["PYTHONNOUSERSITE"] = "1"
                }
                .start()

            val output = StringBuilder()
            val reader = Thread {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> output.appendLine(line) }
                }
            }.apply { isDaemon = true; start() }

            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return Execution(-1, "Python probe timed out after " +
                    timeoutSeconds.toString() + " seconds")
            }
            reader.join(1_000)
            Execution(process.exitValue(), output.toString())
        } catch (error: Exception) {
            Execution(-1, "Python launch error: " +
                (error.message ?: error.javaClass.simpleName))
        }
    }

    private fun parseVersion(output: String): String? {
        val jsonVersion = Regex("""version.{0,12}\[([0-9]+),\s*([0-9]+),\s*([0-9]+)\]""")
            .find(output)
        if (jsonVersion != null) {
            return jsonVersion.groupValues.drop(1).joinToString(".")
        }
        return Regex("""Python ([0-9]+\.[0-9]+(?:\.[0-9]+)?)""")
            .find(output)?.groupValues?.get(1)
    }
}
