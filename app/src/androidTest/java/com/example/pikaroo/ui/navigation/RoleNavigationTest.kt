package com.example.pikaroo.ui.navigation

import com.example.pikaroo.common.ui.SIGN_OUT_CONFIRM_TAG
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.mock.MockErrors
import com.example.pikaroo.common.preferences.AppPreferences
import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.driver.location.DeliveryTrackingService
import com.example.pikaroo.ui.auth.model.LogoutRequest
import com.example.pikaroo.ui.auth.model.Permission
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.model.UserDto
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class RoleNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = context.appContainer()
    private val preferences = AppPreferences(context)
    private var onboardingWasCompleted = false

    @Before
    fun setUp() {
        onboardingWasCompleted = preferences.getBoolean(ONBOARDING_KEY)
        preferences.putBoolean(ONBOARDING_KEY, true)
        container.sessionRepository.clear()
    }

    @After
    fun tearDown() {
        DeliveryTrackingService.stop(context)
        container.sessionRepository.clear()
        preferences.putBoolean(ONBOARDING_KEY, onboardingWasCompleted)
    }

    private fun startSessionAs(email: String) = runBlocking {
        container.sessionRepository.save(container.authApi.login(LoginRequest(email, "demo1234")))
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(20_000) { composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun assertOnlyHome(tag: String) {
        listOf(NavTestTags.CUSTOMER_HOME, NavTestTags.SHOP_HOME, NavTestTags.DRIVER_HOME).forEach {
            if (it == tag) composeRule.onNodeWithTag(it).assertIsDisplayed()
            else composeRule.onNodeWithTag(it).assertDoesNotExist()
        }
    }

    private fun relaunchAs(email: String, expectedHome: String) {
        startSessionAs(email)
        composeRule.setContent { AppNavigation() }

        waitForTag(expectedHome)
        assertOnlyHome(expectedHome)
    }

    private fun loginAs(email: String, expectedHome: String) {
        composeRule.setContent { AppNavigation() }
        composeRule.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.User)).performClick()
        waitForTag("login_submit")

        composeRule.onNodeWithTag("login_email").performScrollTo().performTextReplacement(email)
        composeRule.onNodeWithTag("login_password").performScrollTo().performTextReplacement("demo1234")
        composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()

        composeRule.waitUntil(20_000) {
            composeRule.onAllNodesWithTag(expectedHome).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("biometric_opt_in_skip").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("auth_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("auth_error").assertDoesNotExist()
        if (composeRule.onAllNodesWithTag("biometric_opt_in_skip").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("biometric_opt_in_skip").performClick()
        }
        waitForTag(expectedHome)
        assertOnlyHome(expectedHome)
    }

    @Test
    fun customerRelaunchLandsOnCustomerHome() = relaunchAs("customer1@pickaroo.test", NavTestTags.CUSTOMER_HOME)

    @Test
    fun staffRelaunchLandsOnShopHome() = relaunchAs("staff1@pickaroo.test", NavTestTags.SHOP_HOME)

    @Test
    fun ownerRelaunchLandsOnShopHome() = relaunchAs("owner1@pickaroo.test", NavTestTags.SHOP_HOME)

    @Test
    fun adminWithPickarooApiPermissionsRelaunchesIntoProtectedShopHome() {
        container.sessionRepository.save(
            LoginResponse(
                access = "access",
                refresh = "refresh",
                user = UserDto("admin-id", "Admin", "admin@pickaroo.test"),
                roles = listOf(RoleAssignment("admin")),
                permissions = listOf("orders:prepare", "orders:deliver", "scope:all_stores")
            )
        )

        composeRule.setContent { AppNavigation() }

        waitForTag(NavTestTags.SHOP_HOME)
        assertOnlyHome(NavTestTags.SHOP_HOME)
        assertTrue(container.sessionRepository.isLoggedIn())
        assertEquals(RoleMode.SHOP, container.sessionRepository.activeMode())
    }

    @Test
    fun driverRelaunchLandsOnDriverHome() = relaunchAs("driver1@pickaroo.test", NavTestTags.DRIVER_HOME)

    @Test
    fun customerLoginLandsOnCustomerHome() = loginAs("customer1@pickaroo.test", NavTestTags.CUSTOMER_HOME)

    @Test
    fun staffLoginLandsOnShopHome() = loginAs("staff1@pickaroo.test", NavTestTags.SHOP_HOME)

    @Test
    fun ownerLoginLandsOnShopHome() = loginAs("owner1@pickaroo.test", NavTestTags.SHOP_HOME)

    @Test
    fun driverLoginLandsOnDriverHome() = loginAs("driver1@pickaroo.test", NavTestTags.DRIVER_HOME)

    @Test
    fun withoutASessionTheAppStartsOnGuestCatalog() {
        composeRule.setContent { AppNavigation() }

        waitForTag("storefront_header")
        composeRule.onNodeWithTag("storefront_header").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_icon_button").assertIsDisplayed()
        composeRule.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.User)).assertIsDisplayed()
        assertOnlyHome("none")
    }

    @Test
    fun guestCatalogUsesTheSameFiveNavigationItemsAsTheCustomerSession() {
        composeRule.setContent { AppNavigation() }

        waitForTag("storefront_header")
        composeRule.onNodeWithTag("storefront_header").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_icon_button").assertIsDisplayed()
        customerNavigationItems.forEach { item ->
            composeRule.onNodeWithTag(BottomNavigationTestTags.item(item.route)).assertIsDisplayed()
        }
    }

    @Test
    fun guestCatalogAndCustomerSessionUseTheSameStorefrontHeader() {
        composeRule.setContent { AppNavigation() }
        waitForTag("storefront_header")
        composeRule.onNodeWithTag("storefront_header").assertIsDisplayed()

        composeRule.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.User)).performClick()
        waitForTag("login_submit")
        composeRule.onNodeWithTag("login_email").performScrollTo().performTextReplacement("customer1@pickaroo.test")
        composeRule.onNodeWithTag("login_password").performScrollTo().performTextReplacement("demo1234")
        composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()
        composeRule.waitUntil(20_000) {
            composeRule.onAllNodesWithTag(NavTestTags.CUSTOMER_HOME).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("biometric_opt_in_skip").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("auth_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("auth_error").assertDoesNotExist()
        if (composeRule.onAllNodesWithTag("biometric_opt_in_skip").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("biometric_opt_in_skip").performClick()
        }
        waitForTag(NavTestTags.CUSTOMER_HOME)
        composeRule.onNodeWithTag("storefront_header").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_icon_button").assertIsDisplayed()
    }

    @Test
    fun guestOrderNavigationRequiresLogin() {
        composeRule.setContent { AppNavigation() }

        waitForTag("storefront_header")
        composeRule.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.Order)).performClick()
        waitForTag("login_submit")
        composeRule.onNodeWithTag("login_submit").assertIsDisplayed()
    }

    @Test
    fun guestAccountNavigationRequiresLogin() {
        composeRule.setContent { AppNavigation() }
        waitForTag("storefront_header")
        composeRule.onNodeWithTag(BottomNavigationTestTags.item(AppRoute.User)).performClick()
        waitForTag("login_submit")
        composeRule.onNodeWithTag("login_submit").assertIsDisplayed()
    }

    @Test
    fun ownerCanSwitchToCustomerModeAndBack() {
        relaunchAs("owner1@pickaroo.test", NavTestTags.SHOP_HOME)

        composeRule.onNodeWithTag(NavTestTags.switchTo(RoleMode.CUSTOMER)).performClick()
        waitForTag(NavTestTags.CUSTOMER_HOME)
        assertOnlyHome(NavTestTags.CUSTOMER_HOME)
        assertEquals(RoleMode.CUSTOMER, container.sessionRepository.activeMode())

        composeRule.onNodeWithText("Usuario").performClick()
        composeRule.onNodeWithTag(NavTestTags.switchTo(RoleMode.SHOP)).performScrollTo().performClick()
        waitForTag(NavTestTags.SHOP_HOME)
        assertOnlyHome(NavTestTags.SHOP_HOME)
        assertEquals(RoleMode.SHOP, container.sessionRepository.activeMode())
    }

    @Test
    fun chosenModeIsKeptWhenTheAppRelaunches() {
        startSessionAs("owner1@pickaroo.test")
        container.sessionRepository.setActiveMode(RoleMode.CUSTOMER)

        composeRule.setContent { AppNavigation() }

        waitForTag(NavTestTags.CUSTOMER_HOME)
        assertOnlyHome(NavTestTags.CUSTOMER_HOME)
    }

    @Test
    fun singleRoleUsersGetNoSwitchButtons() {
        relaunchAs("driver1@pickaroo.test", NavTestTags.DRIVER_HOME)

        RoleMode.entries.forEach { composeRule.onNodeWithTag(NavTestTags.switchTo(it)).assertDoesNotExist() }
    }

    @Test
    fun logoutFromDriverHomeReturnsToLoginAndClearsTheSession() {
        relaunchAs("driver1@pickaroo.test", NavTestTags.DRIVER_HOME)

        composeRule.onNodeWithText("Cerrar sesión").performClick()
        composeRule.onNodeWithTag(SIGN_OUT_CONFIRM_TAG).performClick()

        waitForTag("login_submit")
        assertOnlyHome("none")
        composeRule.waitUntil(5_000) { !container.sessionRepository.isLoggedIn() }
        assertFalse(container.sessionRepository.isLoggedIn())
    }

    @Test
    fun aSessionThatCannotBeRefreshedSendsTheUserBackToLogin() {
        relaunchAs("driver1@pickaroo.test", NavTestTags.DRIVER_HOME)

        runBlocking {
            val current = container.sessionRepository.session()!!
            container.authApi.logout("Bearer ${current.accessToken}", LogoutRequest(current.refreshToken))
            runCatching { container.authorizedCalls.call<Unit> { throw MockErrors.unauthorized() } }
        }

        waitForTag("login_submit")
        assertOnlyHome("none")
        assertFalse(container.sessionRepository.isLoggedIn())
    }

    @Test
    fun guardShowsContentOnlyWithThePermission() {
        startSessionAs("driver1@pickaroo.test")
        var denied = 0
        composeRule.setContent {
            RequirePermission(container.sessionRepository, Permission.DELIVERY_ACCEPT, onDenied = { denied++ }) {
                Text("allowed")
            }
            RequirePermission(container.sessionRepository, Permission.CART_USE, onDenied = { denied++ }) {
                Text("forbidden")
            }
        }

        composeRule.onNodeWithText("allowed").assertIsDisplayed()
        composeRule.onNodeWithText("forbidden").assertDoesNotExist()
        composeRule.waitUntil(5_000) { denied == 1 }
        assertTrue(denied == 1)
    }

    @Test
    fun customerRoleWithoutCartPermissionCanOpenCustomerHome() {
        container.sessionRepository.save(
            LoginResponse(
                access = "access",
                refresh = "refresh",
                user = UserDto("customer-id", "Cliente Demo", "cliente@demo.mx"),
                roles = listOf(RoleAssignment("customer")),
                permissions = emptyList()
            )
        )
        var denied = 0

        composeRule.setContent {
            RequireRoleMode(container.sessionRepository, RoleMode.CUSTOMER, onDenied = { denied++ }) {
                Text("customer home")
            }
        }

        composeRule.onNodeWithText("customer home").assertIsDisplayed()
        assertFalse(container.sessionRepository.can(Permission.CART_USE))
        assertEquals(0, denied)
    }

    private companion object {
        const val ONBOARDING_KEY = "completed_onboarding"
    }
}
