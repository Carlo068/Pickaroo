package com.example.pikaroo.ui.auth

import com.example.pikaroo.common.mock.FileSeedSource
import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.mock.MockStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.Permission
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.model.UserDto
import com.example.pikaroo.ui.auth.network.MockAuthService
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRepositoryTest {

    private val storage = InMemoryStringStore()
    private var now = 1_000_000L

    private val auth = MockAuthService(
        api = MockPickarooApi(MockStore(FileSeedSource(), InMemoryStringStore()), latencyMillis = { 0L }),
        nowSeconds = { now }
    )

    private fun newRepository() = SessionRepository(storage)
    private val repository = newRepository()

    private suspend fun login(email: String): LoginResponse =
        auth.login(LoginRequest(email, "demo1234")).also { repository.save(it) }

    private val customerPermissions = setOf(
        Permission.CATALOG_READ, Permission.CART_USE, Permission.ORDER_CREATE,
        Permission.ORDER_READ_OWN, Permission.ORDER_CANCEL_OWN
    )
    private val staffPermissions = setOf(
        Permission.CATALOG_READ, Permission.SHOP_ORDERS_READ,
        Permission.ORDER_STATUS_UPDATE, Permission.PRODUCT_STOCK_UPDATE
    )
    private val ownerPermissions = staffPermissions + setOf(
        Permission.PRODUCT_MANAGE, Permission.SLOTS_MANAGE, Permission.STAFF_MANAGE, Permission.SHOP_STATS_READ
    )
    private val driverPermissions = setOf(
        Permission.CATALOG_READ, Permission.DELIVERY_READ_AVAILABLE, Permission.DELIVERY_ACCEPT,
        Permission.DELIVERY_UPDATE, Permission.LOCATION_WRITE
    )

    private fun assertPermissions(expected: Set<String>) {
        Permission.all.forEach { permission ->
            assertEquals("permission $permission", permission in expected, repository.can(permission))
        }
    }

    @Test
    fun `starts logged out`() {
        assertFalse(repository.isLoggedIn())
        assertNull(repository.session())
        assertEquals("", repository.accessToken())
        assertEquals("", repository.session()?.user?.email.orEmpty())
        assertFalse(repository.can(Permission.CATALOG_READ))
        assertTrue(repository.availableModes().isEmpty())
        assertNull(repository.activeMode())
    }

    @Test
    fun `customer has exactly the customer permissions`() = runTest {
        login("customer1@pickaroo.test")

        assertPermissions(customerPermissions)
    }

    @Test
    fun `staff has exactly the staff permissions`() = runTest {
        login("staff1@pickaroo.test")

        assertPermissions(staffPermissions)
    }

    @Test
    fun `owner has exactly the owner permissions`() = runTest {
        login("owner2@pickaroo.test")

        assertPermissions(ownerPermissions)
    }

    @Test
    fun `driver has exactly the driver permissions`() = runTest {
        login("driver1@pickaroo.test")

        assertPermissions(driverPermissions)
    }

    @Test
    fun `owner who is also a customer has both sets of permissions`() = runTest {
        login("owner1@pickaroo.test")

        assertPermissions(ownerPermissions + customerPermissions)
    }

    @Test
    fun `saved session is restored by a new instance`() = runTest {
        val response = login("owner1@pickaroo.test")

        val restored = newRepository().session()!!

        assertEquals(response.access, restored.accessToken)
        assertEquals(response.refresh, restored.refreshToken)
        assertEquals(response.user, restored.user)
        assertEquals(response.roles, restored.roles)
        assertEquals(response.permissions.toSet(), restored.permissions)
        assertTrue(newRepository().isLoggedIn())
    }

    @Test
    fun `normal password session keeps its refresh token and is not biometric gated`() = runTest {
        val response = login("customer1@pickaroo.test")

        assertEquals(response.refresh, repository.refreshToken())
        assertFalse(repository.session()!!.biometricGated)
        assertEquals(response.refresh, newRepository().refreshToken())
    }

    @Test
    fun `biometric session persists access identity but never persists refresh token`() = runTest {
        val response = auth.login(LoginRequest("customer1@pickaroo.test", "demo1234"))
        repository.saveBiometricSession(response)

        val restored = newRepository()
        assertTrue(restored.session()!!.biometricGated)
        assertEquals("", restored.session()!!.refreshToken)
        assertEquals(response.access, restored.accessToken())
        assertEquals(response.user, restored.session()!!.user)
        assertEquals("", restored.refreshToken())
        assertEquals("", restored.revocationRefreshToken())
        assertEquals(response.refresh, repository.revocationRefreshToken())
        assertFalse(storage.data.containsKey("session_refresh"))
    }

    @Test
    fun `protecting a live session removes persisted refresh while retaining it for logout`() = runTest {
        val response = login("customer1@pickaroo.test")
        repository.protectCurrentRefreshToken()

        assertTrue(repository.session()!!.biometricGated)
        assertEquals("", repository.session()!!.refreshToken)
        assertEquals("", repository.refreshToken())
        assertEquals(response.refresh, repository.revocationRefreshToken())
        assertFalse(storage.data.containsKey("session_refresh"))

        val restored = newRepository()
        assertTrue(restored.session()!!.biometricGated)
        assertEquals("", restored.session()!!.refreshToken)
        assertEquals("", restored.refreshToken())
    }

    @Test
    fun `user details and accents are kept`() = runTest {
        login("owner1@pickaroo.test")

        val repository = newRepository()

        assertEquals("user_3", repository.userId())
        assertEquals("owner1@pickaroo.test", repository.session()?.user?.email.orEmpty())
        assertEquals("Dueño Demo Uno", repository.session()!!.user.name)
        assertEquals(RoleAssignment("owner", "shop_1"), repository.roles().first())
    }

    @Test
    fun `clear logs the user out for every instance`() = runTest {
        login("customer1@pickaroo.test")

        repository.clear()

        assertFalse(repository.isLoggedIn())
        assertFalse(newRepository().isLoggedIn())
        assertTrue(storage.data.isEmpty())
    }

    @Test
    fun `updateTokens replaces only the tokens`() = runTest {
        val response = login("driver1@pickaroo.test")

        repository.updateTokens("new-access", "new-refresh")

        assertEquals("new-access", repository.accessToken())
        assertEquals("new-refresh", newRepository().refreshToken())
        assertEquals(response.user, repository.session()!!.user)
        assertTrue(repository.can(Permission.DELIVERY_ACCEPT))
    }

    @Test
    fun `updateTokens without a session does nothing`() {
        repository.updateTokens("a", "b")

        assertFalse(repository.isLoggedIn())
        assertTrue(storage.data.isEmpty())
    }

    @Test
    fun `access token expiry follows the token claims`() = runTest {
        login("customer1@pickaroo.test")

        assertFalse(repository.isAccessTokenExpired(now))
        assertFalse(repository.isAccessTokenExpired(now + 15 * 60 - 1))
        assertTrue(repository.isAccessTokenExpired(now + 15 * 60))
    }

    @Test
    fun `without a session the token counts as expired`() {
        assertTrue(repository.isAccessTokenExpired(now))
    }

    @Test
    fun `modes are derived from the roles in priority order`() = runTest {
        login("customer1@pickaroo.test")
        assertEquals(listOf(RoleMode.CUSTOMER), repository.availableModes())

        login("staff1@pickaroo.test")
        assertEquals(listOf(RoleMode.SHOP), repository.availableModes())

        login("driver1@pickaroo.test")
        assertEquals(listOf(RoleMode.DRIVER), repository.availableModes())

        login("owner1@pickaroo.test")
        assertEquals(listOf(RoleMode.SHOP, RoleMode.CUSTOMER), repository.availableModes())
    }

    @Test
    fun `admin role resolves to the protected shop shell without dropping the session`() {
        repository.save(
            LoginResponse(
                access = "access",
                refresh = "refresh",
                user = UserDto("admin-1", "Admin", "admin@pickaroo.test"),
                roles = listOf(RoleAssignment("admin")),
                permissions = listOf(Permission.SHOP_ORDERS_READ)
            )
        )

        assertTrue(repository.isLoggedIn())
        assertEquals(listOf(RoleMode.SHOP), repository.availableModes())
        assertEquals(RoleMode.SHOP, repository.activeMode())
    }

    @Test
    fun `active mode defaults to the highest priority mode`() = runTest {
        login("owner1@pickaroo.test")

        assertEquals(RoleMode.SHOP, repository.activeMode())
    }

    @Test
    fun `active mode can be switched and survives a restart`() = runTest {
        login("owner1@pickaroo.test")

        repository.setActiveMode(RoleMode.CUSTOMER)

        assertEquals(RoleMode.CUSTOMER, repository.activeMode())
        assertEquals(RoleMode.CUSTOMER, newRepository().activeMode())
    }

    @Test
    fun `a mode without a matching role is rejected`() = runTest {
        login("customer1@pickaroo.test")

        assertThrows(IllegalArgumentException::class.java) { repository.setActiveMode(RoleMode.DRIVER) }
        assertEquals(RoleMode.CUSTOMER, repository.activeMode())
    }

    @Test
    fun `a new login resets the active mode`() = runTest {
        login("owner1@pickaroo.test")
        repository.setActiveMode(RoleMode.CUSTOMER)

        login("owner1@pickaroo.test")

        assertEquals(RoleMode.SHOP, repository.activeMode())
    }

    @Test
    fun `damaged stored data counts as logged out and is cleaned`() = runTest {
        login("customer1@pickaroo.test")
        storage.put("session_roles", "{not json")

        val restored = newRepository()

        assertFalse(restored.isLoggedIn())
        assertTrue(storage.data.isEmpty())
    }

    @Test
    fun `disabling biometric protection restores the refresh token to the secure session`() = runTest {
        login("customer1@pickaroo.test")
        repository.protectCurrentRefreshToken()
        assertTrue(repository.session()!!.biometricGated)
        assertEquals("", repository.refreshToken())

        repository.restoreRefreshTokenAfterBiometricDisable("rotated-refresh")

        assertFalse(repository.session()!!.biometricGated)
        assertEquals("rotated-refresh", repository.refreshToken())
        assertEquals("rotated-refresh", newRepository().refreshToken())
    }
}
