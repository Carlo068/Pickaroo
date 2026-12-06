package com.example.pikaroo.ui.auth.data

import com.example.pikaroo.common.mock.FileSeedSource
import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.mock.MockStore
import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.RefreshRequest
import com.example.pikaroo.ui.auth.network.AuthApi
import com.example.pikaroo.ui.auth.network.MockAuthService
import javax.crypto.Cipher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class BiometricSignInCoordinatorTest {
    private class FakeBiometricAuthenticator(private val accepts: Boolean) {
        fun authenticate(): Cipher? =
            if (accepts) Cipher.getInstance("AES/GCM/NoPadding") else null
    }

    private class FakeCredentialStore(var refreshToken: String) : BiometricCredentialStore {
        var cleared = false
        override fun isAvailable() = true
        override fun isEnabled() = refreshToken.isNotBlank()
        override fun createEncryptionCipher(): Cipher = error("Not used by this test")
        override fun createDecryptionCipher(): Cipher = Cipher.getInstance("AES/GCM/NoPadding")
        override fun encryptAndStore(cipher: Cipher, refreshToken: String) { this.refreshToken = refreshToken }
        override fun decrypt(cipher: Cipher): String = refreshToken
        override fun clear() { cleared = true; refreshToken = "" }
    }

    private fun api(): MockAuthService = MockAuthService(
        api = MockPickarooApi(
            MockStore(FileSeedSource(), InMemoryStringStore()),
            latencyMillis = { 0L }
        )
    )

    @Test
    fun `refresh restores backend identity and saves rotated credential before completing`() = runTest {
        val backend = api()
        val initial = backend.login(LoginRequest("customer1@pickaroo.test", "demo1234"))
        val credential = FakeCredentialStore(initial.refresh)
        val session = SessionRepository(InMemoryStringStore())

        val coordinator = BiometricSignInCoordinator(backend, session, credential)
        val authenticatedCipher = checkNotNull(FakeBiometricAuthenticator(accepts = true).authenticate())
        val pending = coordinator.refreshAfterBiometric(authenticatedCipher)
        assertEquals(initial.refresh, credential.refreshToken)
        coordinator.finishSignIn(pending, checkNotNull(FakeBiometricAuthenticator(accepts = true).authenticate()))

        assertTrue(session.isLoggedIn())
        assertEquals(initial.user, session.session()!!.user)
        assertEquals(initial.roles, session.roles())
        assertEquals("", session.refreshToken())
        assertTrue(session.session()!!.biometricGated)
        assertEquals(credential.refreshToken, session.revocationRefreshToken())
        assertFalse(session.revocationRefreshToken().isBlank())
    }

    @Test
    fun `identity lookup failure keeps rotated credential but creates no partial session`() = runTest {
        val backend = api()
        val initial = backend.login(LoginRequest("customer1@pickaroo.test", "demo1234"))
        val credential = FakeCredentialStore(initial.refresh)
        val failingIdentityApi = object : AuthApi by backend {
            override suspend fun me(bearer: String): com.example.pikaroo.ui.auth.model.MeResponse {
                throw HttpException(retrofit2.Response.error<Any>(401, "unauthorized".toResponseBody("application/json".toMediaType())))
            }
        }
        val session = SessionRepository(InMemoryStringStore())

        try {
            val coordinator = BiometricSignInCoordinator(failingIdentityApi, session, credential)
            val pending = coordinator.refreshAfterBiometric(Cipher.getInstance("AES/GCM/NoPadding"))
            coordinator.finishSignIn(pending, Cipher.getInstance("AES/GCM/NoPadding"))
            throw AssertionError("Expected identity lookup failure")
        } catch (failure: BiometricIdentityLookupException) {
            assertEquals(401, (failure.cause as HttpException).code())
        }

        assertFalse(session.isLoggedIn())
        assertTrue(credential.refreshToken.isNotBlank())
        try {
            backend.refresh(RefreshRequest(initial.refresh))
            throw AssertionError("The pre-rotation credential must be revoked")
        } catch (failure: HttpException) {
            assertEquals(401, failure.code())
        }
    }

    @Test
    fun `network failure during refresh keeps the old encrypted credential and no session`() = runTest {
        val backend = api()
        val initial = backend.login(LoginRequest("customer1@pickaroo.test", "demo1234"))
        val credential = FakeCredentialStore(initial.refresh)
        val failingApi = object : AuthApi by backend {
            override suspend fun refresh(body: RefreshRequest): com.example.pikaroo.ui.auth.model.RefreshResponse {
                throw HttpException(retrofit2.Response.error<Any>(503, "offline".toResponseBody("application/json".toMediaType())))
            }
        }
        val session = SessionRepository(InMemoryStringStore())

        try {
            BiometricSignInCoordinator(failingApi, session, credential)
                .refreshAfterBiometric(Cipher.getInstance("AES/GCM/NoPadding"))
            throw AssertionError("Expected refresh network failure")
        } catch (_: HttpException) {
        }

        assertFalse(session.isLoggedIn())
        assertEquals(initial.refresh, credential.refreshToken)
    }

    @Test
    fun `rejected refresh cannot create a partial session`() = runTest {
        val backend = api()
        val credential = FakeCredentialStore("revoked-refresh")
        val session = SessionRepository(InMemoryStringStore())

        try {
            BiometricSignInCoordinator(backend, session, credential)
                .refreshAfterBiometric(Cipher.getInstance("AES/GCM/NoPadding"))
            throw AssertionError("Expected rejected refresh")
        } catch (failure: BiometricRefreshRejectedException) {
            assertEquals(401, (failure.cause as HttpException).code())
        }

        assertFalse(session.isLoggedIn())
        assertTrue(credential.cleared)
        assertEquals("", credential.refreshToken)
    }

    @Test
    fun `canceling biometric authentication does not call refresh or discard the credential`() = runTest {
        val backend = api()
        val initial = backend.login(LoginRequest("customer1@pickaroo.test", "demo1234"))
        val credential = FakeCredentialStore(initial.refresh)
        var refreshCalls = 0
        val countingApi = object : AuthApi by backend {
            override suspend fun refresh(body: RefreshRequest): com.example.pikaroo.ui.auth.model.RefreshResponse {
                refreshCalls++
                return backend.refresh(body)
            }
        }
        val session = SessionRepository(InMemoryStringStore())
        val coordinator = BiometricSignInCoordinator(countingApi, session, credential)

        val authenticatedCipher = FakeBiometricAuthenticator(accepts = false).authenticate()
        if (authenticatedCipher != null) coordinator.refreshAfterBiometric(authenticatedCipher)

        assertEquals(0, refreshCalls)
        assertEquals(initial.refresh, credential.refreshToken)
        assertFalse(credential.cleared)
        assertFalse(session.isLoggedIn())
    }
}
