package com.example.pikaroo.ui.auth.data

import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.RefreshRequest
import com.example.pikaroo.ui.auth.model.RefreshResponse
import com.example.pikaroo.ui.auth.network.AuthApi
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import javax.crypto.Cipher

class BiometricRefreshRejectedException(cause: Throwable) : RuntimeException(cause)
class BiometricCredentialPersistenceException(cause: Throwable) : RuntimeException(cause)
class BiometricIdentityLookupException(cause: Throwable) : RuntimeException(cause)

class PendingBiometricSignIn internal constructor(val tokens: RefreshResponse)

/** Refreshes one shared Pickaroo account only after the UI supplies a biometric-authorized cipher. */
class BiometricSignInCoordinator(
    private val authApi: AuthApi,
    private val session: SessionRepository,
    private val credentialStore: BiometricCredentialStore
) {
    suspend fun refreshAfterBiometric(authenticatedCipher: Cipher): PendingBiometricSignIn {
        val refreshToken = credentialStore.decrypt(authenticatedCipher)
        require(refreshToken.isNotBlank()) { "Biometric credential did not contain a refresh token" }

        val tokens = try {
            authApi.refresh(RefreshRequest(refreshToken))
        } catch (failure: HttpException) {
            if (failure.code() == 401) {
                runCatching { credentialStore.clear() }
                throw BiometricRefreshRejectedException(failure)
            }
            throw failure
        }
        if (tokens.access.isBlank() || tokens.refresh.isBlank()) {
            runCatching { credentialStore.clear() }
            throw BiometricCredentialPersistenceException(
                IllegalStateException("Refresh operation returned incomplete tokens")
            )
        }

        // The old refresh token is revoked by the API. The next CryptoObject prompt authorizes
        // persisting its replacement before identity is loaded or a session is established.
        return PendingBiometricSignIn(tokens)
    }

    suspend fun finishSignIn(
        pending: PendingBiometricSignIn,
        authenticatedCipher: Cipher
    ): LoginResponse {
        try {
            credentialStore.encryptAndStore(authenticatedCipher, pending.tokens.refresh)
        } catch (failure: Exception) {
            runCatching { credentialStore.clear() }
            throw BiometricCredentialPersistenceException(failure)
        }
        val identity = try {
            authApi.me("Bearer ${pending.tokens.access}")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            throw BiometricIdentityLookupException(failure)
        }
        val response = LoginResponse(
            access = pending.tokens.access,
            refresh = pending.tokens.refresh,
            user = identity.user,
            roles = identity.roles,
            permissions = identity.permissions
        )
        session.saveBiometricSession(response)
        return response
    }
}
