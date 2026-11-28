package com.abdulraheem.hermesrunner.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM encrypted preference values with a non-exportable Android Keystore key. */
class SecretVault(context: Context) {
    private val preferences = context.getSharedPreferences("hermes_secrets", Context.MODE_PRIVATE)
    private val alias = "hermes_runner_master_v1"

    @Synchronized
    fun put(name: String, value: String) {
        require(name.matches(Regex("[A-Za-z0-9_.-]{1,80}")))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val bytes = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv + bytes, Base64.NO_WRAP)
        check(preferences.edit().putString(name, stored).commit()) { "Could not persist secret" }
    }

    @Synchronized
    fun get(name: String): String? {
        val stored = preferences.getString(name, null) ?: return null
        val payload = Base64.decode(stored, Base64.NO_WRAP)
        require(payload.size > 12) { "Stored secret is malformed" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
            GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        return cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8)
    }

    @Synchronized fun remove(name: String) { preferences.edit().remove(name).apply() }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}
