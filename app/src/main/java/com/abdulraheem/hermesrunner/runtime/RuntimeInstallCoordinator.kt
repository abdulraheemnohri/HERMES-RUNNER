package com.abdulraheem.hermesrunner.runtime

import android.os.Build

/**
 * First-launch installation pipeline. Must be invoked on a background dispatcher.
 * It fails closed when a signed runtime release has not been configured.
 */
class RuntimeInstallCoordinator(
    private val manifestClient: SignedRuntimeManifestClient,
    private val distributionInstaller: RuntimeDistributionInstaller,
    private val deviceAbi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
) {
    sealed class Result {
        data class Installed(val version: String, val upstreamCommit: String) : Result()
        data class Blocked(val reason: String) : Result()
    }

    fun install(manifestUrl: String?, signatureUrl: String?): Result {
        if (manifestUrl.isNullOrBlank() || signatureUrl.isNullOrBlank()) {
            return Result.Blocked(
                "No signed Android runtime release is published/configured yet. " +
                    "The app will not install an unverified Linux package."
            )
        }
        return try {
            val release = manifestClient.fetch(manifestUrl, signatureUrl, deviceAbi)
            val installed = distributionInstaller.install(release.artifact)
            Result.Installed(installed.version, release.manifest.upstreamCommit)
        } catch (error: Exception) {
            Result.Blocked(error.message ?: error.javaClass.simpleName)
        }
    }
}
