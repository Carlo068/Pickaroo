package com.example.pikaroo.ui.auth.model

import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText

private val EMAIL = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

/** What stops the form from being sent, per field; empty when it is ready. */
fun RegisterState.fieldErrors(): Map<AuthField, UiText> = buildMap {
    if (name.isBlank()) put(AuthField.NAME, UiText.Res(R.string.register_error_name))
    if (!EMAIL.matches(email.trim())) put(AuthField.EMAIL, UiText.Res(R.string.register_error_email))
    when {
        password.isBlank() -> put(AuthField.PASSWORD, UiText.Res(R.string.register_error_password_empty))
        password.length < 10 -> put(AuthField.PASSWORD, UiText.Res(R.string.register_error_password_short))
        password.length > 1024 -> put(AuthField.PASSWORD, UiText.Res(R.string.register_error_password_long))
    }
    when {
        confirmPassword.isBlank() -> put(AuthField.CONFIRM, UiText.Res(R.string.register_error_confirm_empty))
        password != confirmPassword -> put(AuthField.CONFIRM, UiText.Res(R.string.register_error_password_mismatch))
    }
}

/** Sign in only asks for something to be typed; the server decides whether it is right. */
fun LoginState.fieldErrors(): Map<AuthField, UiText> = buildMap {
    if (email.isBlank()) put(AuthField.EMAIL, UiText.Res(R.string.login_error_email_empty))
    if (password.isBlank()) put(AuthField.PASSWORD, UiText.Res(R.string.login_error_password_empty))
}

fun registrationErrorMessage(code: String?): UiText = UiText.Res(when (code) {
    "INVALID_NAME" -> R.string.register_error_name
    "INVALID_EMAIL" -> R.string.register_error_email
    "WEAK_PASSWORD" -> R.string.register_error_password_short
    "PASSWORD_TOO_SHORT" -> R.string.register_error_password_short
    "PASSWORD_TOO_LONG" -> R.string.register_error_password_long
    "RATE_LIMITED" -> R.string.common_error_rate_limited
    "SERVICE_UNAVAILABLE" -> R.string.common_error_service_unavailable
    else -> R.string.register_error_generic
})
