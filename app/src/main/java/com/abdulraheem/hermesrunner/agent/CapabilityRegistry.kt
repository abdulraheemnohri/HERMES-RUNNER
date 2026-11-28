package com.abdulraheem.hermesrunner.agent

enum class CapabilityState { SUPPORTED, EXPERIMENTAL, NOT_INSTALLED, UNSUPPORTED }

data class AgentCapability(
    val id: String,
    val title: String,
    val state: CapabilityState,
    val detail: String
)

/** Conservative feature registry. A capability is never marked supported by UI presence alone. */
class CapabilityRegistry {
    private val entries = linkedMapOf(
        "android_host" to AgentCapability("android_host", "Native Android host",
            CapabilityState.EXPERIMENTAL, "Compose host exists; device validation pending."),
        "python" to AgentCapability("python", "Embedded CPython",
            CapabilityState.NOT_INSTALLED, "No reviewed Android/Bionic Python payload is bundled."),
        "hermes_cli" to AgentCapability("hermes_cli", "Upstream Hermes CLI",
            CapabilityState.NOT_INSTALLED, "Upstream package has not been installed or executed."),
        "node" to AgentCapability("node", "Node.js tools",
            CapabilityState.NOT_INSTALLED, "Node runtime and native dependency closure are absent."),
        "mcp" to AgentCapability("mcp", "MCP servers",
            CapabilityState.UNSUPPORTED, "Requires Hermes runtime and per-server process validation."),
        "memory" to AgentCapability("memory", "Hermes memory",
            CapabilityState.NOT_INSTALLED, "Upstream Hermes storage layer is not integrated."),
        "gateway" to AgentCapability("gateway", "Local gateway",
            CapabilityState.UNSUPPORTED, "Network service is not implemented; no remote exposure."),
        "voice" to AgentCapability("voice", "Voice interface",
            CapabilityState.EXPERIMENTAL, "Android host can add voice adapters; agent pipeline absent.")
    )

    @Synchronized fun all(): List<AgentCapability> = entries.values.toList()

    @Synchronized
    fun update(id: String, state: CapabilityState, detail: String) {
        require(id in entries) { "Unknown capability: $id" }
        entries[id] = entries.getValue(id).copy(state = state, detail = detail)
    }
}
