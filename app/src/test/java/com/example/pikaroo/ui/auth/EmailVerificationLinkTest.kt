package com.example.pikaroo.ui.auth

import com.example.pikaroo.ui.auth.data.EmailVerificationLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmailVerificationLinkTest {
    private val token = "A1_-".repeat(10) + "abc"

    @Test fun `trusted verification link extracts the token from the query`() {
        assertEquals(token, EmailVerificationLinkParser.parse("https://pickaroo-web.onrender.com/verify-email?token=$token")?.token)
    }

    @Test fun `untrusted origins and other paths are ignored`() {
        assertNull(EmailVerificationLinkParser.parse("https://attacker.example/verify-email?token=$token"))
        assertNull(EmailVerificationLinkParser.parse("http://pickaroo-web.onrender.com/verify-email?token=$token"))
        assertNull(EmailVerificationLinkParser.parse("https://pickaroo-web.onrender.com/reset-password?token=$token"))
        assertNull(EmailVerificationLinkParser.parse(null))
    }

    @Test fun `missing malformed or repeated tokens give an invalid link`() {
        assertNull(EmailVerificationLinkParser.parse("https://pickaroo-web.onrender.com/verify-email")?.token)
        assertNull(EmailVerificationLinkParser.parse("https://pickaroo-web.onrender.com/verify-email?token=bad")?.token)
        assertNull(EmailVerificationLinkParser.parse("https://pickaroo-web.onrender.com/verify-email?token=$token&token=$token")?.token)
    }
}
