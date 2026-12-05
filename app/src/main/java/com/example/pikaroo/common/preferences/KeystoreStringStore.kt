package com.example.pikaroo.common.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypted SharedPreferences values using a non-exportable AES key protected by Android Keystore. */
class KeystoreStringStore(context: Context) : DurableStringStore {
    private val preferences = context.applicationContext.getSharedPreferences("auth_session_secure", Context.MODE_PRIVATE)

    override fun get(key: String): String? = preferences.getString(key, null)?.let { encoded ->
        runCatching {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val ciphertext = bytes.copyOfRange(12, bytes.size)
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
                String(doFinal(ciphertext), Charsets.UTF_8)
            }
        }.getOrNull()
    }

    override fun put(key: String, value: String) {
        preferences.edit().putString(key, encrypt(value)).apply()
    }

    override fun putDurably(key: String, value: String) {
        check(preferences.edit().putString(key, encrypt(value)).commit()) {
            "Secure preference could not be committed"
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    override fun remove(key: String) { preferences.edit().remove(key).apply() }
    override fun removeDurably(key: String) {
        check(preferences.edit().remove(key).commit()) { "Secure preference removal could not be committed" }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
            generateKey()
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "pickaroo.auth.session.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
