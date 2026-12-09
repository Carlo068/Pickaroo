package com.example.pikaroo.ui.auth

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.mock.MockCollections.USERS
import com.example.pikaroo.common.mock.MockCollections.SESSIONS
import com.example.pikaroo.common.mock.MockErrors
import com.example.pikaroo.common.preferences.AppPreferences
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.navigation.AppNavigation
import com.example.pikaroo.ui.navigation.AppRoute
import com.example.pikaroo.ui.navigation.BottomNavigationTestTags
import com.example.pikaroo.ui.navigation.NavTestTags
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

class RegistrationFlowTest {
    companion object { private const val TEST_PASSWORD = "testpassword123" }
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = context.appContainer()
    private val preferences = AppPreferences(context)
    private var onboarding = false
    private val email = "test_${UUID.randomUUID().toString().take(8)}@example.test"
    private var originalUsers = emptySet<String>()
    private var originalSessions = emptySet<String>()

    @Before fun prepare() {
        onboarding = preferences.getBoolean("completed_onboarding")
        preferences.putBoolean("completed_onboarding", true)
        container.sessionRepository.clear()
        runBlocking { container.mockApi.call {
            originalUsers = all(USERS).map { it.get("id").asString }.toSet()
            originalSessions = all(SESSIONS).map { it.get("id").asString }.toSet()
        } }
        compose.setContent { AppNavigation() }
        compose.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.User)).performClick()
        compose.onNodeWithTag("login_tab_register").performClick()
    }
    @After fun cleanup() {
        container.sessionRepository.clear()
        runBlocking { container.mockApi.call {
            all(SESSIONS).filter { it.get("id").asString !in originalSessions }.forEach { remove(SESSIONS, it.get("id").asString) }
            all(USERS).filter { it.get("id").asString !in originalUsers }.forEach { remove(USERS, it.get("id").asString) }
        } }
        preferences.putBoolean("completed_onboarding", onboarding)
    }
    private fun field(tag: String, text: String) { compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(text) }
    private fun fill(targetEmail: String = email, password: String = TEST_PASSWORD, confirm: String = password) {
        field("register_name", "Ana Demo")
        field("register_email", targetEmail)
        field("register_password", password)
        field("register_confirm", confirm)
    }
    private fun submit() { compose.onNodeWithTag("login_submit").performScrollTo().performClick() }
    private fun error(message: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("auth_error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("auth_error").performScrollTo().assertTextEquals(message)
        assertFalse(container.sessionRepository.isLoggedIn())
        compose.onNodeWithTag(NavTestTags.CUSTOMER_HOME).assertDoesNotExist()
    }

    private fun fieldError(tag: String, message: String) {
        compose.waitForIdle()
        compose.onNodeWithTag(tag).performScrollTo().assertTextContains(message)
        assertFalse(container.sessionRepository.isLoggedIn())
        compose.onNodeWithTag(NavTestTags.CUSTOMER_HOME).assertDoesNotExist()
    }

    @Test fun emptyFieldsShowRequiredMessage() { submit(); fieldError("register_name", "Ingresa tu nombre") }
    @Test fun invalidEmailShowsMessage() { fill(targetEmail = "bad"); submit(); fieldError("register_email", "Ingresa un correo electrónico válido") }
    @Test fun shortPasswordShowsMessage() { fill(password = "12345"); submit(); fieldError("register_password", "La contraseña debe tener al menos 10 caracteres") }
    @Test fun mismatchedPasswordsShowMessage() { fill(confirm = "other12"); submit(); fieldError("register_confirm", "Las contraseñas no coinciden") }
    @Test fun duplicateEmailGetsGenericAcceptedResponse() {
        fill(targetEmail = "customer1@pickaroo.test"); submit()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("register_verify_email").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(container.sessionRepository.isLoggedIn())
    }
    @Test fun serverFailureKeepsFormAndAllowsRetry() {
        fill()
        container.mockApi.failNext { MockErrors.conflict("UNAVAILABLE") }
        submit(); error("No se pudo crear la cuenta. Intenta de nuevo.")
        compose.onNodeWithTag("register_email").performScrollTo().assertTextContains(email)
        submit()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("register_verify_email").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun registeredCustomerCanSignInWithEmailAfterRegistration() {
        fill(); submit()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("register_verify_email").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(container.sessionRepository.isLoggedIn())
        compose.onNodeWithTag("login_footer_link").performClick()
        field("login_email", email); field("login_password", TEST_PASSWORD); submit()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(NavTestTags.CUSTOMER_HOME).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(email, container.sessionRepository.session()?.user?.email)
        assertEquals(listOf("customer"), container.sessionRepository.roles().map { it.role })
        assertEquals(RoleMode.CUSTOMER, container.sessionRepository.activeMode())
    }
}
