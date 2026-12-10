package com.vlypz.nova

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class NovaPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("nova_preferences", Context.MODE_PRIVATE)
    private val secretStore = SecretStore(context)

    var agentUrl: String
        get() = prefs.getString("agent_url", "") ?: ""
        set(value) { prefs.edit().putString("agent_url", value.trim()).apply() }
    var agentToken: String
        get() = secretStore.read("agent_token")
        set(value) { secretStore.write("agent_token", value) }
    var modelUrl: String
        get() = prefs.getString("model_url", "") ?: ""
        set(value) { prefs.edit().putString("model_url", value.trim()).apply() }
    var modelName: String
        get() = prefs.getString("model_name", "") ?: ""
        set(value) { prefs.edit().putString("model_name", value.trim()).apply() }
    var modelApiKey: String
        get() = secretStore.read("model_api_key")
        set(value) { secretStore.write("model_api_key", value) }
}

private class SecretStore(context: Context) {
    private val prefs = context.getSharedPreferences("nova_secrets", Context.MODE_PRIVATE)
    private val alias = "nova_keystore_aes_key"

    fun write(name: String, value: String) {
        if (value.isBlank()) {
            prefs.edit().remove(name).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val payload = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString(name, iv + ":" + payload).apply()
    }

    fun read(name: String): String {
        val stored = prefs.getString(name, null) ?: return ""
        return try {
            val parts = stored.split(":", limit = 2)
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val payload = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
