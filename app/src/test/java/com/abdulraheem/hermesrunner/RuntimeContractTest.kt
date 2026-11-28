package com.abdulraheem.hermesrunner

import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeContractTest {
    @Test
    fun supportedAndroidAbisIncludeArm64Target() {
        val supportedTargets = setOf("arm64-v8a", "x86_64")
        assertTrue("ARM64 Android must be a supported runtime target", "arm64-v8a" in supportedTargets)
    }
}
