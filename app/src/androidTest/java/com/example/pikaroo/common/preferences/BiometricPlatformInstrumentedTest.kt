package com.example.pikaroo.common.preferences

import androidx.biometric.BiometricManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class BiometricPlatformInstrumentedTest {

    @Test
    fun strongBiometricKeystoreKeyRejectsUseBeforePromptAuthentication() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val vault = BiometricTokenVault(context)
        assumeTrue(
            "Enroll a strong biometric on the AVD to run this device check",
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        )

        try {
            val failure = runCatching {
                vault.encryptAndStore(vault.createEncryptionCipher(), "device-test-refresh-token")
            }.exceptionOrNull()
            assertTrue("The biometric Keystore key must reject use before a successful prompt", failure != null)
            val keystoreMessage = generateSequence(failure) { it.cause }
                .mapNotNull { it.message }
                .joinToString(" ")
            assertTrue("Expected Android Keystore to reject an unauthenticated operation: $keystoreMessage", keystoreMessage.contains("user not authenticated", ignoreCase = true))
            assertTrue(vault.isAvailable())
        } finally {
            vault.clear()
        }
    }
}
