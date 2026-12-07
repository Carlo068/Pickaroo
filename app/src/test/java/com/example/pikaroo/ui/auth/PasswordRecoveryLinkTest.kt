package com.example.pikaroo.ui.auth

import com.example.pikaroo.ui.auth.data.PasswordRecoveryLinkParser
import com.example.pikaroo.ui.auth.data.PasswordRecoveryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordRecoveryLinkTest {
    private val validToken = "A".repeat(43)

    @Test
    fun `trusted recovery link extracts token from fragment`() {
        assertEquals(
            validToken,
            PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/reset-password#token=$validToken")?.token,
        )
    }

    @Test
    fun `untrusted origins and unrelated paths are ignored`() {
        assertNull(PasswordRecoveryLinkParser.parse("https://attacker.example/reset-password#token=$validToken"))
        assertNull(PasswordRecoveryLinkParser.parse("http://pickaroo-web.onrender.com/reset-password#token=$validToken"))
        assertNull(PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/login#token=$validToken"))
    }

    @Test
    fun `trusted reset URL without one well formed token becomes invalid link`() {
        assertEquals(null, PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/reset-password")?.token)
        assertEquals(null, PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/reset-password#token=bad")?.token)
        assertEquals(null, PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/reset-password#token=$validToken&token=$validToken")?.token)
    }

    @Test
    fun `recovery password follows API bounds and email rejects malformed input`() {
        assertFalse(PasswordRecoveryRules.isValidPassword("short"))
        assertTrue(PasswordRecoveryRules.isValidPassword("a".repeat(10)))
        assertTrue(PasswordRecoveryRules.isValidPassword("a".repeat(1024)))
        assertFalse(PasswordRecoveryRules.isValidPassword("a".repeat(1025)))
        assertTrue(PasswordRecoveryRules.isValidEmail(" customer@example.com "))
        assertFalse(PasswordRecoveryRules.isValidEmail("not-an-email"))
    }
}
