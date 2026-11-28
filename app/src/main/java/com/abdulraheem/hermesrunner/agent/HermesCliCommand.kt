package com.abdulraheem.hermesrunner.agent

/**
 * Exact supported upstream Hermes CLI one-shot invocation.
 * Keep this contract covered by JVM tests when upstream CLI flags change.
 */
object HermesCliCommand {
    fun oneShot(prompt: String): List<String> {
        require(prompt.isNotBlank()) { "Message cannot be empty" }
        require(prompt.length <= 32_000) { "Message is too long" }
        return listOf("chat", "--query", prompt, "--oneshot")
    }
}
