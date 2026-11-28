package com.abdulraheem.hermesrunner.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HermesCliCommandTest {
    @Test
    fun createsSupportedOneShotQueryInvocation() {
        assertEquals(
            listOf("chat", "--query", "Turn on the light", "--oneshot"),
            HermesCliCommand.oneShot("Turn on the light")
        )
    }

    @Test
    fun doesNotUseUnsupportedMessageFlag() {
        assertFalse(HermesCliCommand.oneShot("hello").contains("--message"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankPrompt() {
        HermesCliCommand.oneShot("  ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedPrompt() {
        HermesCliCommand.oneShot("x".repeat(32_001))
    }
}
