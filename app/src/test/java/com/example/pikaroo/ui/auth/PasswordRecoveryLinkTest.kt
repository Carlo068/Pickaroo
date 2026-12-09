package com.example.pikaroo.ui.auth

import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.R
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

    @Test
    fun `resetting reports the password and its confirmation separately`() {
        assertEquals(emptyMap<AuthField, UiText>(), PasswordRecoveryRules.resetErrors("secret-pass-123", "secret-pass-123"))
        assertEquals(
            mapOf(AuthField.PASSWORD to UiText.Res(R.string.recovery_password_invalid)),
            PasswordRecoveryRules.resetErrors("short", "short"),
        )
        assertEquals(
            mapOf(AuthField.CONFIRM to UiText.Res(R.string.recovery_password_mismatch)),
            PasswordRecoveryRules.resetErrors("secret-pass-123", "other"),
        )
        assertEquals(
            mapOf(
                AuthField.PASSWORD to UiText.Res(R.string.recovery_password_invalid),
                AuthField.CONFIRM to UiText.Res(R.string.register_error_confirm_empty),
            ),
            PasswordRecoveryRules.resetErrors("", ""),
        )
    }
}
