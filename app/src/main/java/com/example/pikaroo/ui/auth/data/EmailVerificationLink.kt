package com.example.pikaroo.ui.auth.data

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** A verification URL emailed by PickarooAPI; [token] is null when the link is malformed. */
data class EmailVerificationLink(val token: String?)

object EmailVerificationLinkParser {
    private const val CUSTOMER_WEB_HOST = "pickaroo-web.onrender.com"
    private val tokenPattern = Regex("^[A-Za-z0-9_-]{43}$")

    /** Returns null for unrelated or untrusted links. The API emails `/verify-email?token=...`. */
    fun parse(value: String?): EmailVerificationLink? {
        val uri = value?.let { runCatching { URI(it) }.getOrNull() } ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals(CUSTOMER_WEB_HOST, ignoreCase = true) ||
            uri.rawPath != "/verify-email"
        ) return null

        val values = uri.rawQuery.orEmpty().split('&')
            .mapNotNull { part ->
                val separator = part.indexOf('=')
                if (separator < 0) null else part.substring(0, separator) to part.substring(separator + 1)
            }
            .filter { (name, _) -> decode(name) == "token" }
        if (values.size != 1) return EmailVerificationLink(token = null)

        return EmailVerificationLink(decode(values.single().second).takeIf(tokenPattern::matches))
    }

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrDefault("")
}
