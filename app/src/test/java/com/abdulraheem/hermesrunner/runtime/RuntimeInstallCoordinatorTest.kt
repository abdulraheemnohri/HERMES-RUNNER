package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuntimeInstallCoordinatorTest {
    @Test
    fun missingReleaseConfigurationFailsClosedWithoutNetworkAccess() {
        val coordinator = RuntimeInstallCoordinator(
            manifestClient = SignedRuntimeManifestClient(
                RuntimeManifestVerifier("-----BEGIN PUBLIC KEY-----\nAA==\n-----END PUBLIC KEY-----")
            ),
            distributionInstaller = RuntimeDistributionInstaller(
                RuntimePayloadInstaller(File("build/test-runtime-coordinator")),
                "arm64-v8a"
            ),
            deviceAbi = "arm64-v8a"
        )

        val result = coordinator.install(null, null)
        assertTrue(result is RuntimeInstallCoordinator.Result.Blocked)
        assertTrue((result as RuntimeInstallCoordinator.Result.Blocked).reason.contains("No signed Android runtime"))
    }

    @Test
    fun blankReleaseUrlsFailClosed() {
        val coordinator = RuntimeInstallCoordinator(
            SignedRuntimeManifestClient(RuntimeManifestVerifier("invalid")),
            RuntimeDistributionInstaller(RuntimePayloadInstaller(File("build/test-runtime-coordinator")), "arm64-v8a"),
            "arm64-v8a"
        )
        val result = coordinator.install(" ", "")
        assertTrue(result is RuntimeInstallCoordinator.Result.Blocked)
    }
}
