package com.example.pikaroo.ui.auth.model

import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText

private val EMAIL = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

fun RegisterState.validationError(): UiText? = when {
    listOf(name, email, password, confirmPassword).any { it.isBlank() } -> UiText.Res(R.string.register_error_required)
    !EMAIL.matches(email.trim()) -> UiText.Res(R.string.register_error_email)
    password.length < 10 -> UiText.Res(R.string.register_error_password_short)
    password.length > 1024 -> UiText.Res(R.string.register_error_password_long)
    password != confirmPassword -> UiText.Res(R.string.register_error_password_mismatch)
    else -> null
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
