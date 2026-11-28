package com.abdulraheem.hermesrunner.agent

import com.abdulraheem.hermesrunner.security.SecretVault

data class ProviderConfig(
    val id: String,
    val displayName: String,
    val baseUrl: String?,
    val model: String,
    val secretKeyName: String
)

/** Stores provider metadata separately from encrypted API credentials. */
class ProviderConfigStore(private val vault: SecretVault) {
    private val supported = setOf("openai", "openrouter", "anthropic", "google", "custom")

    fun saveCredential(providerId: String, apiKey: String) {
        require(providerId in supported)
        require(apiKey.isNotBlank() && apiKey.length <= 8192)
        vault.put("provider.$providerId.api_key", apiKey)
    }

    fun readCredential(providerId: String): String? {
        require(providerId in supported)
        return vault.get("provider.$providerId.api_key")
    }

    fun removeCredential(providerId: String) {
        require(providerId in supported)
        vault.remove("provider.$providerId.api_key")
    }
}
