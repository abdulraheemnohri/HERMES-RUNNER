package com.abdulraheem.hermesrunner.agent

import org.junit.Assert.assertEquals
import org.junit.Test

class CapabilityRegistryTest {
    @Test fun runtimeCapabilitiesStartAsNotInstalled() {
        val registry = CapabilityRegistry()
        assertEquals(CapabilityState.NOT_INSTALLED,
            registry.all().first { it.id == "python" }.state)
        assertEquals(CapabilityState.NOT_INSTALLED,
            registry.all().first { it.id == "hermes_cli" }.state)
    }
}
