package com.example.pikaroo.ui.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLinkParser
import com.example.pikaroo.ui.navigation.AppNavigation
import com.example.pikaroo.ui.theme.PikarooTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PasswordRecoveryFlowTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun verifiedRecoveryLinkOpensPasswordResetForm() {
        renderRecoveryLink("A".repeat(43))

        composeRule.onNodeWithTag("recovery_title").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pickaroo").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_password").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_confirm_password").assertIsDisplayed()
    }

    @Test
    fun malformedRecoveryTokenOffersARequestForANewLink() {
        renderRecoveryLink("malformed")

        composeRule.onNodeWithTag("recovery_invalid_link").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_new_request").assertIsDisplayed()
    }

    private fun renderRecoveryLink(token: String) {
        val link = PasswordRecoveryLinkParser.parse("https://pickaroo-web.onrender.com/reset-password#token=$token")
        composeRule.setContent {
            PikarooTheme(darkTheme = false) {
                AppNavigation(recoveryLink = link, recoveryRequestId = 1L)
            }
        }
        composeRule.waitForIdle()
    }
}
