package com.example.pikaroo.ui.auth

import android.app.Application
import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.mock.MockErrors
import com.example.pikaroo.ui.auth.model.*
import com.example.pikaroo.ui.auth.network.AuthApi
import com.example.pikaroo.ui.auth.viewmodel.EmailVerificationStatus
import com.example.pikaroo.ui.auth.viewmodel.VerifyEmailViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VerifyEmailViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class Api(var result: Boolean = true, var failure: Exception? = null) : AuthApi {
        var tokens = mutableListOf<String>()
        var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        override suspend fun verifyCustomerEmail(token: String): Boolean { tokens += token; gate?.await(); failure?.let { throw it }; return result }
        override suspend fun register(body: RegisterRequest) = throw NotImplementedError()
        override suspend fun login(body: LoginRequest) = throw NotImplementedError()
        override suspend fun refresh(body: RefreshRequest) = throw NotImplementedError()
        override suspend fun logout(bearer: String, body: LogoutRequest) = throw NotImplementedError()
        override suspend fun me(bearer: String) = throw NotImplementedError()
    }

    @Test fun `accepted token verifies the email`() {
        val api = Api()
        val vm = VerifyEmailViewModel(Application(), api)
        vm.verify("tok")
        assertEquals(EmailVerificationStatus.VERIFIED, vm.status.value)
        assertEquals(listOf("tok"), api.tokens)
    }

    @Test fun `rejected token fails definitively`() {
        val vm = VerifyEmailViewModel(Application(), Api(result = false))
        vm.verify("tok")
        assertEquals(EmailVerificationStatus.FAILED, vm.status.value)
    }

    @Test fun `transient errors are retryable with a specific message and retry succeeds`() {
        val cases = listOf(
            java.io.IOException("offline") to R.string.common_error_network,
            MockErrors.http(429, "RATE_LIMITED", "x") to R.string.common_error_rate_limited,
            MockErrors.http(503, "SERVICE_UNAVAILABLE", "x") to R.string.common_error_service_unavailable,
        )
        for ((failure, message) in cases) {
            val api = Api(failure = failure)
            val vm = VerifyEmailViewModel(Application(), api)
            vm.verify("tok")
            assertEquals(EmailVerificationStatus.RETRYABLE, vm.status.value)
            assertEquals(UiText.Res(message), vm.retryMessage.value)
            api.failure = null
            vm.retry()
            assertEquals(EmailVerificationStatus.VERIFIED, vm.status.value)
            assertEquals(listOf("tok", "tok"), api.tokens)
        }
    }

    @Test fun `other errors fail definitively`() {
        val vm = VerifyEmailViewModel(Application(), Api(failure = MockErrors.http(400, "VALIDATION_ERROR", "x")))
        vm.verify("tok")
        assertEquals(EmailVerificationStatus.FAILED, vm.status.value)
    }

    @Test fun `repeating the same token is ignored once verified or while in flight`() {
        val api = Api()
        val vm = VerifyEmailViewModel(Application(), api)
        vm.verify("tok"); vm.verify("tok")
        assertEquals(listOf("tok"), api.tokens)

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val slow = Api().also { it.gate = gate }
        val vm2 = VerifyEmailViewModel(Application(), slow)
        vm2.verify("t2"); vm2.verify("t2")
        assertEquals(EmailVerificationStatus.VERIFYING, vm2.status.value)
        gate.complete(Unit)
        assertEquals(listOf("t2"), slow.tokens)
        assertEquals(EmailVerificationStatus.VERIFIED, vm2.status.value)
    }

    @Test fun `malformed link fails without calling the API`() {
        val api = Api()
        val vm = VerifyEmailViewModel(Application(), api)
        vm.verify(null)
        assertEquals(EmailVerificationStatus.FAILED, vm.status.value)
        assertEquals(emptyList<String>(), api.tokens)
    }
}
