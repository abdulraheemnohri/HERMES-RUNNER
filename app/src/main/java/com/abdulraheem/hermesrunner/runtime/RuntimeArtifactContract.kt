package com.abdulraheem.hermesrunner.runtime

/**
 * Metadata contract for a future app-private Android runtime distribution.
 *
 * This deliberately accepts only a concrete, reviewed artifact. It does not
 * manufacture URLs or hashes and it does not treat a Termux .deb as an APK
 * runtime. A release pipeline must publish the archive and its SHA-256 pin.
 */
data class RuntimeArtifact(
    val version: String,
    val abi: String,
    val url: String,
    val sha256: String,
    val upstreamCommit: String
) {
    fun validateFor(deviceAbi: String) {
        require(version.matches(Regex("^[A-Za-z0-9._+-]{1,64}$"))) {
            "Invalid runtime version"
        }
        require(abi == "arm64-v8a") { "Only arm64-v8a runtime artifacts are currently supported" }
        require(deviceAbi == abi) { "Runtime ABI $abi does not match device ABI $deviceAbi" }
        require(url.startsWith("https://")) { "Runtime artifact must use HTTPS" }
        require(sha256.matches(Regex("^[a-fA-F0-9]{64}$"))) { "Runtime artifact needs a pinned SHA-256" }
        require(upstreamCommit.matches(Regex("^[a-fA-F0-9]{40}$"))) {
            "Upstream Hermes revision must be a full 40-character commit"
        }
    }

    fun asPayload(): RuntimePayloadInstaller.Payload =
        RuntimePayloadInstaller.Payload(url = url, sha256 = sha256, version = version)
}

/**
 * Keeps artifact policy separate from archive extraction. Call only after a
 * signed/reviewed release manifest has supplied the artifact fields.
 */
class RuntimeDistributionInstaller(
    private val installer: RuntimePayloadInstaller,
    private val deviceAbi: String
) {
    fun install(artifact: RuntimeArtifact): RuntimePayloadInstaller.Result {
        artifact.validateFor(deviceAbi)
        return installer.install(artifact.asPayload())
    }
}
