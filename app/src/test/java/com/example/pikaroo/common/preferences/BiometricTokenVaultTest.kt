package com.example.pikaroo.common.preferences

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricTokenVaultTest {
    private class MemoryStorage : BiometricVaultStorage {
        val values = mutableMapOf<String, String>()
        override fun get(key: String): String? = values[key]
        override fun put(key: String, value: String): Boolean { values[key] = value; return true }
        override fun remove(key: String) { values.remove(key) }
    }

    private class TestCipherFactory : BiometricCipherFactory {
        private var key: SecretKey? = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        override fun hasKey(): Boolean = key != null
        override fun encryptionCipher(): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, SecureRandom())
        }
        override fun decryptionCipher(iv: ByteArray): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        }
        override fun deleteKey() { key = null }
    }

    private val storage = MemoryStorage()
    private val factory = TestCipherFactory()
    private val vault = BiometricTokenVault(storage, factory) { false }

    @Test
    fun `stores only encrypted refresh token and decrypts it with an authenticated cipher`() {
        val token = "refresh-token-that-must-not-be-plaintext"
        vault.encryptAndStore(vault.createEncryptionCipher(), token)

        val payload = storage.values.values.single()
        assertTrue(vault.isEnabled())
        assertFalse(payload.contains(token))
        assertEquals(token, vault.decrypt(vault.createDecryptionCipher()))
    }

    @Test
    fun `replaces rotated credential and clear removes ciphertext and key`() {
        vault.encryptAndStore(vault.createEncryptionCipher(), "old-refresh")
        vault.encryptAndStore(vault.createEncryptionCipher(), "new-refresh")

        val payloadAfterRotation = storage.values.values.single()
        assertNotEquals("old-refresh", payloadAfterRotation)
        assertEquals("new-refresh", vault.decrypt(vault.createDecryptionCipher()))

        vault.clear()

        assertFalse(vault.isEnabled())
        assertNull(storage.values.values.firstOrNull())
        assertFalse(factory.hasKey())
    }

    @Test
    fun `reports unavailable biometrics without exposing a credential`() {
        vault.encryptAndStore(vault.createEncryptionCipher(), "refresh")

        assertFalse(vault.isAvailable())
        assertTrue(vault.isEnabled())
    }

    @Test
    fun `does not offer biometric sign in when the encryption key is unavailable`() {
        vault.encryptAndStore(vault.createEncryptionCipher(), "refresh")
        factory.deleteKey()

        assertFalse(vault.isEnabled())
    }
}
