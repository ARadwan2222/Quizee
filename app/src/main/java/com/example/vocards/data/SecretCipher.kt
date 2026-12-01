package com.example.vocards.data

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AeadKeyTemplates
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.util.Base64

/** Encrypts/decrypts small secrets. [decrypt] must never throw; it returns null when data can't be read. */
interface SecretCipher {
    fun encrypt(plain: String): String
    fun decrypt(encoded: String): String?
}

/**
 * [SecretCipher] backed by Google Tink (AES-256-GCM). The keyset is stored in private
 * SharedPreferences and wrapped by a non-exportable master key in the Android Keystore.
 */
class TinkSecretCipher(context: Context) : SecretCipher {

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, KEYSET_NAME, KEYSET_PREFS)
            .withKeyTemplate(AeadKeyTemplates.AES256_GCM)
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plain: String): String =
        Base64.getEncoder().encodeToString(aead.encrypt(plain.toByteArray(Charsets.UTF_8), ASSOCIATED_DATA))

    override fun decrypt(encoded: String): String? = try {
        String(aead.decrypt(Base64.getDecoder().decode(encoded), ASSOCIATED_DATA), Charsets.UTF_8)
    } catch (e: Exception) {
        // Key lost (new device, reinstall, lock-screen reset) or data corrupted
        null
    }

    private companion object {
        const val KEYSET_NAME = "vocards_keyset"
        const val KEYSET_PREFS = "vocards_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://vocards_master_key"
        val ASSOCIATED_DATA = "vocards-secret-v1".toByteArray(Charsets.UTF_8)
    }
}

/**
 * Adds a version prefix to stored secrets so encrypted values can be told apart from
 * legacy plaintext values written by older app versions.
 */
object SecretStorage {
    const val PREFIX = "enc1:"

    fun seal(cipher: SecretCipher, plain: String): String = PREFIX + cipher.encrypt(plain)

    fun isSealed(stored: String): Boolean = stored.startsWith(PREFIX)

    /** Returns the plain value, or null if it was sealed but can't be decrypted. Legacy plaintext passes through. */
    fun open(cipher: SecretCipher, stored: String?): String? = when {
        stored.isNullOrEmpty() -> null
        isSealed(stored) -> cipher.decrypt(stored.removePrefix(PREFIX))
        else -> stored
    }
}
