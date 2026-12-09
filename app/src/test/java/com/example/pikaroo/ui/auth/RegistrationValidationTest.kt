package com.example.pikaroo.ui.auth

import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.ui.auth.model.LoginState
import com.example.pikaroo.ui.auth.model.RegisterState
import com.example.pikaroo.ui.auth.model.fieldErrors
import com.example.pikaroo.ui.auth.model.registrationErrorMessage
import org.junit.Assert.*
import org.junit.Test

class RegistrationValidationTest {
    private val valid = RegisterState(name = "Ana Pérez", email = "ana@example.test", password = "secret-pass-123", confirmPassword = "secret-pass-123")

    private fun error(field: AuthField, message: Int) = mapOf(field to UiText.Res(message))

    @Test fun `every missing field blocks submission with its own message`() {
        assertEquals(error(AuthField.NAME, R.string.register_error_name), valid.copy(name = " ").fieldErrors())
        assertEquals(error(AuthField.EMAIL, R.string.register_error_email), valid.copy(email = "").fieldErrors())
        assertEquals(UiText.Res(R.string.register_error_password_empty), valid.copy(password = "").fieldErrors()[AuthField.PASSWORD])
        assertEquals(error(AuthField.CONFIRM, R.string.register_error_confirm_empty), valid.copy(confirmPassword = "").fieldErrors())
    }
    @Test fun `an empty form reports all its fields from top to bottom`() {
        assertEquals(AuthField.entries.toList(), RegisterState().fieldErrors().keys.toList())
    }
    @Test fun `email requires local part domain and dot`() {
        for (email in listOf("bad", "a@", "@example.test", "a@b", "a b@example.test")) {
            assertEquals(error(AuthField.EMAIL, R.string.register_error_email), valid.copy(email = email).fieldErrors())
        }
    }
    @Test fun `short and mismatched passwords have distinct messages`() {
        assertEquals(error(AuthField.PASSWORD, R.string.register_error_password_short), valid.copy(password = "123456789", confirmPassword = "123456789").fieldErrors())
        assertEquals(error(AuthField.CONFIRM, R.string.register_error_password_mismatch), valid.copy(confirmPassword = "different").fieldErrors())
    }
    @Test fun `valid fields permit surrounding spaces without trimming passwords`() {
        assertTrue(valid.copy(name = " Ana ", email = " ana@example.test ").fieldErrors().isEmpty())
        assertEquals(error(AuthField.CONFIRM, R.string.register_error_password_mismatch), valid.copy(password = " secret-pass-123 ").fieldErrors())
    }
    @Test fun `sign in only asks for the two fields`() {
        assertTrue(LoginState(email = "ana", password = "x").fieldErrors().isEmpty())
        assertEquals(error(AuthField.EMAIL, R.string.login_error_email_empty), LoginState(email = " ", password = "x").fieldErrors())
        assertEquals(error(AuthField.PASSWORD, R.string.login_error_password_empty), LoginState(email = "ana").fieldErrors())
    }
    @Test fun `server duplicate errors are explained separately`() {
        assertEquals(UiText.Res(R.string.register_error_password_short), registrationErrorMessage("PASSWORD_TOO_SHORT"))
        assertEquals(UiText.Res(R.string.register_error_password_long), registrationErrorMessage("PASSWORD_TOO_LONG"))
        assertEquals(UiText.Res(R.string.register_error_generic), registrationErrorMessage(null))
    }

    @Test fun `rate limit and outage errors are not reported as generic failures`() {
        assertEquals(UiText.Res(R.string.common_error_rate_limited), registrationErrorMessage("RATE_LIMITED"))
        assertEquals(UiText.Res(R.string.common_error_service_unavailable), registrationErrorMessage("SERVICE_UNAVAILABLE"))
    }
    @Test fun `password over 1024 characters is rejected`() {
        val long = "a".repeat(1025)
        assertEquals(error(AuthField.PASSWORD, R.string.register_error_password_long), valid.copy(password = long, confirmPassword = long).fieldErrors())
    }
}
