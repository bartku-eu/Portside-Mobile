package com.bartku.portsidemobile.terminal

import android.content.Context
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.SshKeyGenerator

class GeneratedKeyManager(
    context: Context,
    private val secretStore: SecretStore,
) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun publicKey(): String? = preferences.getString(KEY_PUBLIC, null)

    fun privateKey(): String? = secretStore.get(KEY_PRIVATE_SECRET)

    fun generateEd25519(): GeneratedKeyManager {
        val key = SshKeyGenerator.generateEd25519()
        secretStore.put(KEY_PRIVATE_SECRET, key.privateKeyPem)
        preferences.edit().putString(KEY_PUBLIC, key.publicKeyOpenSsh).apply()
        return this
    }

    private companion object {
        const val PREFS_NAME = "portside_generated_keys"
        const val KEY_PUBLIC = "ed25519_public"
        const val KEY_PRIVATE_SECRET = "generated_ed25519_private_key"
    }
}
