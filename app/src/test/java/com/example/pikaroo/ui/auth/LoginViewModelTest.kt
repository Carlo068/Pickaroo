package com.example.pikaroo.ui.auth

import android.app.Application
import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.common.mock.MockErrors
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.model.*
import com.example.pikaroo.ui.auth.network.AuthApi
import com.example.pikaroo.ui.auth.viewmodel.LoginViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class Api : AuthApi {
        var registerFailure: Exception? = null
        var loginFailure: Exception? = null
        var resendFailure: Exception? = null
        var resendGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        val registered = mutableListOf<RegisterRequest>()
        val resent = mutableListOf<String>()
        override suspend fun register(body: RegisterRequest): RegistrationResponse {
            registered += body
            registerFailure?.let { throw it }
            return RegistrationResponse()
        }
        override suspend fun login(body: LoginRequest): LoginResponse { loginFailure?.let { throw it }; throw NotImplementedError() }
        override suspend fun resendCustomerVerification(email: String): Boolean {
            resent += email
            resendGate?.await()
            resendFailure?.let { throw it }
            return true
        }
        override suspend fun refresh(body: RefreshRequest) = throw NotImplementedError()
        override suspend fun logout(bearer: String, body: LogoutRequest) = throw NotImplementedError()
        override suspend fun me(bearer: String) = throw NotImplementedError()
    }

    private val api = Api()
    private val vm = LoginViewModel(Application(), api, SessionRepository(InMemoryStringStore()), null, null)

    private fun fillRegisterForm(password: String = "secret-pass-123") {
        vm.toggleTab(false)
        vm.onRegisterNameChange(" Ana ")
        vm.onRegisterEmailChange(" ana@example.test ")
        vm.onRegisterPasswordChange(password)
        vm.onRegisterConfirmPasswordChange(password)
    }

    @Test fun `successful registration shows the verification notice and clears the form`() {
        fillRegisterForm()
        vm.register()
        val state = vm.uiState.value
        assertTrue(state.registrationSubmitted)
        assertEquals("ana@example.test", state.verificationEmail)
        assertNull(state.error)
        assertFalse(state.isLoading)
        assertEquals(RegisterState(), vm.registerState)
        assertEquals(listOf(RegisterRequest("Ana", "ana@example.test", "secret-pass-123")), api.registered)
    }

    @Test fun `failed registration reports the mapped error and no success notice`() {
        api.registerFailure = MockErrors.http(429, "RATE_LIMITED", "slow down")
        fillRegisterForm()
        vm.register()
        assertFalse(vm.uiState.value.registrationSubmitted)
        assertEquals(UiText.Res(R.string.common_error_rate_limited), vm.uiState.value.error)

        api.registerFailure = MockErrors.http(503, "SERVICE_UNAVAILABLE", "down")
        vm.register()
        assertEquals(UiText.Res(R.string.common_error_service_unavailable), vm.uiState.value.error)

        api.registerFailure = java.io.IOException("offline")
        vm.register()
        assertEquals(UiText.Res(R.string.register_error_offline), vm.uiState.value.error)
    }

    @Test fun `password over 1024 characters is rejected instead of truncated`() {
        fillRegisterForm("a".repeat(1025))
        assertEquals(1025, vm.registerState.password.length)
        vm.register()
        assertEquals(UiText.Res(R.string.register_error_password_long), vm.uiState.value.fieldErrors[AuthField.PASSWORD])
        assertTrue(api.registered.isEmpty())
    }

    @Test fun `a blocked submit reports each field and sends nothing`() {
        vm.toggleTab(false)
        vm.onRegisterEmailChange("ana@example.test")
        vm.register()
        assertEquals(listOf(AuthField.NAME, AuthField.PASSWORD, AuthField.CONFIRM), vm.uiState.value.fieldErrors.keys.toList())
        assertEquals(1, vm.uiState.value.blockedSubmits)
        assertTrue(api.registered.isEmpty())
        // A second try must move the focus again.
        vm.register()
        assertEquals(2, vm.uiState.value.blockedSubmits)
    }

    @Test fun `editing a field clears only its own message`() {
        vm.login()
        assertEquals(setOf(AuthField.EMAIL, AuthField.PASSWORD), vm.uiState.value.fieldErrors.keys)
        vm.onLoginEmailChange("a")
        assertEquals(setOf(AuthField.PASSWORD), vm.uiState.value.fieldErrors.keys)
    }

    @Test fun `leaving a field checks it unless it is still empty`() {
        vm.toggleTab(false)
        vm.validateField(AuthField.EMAIL)
        assertTrue(vm.uiState.value.fieldErrors.isEmpty())
        vm.onRegisterEmailChange("bad")
        assertTrue(vm.uiState.value.fieldErrors.isEmpty())
        vm.validateField(AuthField.EMAIL)
        assertEquals(mapOf(AuthField.EMAIL to UiText.Res(R.string.register_error_email)), vm.uiState.value.fieldErrors)
    }

    @Test fun `switching tab clears the field messages`() {
        vm.login()
        vm.toggleTab(false)
        assertTrue(vm.uiState.value.fieldErrors.isEmpty())
    }

    @Test fun `editing a field resets the registration notice`() {
        fillRegisterForm(); vm.register()
        assertTrue(vm.uiState.value.registrationSubmitted)
        vm.onRegisterNameChange("B")
        assertFalse(vm.uiState.value.registrationSubmitted)
        assertNull(vm.uiState.value.verificationEmail)
    }

    @Test fun `switching tab resets the registration notice`() {
        fillRegisterForm(); vm.register()
        vm.toggleTab(true)
        assertFalse(vm.uiState.value.registrationSubmitted)
    }

    @Test fun `submitting again resets the notice before the new result`() {
        fillRegisterForm(); vm.register()
        fillRegisterForm(); vm.register()
        assertTrue(vm.uiState.value.registrationSubmitted)
        api.registerFailure = MockErrors.http(400, "INVALID_EMAIL", "bad")
        fillRegisterForm(); vm.register()
        assertFalse(vm.uiState.value.registrationSubmitted)
        assertEquals(UiText.Res(R.string.register_error_email), vm.uiState.value.error)
    }

    @Test fun `resend after registering uses the registered address`() {
        fillRegisterForm(); vm.register()
        vm.resendVerification()
        assertEquals(listOf("ana@example.test"), api.resent)
        assertEquals(UiText.Res(R.string.verification_resend_sent), vm.uiState.value.resendNotice)
        assertNull(vm.uiState.value.error)
    }

    @Test fun `resend failure shows a mapped error`() {
        api.resendFailure = MockErrors.http(429, "RATE_LIMITED", "slow down")
        vm.onLoginEmailChange("ana@example.test")
        api.loginFailure = MockErrors.http(403, "EMAIL_NOT_VERIFIED", "verify")
        vm.onLoginPasswordChange("secret-pass-123"); vm.login()
        vm.resendVerification()
        assertEquals(UiText.Res(R.string.common_error_rate_limited), vm.uiState.value.error)
        assertNull(vm.uiState.value.resendNotice)
    }

    @Test fun `unverified email on login offers the resend action`() {
        api.loginFailure = MockErrors.http(403, "EMAIL_NOT_VERIFIED", "verify")
        vm.onLoginEmailChange(" ana@example.test "); vm.onLoginPasswordChange("secret-pass-123")
        vm.login()
        assertTrue(vm.uiState.value.emailNotVerified)
        assertEquals(UiText.Res(R.string.login_error_email_not_verified), vm.uiState.value.error)

        vm.resendVerification()
        assertEquals(listOf("ana@example.test"), api.resent)

        vm.onLoginEmailChange("other@example.test")
        assertFalse(vm.uiState.value.emailNotVerified)
        assertNull(vm.uiState.value.resendNotice)
    }

    @Test fun `login rate limit and outage use specific messages`() {
        vm.onLoginEmailChange("ana@example.test"); vm.onLoginPasswordChange("secret-pass-123")
        api.loginFailure = MockErrors.http(429, "RATE_LIMITED", "x")
        vm.login()
        assertEquals(UiText.Res(R.string.common_error_rate_limited), vm.uiState.value.error)
        assertFalse(vm.uiState.value.emailNotVerified)
        api.loginFailure = MockErrors.http(503, "SERVICE_UNAVAILABLE", "x")
        vm.login()
        assertEquals(UiText.Res(R.string.common_error_service_unavailable), vm.uiState.value.error)
        api.loginFailure = MockErrors.http(401, "INVALID_CREDENTIALS", "x")
        vm.login()
        assertEquals(UiText.Res(R.string.login_error_invalid_credentials), vm.uiState.value.error)
    }

    @Test fun `typing the password keeps the resend but changing the email clears it`() {
        api.loginFailure = MockErrors.http(403, "EMAIL_NOT_VERIFIED", "verify")
        vm.onLoginEmailChange("ana@example.test"); vm.onLoginPasswordChange("secret-pass-123")
        vm.login()
        vm.onLoginPasswordChange("secret-pass-1234")
        assertTrue(vm.uiState.value.emailNotVerified)
        vm.onLoginEmailChange("b@example.test")
        assertFalse(vm.uiState.value.emailNotVerified)
    }

    @Test fun `login tab resend uses the login email even after registering`() {
        fillRegisterForm(); vm.register()
        vm.toggleTab(true)
        api.loginFailure = MockErrors.http(403, "EMAIL_NOT_VERIFIED", "verify")
        vm.onLoginEmailChange("login@example.test"); vm.onLoginPasswordChange("secret-pass-123")
        vm.login()
        assertNull(vm.uiState.value.verificationEmail)
        vm.resendVerification()
        assertEquals(listOf("login@example.test"), api.resent)
    }

    @Test fun `resend failure hides the earlier success notice`() {
        fillRegisterForm(); vm.register()
        vm.resendVerification()
        assertNotNull(vm.uiState.value.resendNotice)
        api.resendFailure = MockErrors.http(503, "SERVICE_UNAVAILABLE", "x")
        vm.resendVerification()
        assertNull(vm.uiState.value.resendNotice)
        assertEquals(UiText.Res(R.string.common_error_service_unavailable), vm.uiState.value.error)
    }

    @Test fun `double tapping resend sends one request`() {
        fillRegisterForm(); vm.register()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        api.resendGate = gate
        vm.resendVerification(); vm.resendVerification()
        gate.complete(Unit)
        assertEquals(listOf("ana@example.test"), api.resent)
    }
}
