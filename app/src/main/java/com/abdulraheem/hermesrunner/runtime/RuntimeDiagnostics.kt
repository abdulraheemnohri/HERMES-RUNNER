package com.abdulraheem.hermesrunner.runtime

import android.content.Context
import android.os.Build
import android.os.StatFs

data class DiagnosticCheck(val name: String, val passed: Boolean, val detail: String)

data class RuntimeDiagnosticsReport(
    val supportedAbis: List<String>,
    val sdkInt: Int,
    val appDataWritable: Boolean,
    val runtimeInstalled: Boolean,
    val pythonExecutablePresent: Boolean,
    val hermesExecutablePresent: Boolean,
    val freeBytes: Long,
    val checks: List<DiagnosticCheck>
)

class RuntimeDiagnostics(context: Context) {
    private val runtime = HermesRuntime(context)

    fun inspect(): RuntimeDiagnosticsReport {
        val python = runtime.locatePython()
        val hermes = runtime.locateHermesCli()
        val writable = runtime.home.canWrite() && runtime.workspaces.canWrite()
        val free = StatFs(runtime.root.absolutePath).availableBytes
        val checks = listOf(
            DiagnosticCheck("64-bit ARM ABI",
                Build.SUPPORTED_ABIS.any { it == "arm64-v8a" || it == "aarch64" },
                Build.SUPPORTED_ABIS.joinToString()),
            DiagnosticCheck("App-private storage", writable, runtime.root.absolutePath),
            DiagnosticCheck("Runtime marker", runtime.isInstalled(),
                if (runtime.isInstalled()) "Installed marker found" else "Not installed"),
            DiagnosticCheck("Python executable", python != null, python?.absolutePath ?: "Not found"),
            DiagnosticCheck("Hermes CLI", hermes != null, hermes?.absolutePath ?: "Not found")
        )
        return RuntimeDiagnosticsReport(Build.SUPPORTED_ABIS.toList(), Build.VERSION.SDK_INT,
            writable, runtime.isInstalled(), python != null, hermes != null, free, checks)
    }
}
