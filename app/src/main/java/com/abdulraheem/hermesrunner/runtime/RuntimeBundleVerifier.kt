package com.abdulraheem.hermesrunner.runtime

import com.google.gson.Gson
import java.io.File

data class RuntimeBundleDescriptor(
    val formatVersion: Int,
    val distribution: String,
    val abi: String,
    val pythonVersion: String,
    val pythonExecutable: String,
    val hermesExecutable: String,
    val upstreamCommit: String,
    val nodeExecutable: String? = null,
    val uvExecutable: String? = null
)

data class VerifiedRuntimeBundle(
    val descriptor: RuntimeBundleDescriptor,
    val python: File,
    val hermes: File,
    val node: File?,
    val uv: File?
)

class RuntimeBundleVerifier(private val gson: Gson = Gson()) {
    fun prepareExecutablePermissions(root: File) {
        require(root.isDirectory) { "Runtime staging directory does not exist" }
        val descriptor = readDescriptor(root)
        listOfNotNull(
            descriptor.pythonExecutable,
            descriptor.hermesExecutable,
            descriptor.nodeExecutable,
            descriptor.uvExecutable
        ).forEach { relative ->
            val file = resolveFile(root, relative, "Runtime executable")
            require(file.setExecutable(true, true) || file.canExecute()) {
                "Cannot mark runtime executable: ${file.name}"
            }
        }
    }

    fun verify(root: File, expectedAbi: String, expectedUpstreamCommit: String): VerifiedRuntimeBundle {
        require(root.isDirectory) { "Runtime staging directory does not exist" }
        val descriptor = readDescriptor(root)
        require(descriptor.formatVersion == 1) { "Unsupported runtime bundle format" }
        require(descriptor.distribution == DISTRIBUTION_ID) { "Unexpected runtime distribution" }
        require(descriptor.abi == expectedAbi && descriptor.abi == "arm64-v8a") {
            "Runtime bundle ABI does not match this device"
        }
        require(descriptor.upstreamCommit.matches(COMMIT_PATTERN) &&
            descriptor.upstreamCommit.equals(expectedUpstreamCommit, ignoreCase = true)) {
            "Runtime bundle Hermes commit does not match signed release metadata"
        }
        require(descriptor.pythonVersion.matches(PYTHON_PATTERN)) {
            "Runtime bundle Python version must be 3.11 through 3.14"
        }
        val majorMinor = descriptor.pythonVersion.split(".").take(2).map(String::toInt)
        require(majorMinor[0] == 3 && majorMinor[1] in 11..14) {
            "Unsupported Python version in runtime bundle"
        }
        val python = resolveExecutable(root, descriptor.pythonExecutable, "Python")
        val hermes = resolveExecutable(root, descriptor.hermesExecutable, "Hermes CLI")
        val node = descriptor.nodeExecutable?.let { resolveExecutable(root, it, "Node.js") }
        val uv = descriptor.uvExecutable?.let { resolveExecutable(root, it, "uv") }
        return VerifiedRuntimeBundle(descriptor, python, hermes, node, uv)
    }

    private fun readDescriptor(root: File): RuntimeBundleDescriptor {
        val file = File(root, DESCRIPTOR_FILE)
        require(file.isFile && file.length() in 1..MAX_DESCRIPTOR_BYTES) {
            "Runtime descriptor is missing or invalid"
        }
        return gson.fromJson(file.readText(Charsets.UTF_8), RuntimeBundleDescriptor::class.java)
            ?: error("Runtime descriptor is empty")
    }

    private fun resolveExecutable(root: File, relative: String, label: String): File {
        val file = resolveFile(root, relative, label)
        require(file.canExecute()) { "$label executable is not executable" }
        return file
    }

    private fun resolveFile(root: File, relative: String, label: String): File {
        require(relative.isNotBlank() && !relative.startsWith("/") && '\\' !in relative) {
            "$label path must be a relative POSIX path"
        }
        val segments = relative.split("/")
        require(segments.none { it.isBlank() || it == "." || it == ".." }) {
            "$label path contains an unsafe segment"
        }
        val canonicalRoot = root.canonicalFile
        val file = File(root, relative).canonicalFile
        require(file.toPath().startsWith(canonicalRoot.toPath())) { "$label path escapes runtime root" }
        require(file.isFile) { "$label file is missing" }
        return file
    }

    companion object {
        const val DESCRIPTOR_FILE = "hermes-runner-runtime.json"
        const val DISTRIBUTION_ID = "hermes-runner-android"
        const val MAX_DESCRIPTOR_BYTES = 32 * 1024
        private val COMMIT_PATTERN = Regex("^[a-fA-F0-9]{40}$")
        private val PYTHON_PATTERN = Regex("^3\\.(?:11|12|13|14)\\.[0-9]+$")
    }
}
