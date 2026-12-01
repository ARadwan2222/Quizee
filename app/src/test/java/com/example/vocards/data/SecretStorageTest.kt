package com.example.vocards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretStorageTest {

    /** Reversible fake so the storage logic can be tested without Android/Keystore. */
    private class FakeCipher(var broken: Boolean = false) : SecretCipher {
        override fun encrypt(plain: String) = plain.reversed()
        override fun decrypt(encoded: String): String? = if (broken) null else encoded.reversed()
    }

    private val cipher = FakeCipher()

    @Test
    fun seal_addsPrefix_andHidesPlaintext() {
        val sealed = SecretStorage.seal(cipher, "my-key")
        assertTrue(SecretStorage.isSealed(sealed))
        assertNotEquals("my-key", sealed)
        assertFalse(sealed.contains("my-key"))
    }

    @Test
    fun open_roundTrips() {
        val sealed = SecretStorage.seal(cipher, "my-key")
        assertEquals("my-key", SecretStorage.open(cipher, sealed))
    }

    @Test
    fun open_legacyPlaintext_passesThrough() {
        assertEquals("AIzaLegacy", SecretStorage.open(cipher, "AIzaLegacy"))
    }

    @Test
    fun open_nullOrEmpty_returnsNull() {
        assertNull(SecretStorage.open(cipher, null))
        assertNull(SecretStorage.open(cipher, ""))
    }

    @Test
    fun open_undecryptableSealedValue_returnsNull_notPrefixedGarbage() {
        val sealed = SecretStorage.seal(cipher, "my-key")
        cipher.broken = true
        assertNull(SecretStorage.open(cipher, sealed))
    }

    @Test
    fun isSealed_detectsPlaintext() {
        assertFalse(SecretStorage.isSealed("plain"))
    }
}
