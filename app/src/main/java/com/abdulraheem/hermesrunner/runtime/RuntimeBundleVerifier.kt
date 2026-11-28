package com.abdulraheem.hermesrunner.runtime

import com.google.gson.Gson
import java.io.File

/**
 * Describes the layout of a HERMES-RUNNER Android/Bionic distribution.
 * The descriptor is shipped at the archive root as hermes-runner-runtime.json.
 */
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
    fun verify(
        root: File,
        expectedAbi: String,
        expectedUpstreamCommit: String
    ): VerifiedRuntimeBundle {
        require(root.isDirectory) { "Runtime staging directory does not exist" }
        val descriptorFile = File(root, DESCRIPTOR_FILE)
        require(descriptorFile.isFile && descriptorFile.length() in 1..MAX_DESCRIPTOR_BYTES) {
            "Runtime descriptor is missing or invalid"
        }
        val descriptor = gson.fromJson(
            descriptorFile.readText(Charsets.UTF_8),
            RuntimeBundleDescriptor::class.java
        ) ?: error("Runtime descriptor is empty")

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

    private fun resolveExecutable(root: File, relative: String, label: String): File {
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
        require(file.isFile && file.canExecute()) { "$label executable is missing or not executable" }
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
