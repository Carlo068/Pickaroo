package com.example.pikaroo.common.preferences

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Supplies only a strong-biometric authenticated cipher and encrypted refresh-token storage. */
interface BiometricCredentialStore {
    fun isAvailable(): Boolean
    fun isEnabled(): Boolean
    fun createEncryptionCipher(): Cipher
    fun createDecryptionCipher(): Cipher
    fun encryptAndStore(cipher: Cipher, refreshToken: String)
    fun decrypt(cipher: Cipher): String
    fun storeRotatedToken(refreshToken: String)
    fun clear()
}

/** The refresh token is encrypted by a non-exportable, biometric-authenticated Android Keystore key. */
class BiometricTokenVault internal constructor(
    private val storage: BiometricVaultStorage,
    private val cipherFactory: BiometricCipherFactory,
    private val available: () -> Boolean
) : BiometricCredentialStore {

    constructor(context: Context) : this(
        SharedPreferencesBiometricVaultStorage(context.applicationContext),
        AndroidKeystoreBiometricCipherFactory(),
        {
            BiometricManager.from(context.applicationContext)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        }
    )

    override fun isAvailable(): Boolean = runCatching(available).getOrDefault(false)

    override fun isEnabled(): Boolean = storage.get(PAYLOAD_KEY) != null && cipherFactory.hasKey()

    override fun createEncryptionCipher(): Cipher = cipherFactory.encryptionCipher()

    override fun createDecryptionCipher(): Cipher {
        val packed = storage.get(PAYLOAD_KEY) ?: error("No biometric credential is enrolled")
        val payload = decodePayload(packed)
        return cipherFactory.decryptionCipher(payload.iv)
    }

    override fun encryptAndStore(cipher: Cipher, refreshToken: String) {
        require(refreshToken.isNotBlank()) { "Refresh token must not be blank" }
        val payload = EncryptedRefreshToken(cipher.iv, cipher.doFinal(refreshToken.toByteArray(Charsets.UTF_8)))
        check(storage.put(PAYLOAD_KEY, encodePayload(payload))) { "Biometric credential could not be persisted" }
    }

    override fun decrypt(cipher: Cipher): String {
        val packed = storage.get(PAYLOAD_KEY) ?: error("No biometric credential is enrolled")
        val payload = decodePayload(packed)
        return cipher.doFinal(payload.ciphertext).toString(Charsets.UTF_8)
    }

    /** The prior successful prompt authorizes this immediate write of the just-rotated token. */
    override fun storeRotatedToken(refreshToken: String) {
        encryptAndStore(createEncryptionCipher(), refreshToken)
    }

    override fun clear() {
        val keyFailure = runCatching { cipherFactory.deleteKey() }.exceptionOrNull()
        val storageFailure = runCatching { storage.remove(PAYLOAD_KEY) }.exceptionOrNull()
        storageFailure?.let { throw it }
        keyFailure?.let { throw it }
    }

    private fun encodePayload(payload: EncryptedRefreshToken): String = listOf(
        Base64.getEncoder().encodeToString(payload.iv),
        Base64.getEncoder().encodeToString(payload.ciphertext)
    ).joinToString(DELIMITER)

    private fun decodePayload(packed: String): EncryptedRefreshToken {
        val parts = packed.split(DELIMITER, limit = 2)
        require(parts.size == 2) { "Biometric credential is malformed" }
        return EncryptedRefreshToken(
            Base64.getDecoder().decode(parts[0]),
            Base64.getDecoder().decode(parts[1])
        )
    }

    private data class EncryptedRefreshToken(val iv: ByteArray, val ciphertext: ByteArray)

    private companion object {
        const val PAYLOAD_KEY = "biometric_refresh_credential_v1"
        const val DELIMITER = ":"
    }
}

internal interface BiometricVaultStorage {
    fun get(key: String): String?
    fun put(key: String, value: String): Boolean
    fun remove(key: String)
}

internal interface BiometricCipherFactory {
    fun hasKey(): Boolean
    fun encryptionCipher(): Cipher
    fun decryptionCipher(iv: ByteArray): Cipher
    fun deleteKey()
}

private class SharedPreferencesBiometricVaultStorage(context: Context) : BiometricVaultStorage {
    private val preferences = context.getSharedPreferences("biometric_credentials", Context.MODE_PRIVATE)
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun put(key: String, value: String): Boolean = preferences.edit().putString(key, value).commit()
    override fun remove(key: String) {
        check(preferences.edit().remove(key).commit()) { "Biometric credential could not be removed" }
    }
}

private class AndroidKeystoreBiometricCipherFactory : BiometricCipherFactory {
    override fun hasKey(): Boolean = runCatching {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.containsAlias(KEY_ALIAS)
    }.getOrDefault(false)

    override fun encryptionCipher(): Cipher = Cipher.getInstance(TRANSFORMATION).apply {
        init(Cipher.ENCRYPT_MODE, secretKey())
    }

    override fun decryptionCipher(iv: ByteArray): Cipher = Cipher.getInstance(TRANSFORMATION).apply {
        init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
    }

    override fun deleteKey() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            val builder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    AUTHORIZATION_WINDOW_SECONDS,
                    KeyProperties.AUTH_BIOMETRIC_STRONG
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(AUTHORIZATION_WINDOW_SECONDS)
            }
            init(builder.build())
            generateKey()
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "pickaroo.auth.biometric-refresh.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val AUTHORIZATION_WINDOW_SECONDS = 60
    }
}
