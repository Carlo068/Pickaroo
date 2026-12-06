package com.example.pikaroo.common.preferences

import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pikaroo.MainActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class BiometricPromptInstrumentedTest {

    @Test
    fun strongBiometricPromptUnlocksKeystoreCipherForEnrollmentAndSignIn() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        )
        val vault = BiometricTokenVault(context)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Pickaroo biometric verification")
            .setSubtitle("Verify the test device fingerprint")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        try {
            val enrollmentCipher = authenticate(scenario, promptInfo, vault.createEncryptionCipher())
            vault.encryptAndStore(enrollmentCipher, TEST_REFRESH_TOKEN)

            val signInCipher = authenticate(scenario, promptInfo, vault.createDecryptionCipher())
            assertEquals(TEST_REFRESH_TOKEN, vault.decrypt(signInCipher))

            val rotationCipher = authenticate(scenario, promptInfo, vault.createEncryptionCipher())
            vault.encryptAndStore(rotationCipher, ROTATED_REFRESH_TOKEN)
            val rotatedSignInCipher = authenticate(scenario, promptInfo, vault.createDecryptionCipher())
            assertEquals(ROTATED_REFRESH_TOKEN, vault.decrypt(rotatedSignInCipher))
        } finally {
            vault.clear()
            scenario.close()
        }
    }

    private fun authenticate(
        scenario: ActivityScenario<MainActivity>,
        promptInfo: BiometricPrompt.PromptInfo,
        cipher: javax.crypto.Cipher
    ): javax.crypto.Cipher {
        val failure = AtomicReference<Throwable?>()
        val authorizedCipher = AtomicReference<javax.crypto.Cipher?>()
        val finished = CountDownLatch(1)
        Log.i(TAG, "PROMPT_STARTED")
        scenario.onActivity { activity ->
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(authResult: BiometricPrompt.AuthenticationResult) {
                        authorizedCipher.set(authResult.cryptoObject?.cipher)
                        Log.i(TAG, "PROMPT_SUCCEEDED")
                        finished.countDown()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        failure.set(IllegalStateException("Biometric prompt failed: $errorCode $errString"))
                        Log.e(TAG, "PROMPT_FAILED $errorCode $errString")
                        finished.countDown()
                    }
                }
            ).authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        }
        check(finished.await(45, TimeUnit.SECONDS)) { "Biometric prompt did not finish" }
        failure.get()?.let { throw it }
        return checkNotNull(authorizedCipher.get()) { "Prompt did not return its authenticated cipher" }
    }

    private companion object {
        const val TAG = "Pic102BiometricTest"
        const val TEST_REFRESH_TOKEN = "device-test-refresh-token-never-used-with-production"
        const val ROTATED_REFRESH_TOKEN = "device-test-rotated-refresh-token-never-used-with-production"
    }
}
