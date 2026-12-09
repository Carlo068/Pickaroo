package com.example.pikaroo.ui.auth.data

import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.R
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** A recovery URL is accepted only from the web origin configured by PickarooAPI. */
data class PasswordRecoveryLink(val token: String?)

object PasswordRecoveryLinkParser {
    private const val CUSTOMER_WEB_HOST = "pickaroo-web.onrender.com"
    private val tokenPattern = Regex("^[A-Za-z0-9_-]{43}$")

    /** Returns null for unrelated or untrusted links; a trusted reset route may have no token. */
    fun parse(value: String?): PasswordRecoveryLink? {
        val uri = value?.let { runCatching { URI(it) }.getOrNull() } ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals(CUSTOMER_WEB_HOST, ignoreCase = true) ||
            uri.rawPath != "/reset-password"
        ) return null

        val values = uri.rawFragment.orEmpty().split('&')
            .mapNotNull { part ->
                val separator = part.indexOf('=')
                if (separator < 0) null else part.substring(0, separator) to part.substring(separator + 1)
            }
            .filter { (name, _) -> decode(name) == "token" }
        if (values.size != 1) return PasswordRecoveryLink(token = null)

        val candidate = decode(values.single().second)
        return PasswordRecoveryLink(candidate.takeIf(tokenPattern::matches))
    }

    fun isValidToken(token: String): Boolean = tokenPattern.matches(token)

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrDefault("")
}

object PasswordRecoveryRules {
    fun isValidEmail(email: String): Boolean =
        email.trim().length <= 320 && Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())

    fun isValidPassword(password: String): Boolean = password.length in 10..1024

    /** What stops the new password from being saved, per field; empty when it is ready. */
    fun resetErrors(password: String, confirmation: String): Map<AuthField, UiText> = buildMap {
        if (!isValidPassword(password)) put(AuthField.PASSWORD, UiText.Res(R.string.recovery_password_invalid))
        if (password != confirmation) put(AuthField.CONFIRM, UiText.Res(R.string.recovery_password_mismatch))
        else if (confirmation.isEmpty()) put(AuthField.CONFIRM, UiText.Res(R.string.register_error_confirm_empty))
    }
}
