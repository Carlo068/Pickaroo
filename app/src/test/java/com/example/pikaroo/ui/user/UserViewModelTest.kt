package com.example.pikaroo.ui.user

import com.example.pikaroo.ui.user.model.AccountField
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.common.locale.AppLanguage
import com.example.pikaroo.common.locale.AppLanguageStore
import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.common.notifications.OrderNotificationReadStore
import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.data.SessionExpiredException
import com.example.pikaroo.ui.auth.model.*
import com.example.pikaroo.ui.user.data.UserRepository
import com.example.pikaroo.ui.orders.data.OrderNotificationRepository
import com.example.pikaroo.ui.orders.model.OrderNotificationDto
import com.example.pikaroo.ui.orders.model.OrderNotificationPageDto
import com.example.pikaroo.ui.user.viewmodel.UserViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import javax.crypto.Cipher

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class UserViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val profile = MeResponse(UserDto("user_1", "Cliente Demo", "customer1@pickaroo.test"), listOf(RoleAssignment("customer")), emptyList())
    private inner class Repository : UserRepository {
        var calls = 0
        var failure: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun me(): MeResponse { calls++; gate?.await(); failure?.let { throw it }; return profile }
        override suspend fun updateCustomerProfile(name: String) = profile.user.copy(name = name)
        val emails = mutableListOf<String>()
        val passwords = mutableListOf<Pair<String, String>>()
        override suspend fun requestCustomerEmailChange(email: String): Boolean { failure?.let { throw it }; emails += email; return true }
        override suspend fun changeCustomerPassword(currentPassword: String, newPassword: String): Boolean {
            failure?.let { throw it }; passwords += currentPassword to newPassword; return true
        }
    }

    private class Notifications : OrderNotificationRepository {
        val pages = ArrayDeque<OrderNotificationPageDto>()
        var calls = 0
        override suspend fun eligibleOrders() = emptyList<com.example.pikaroo.ui.orders.model.OrderDto>()
        override suspend fun listNotifications(after: String?, since: String?, limit: Int): OrderNotificationPageDto {
            calls++
            return pages.removeFirst()
        }
    }

    private class FakeLanguageStore(var language: AppLanguage = AppLanguage.SYSTEM) : AppLanguageStore {
        val writes = mutableListOf<AppLanguage>()
        override fun current() = language
        override fun set(language: AppLanguage) {
            writes += language
            this.language = language
        }
    }

    private class FakeBiometricStore : BiometricCredentialStore {
        var enabled = true
        var failCipherCreation = false
        override fun isAvailable() = true
        override fun isEnabled() = enabled
        override fun createEncryptionCipher() = Cipher.getInstance("AES/GCM/NoPadding")
        override fun createDecryptionCipher(): Cipher {
            check(!failCipherCreation) { "biometric key is unavailable" }
            return Cipher.getInstance("AES/GCM/NoPadding")
        }
        override fun encryptAndStore(cipher: Cipher, refreshToken: String) = Unit
        override fun decrypt(cipher: Cipher) = "rotated-refresh"
        override fun clear() { enabled = false }
    }

    private fun viewModel(store: AppLanguageStore = FakeLanguageStore()) = UserViewModel(Repository(), store)

    @Test fun `loads authenticated name email and roles`() = runTest {
        val vm = UserViewModel(Repository(), FakeLanguageStore()); runCurrent()
        assertEquals(profile, vm.state.profile); assertFalse(vm.state.isLoading); assertNull(vm.state.error)
    }

    @Test fun `loads account notifications and stores read markers locally`() = runTest {
        val notice = OrderNotificationDto("notice-1", "order-1", "1001", "Centro", "PICKUP", "READY", "2026-12-06T00:00:00Z")
        val notifications = Notifications().apply { pages += OrderNotificationPageDto(listOf(notice), null) }
        val readStore = OrderNotificationReadStore(InMemoryStringStore())
        val vm = UserViewModel(Repository(), FakeLanguageStore(), orderNotificationRepository = notifications, orderNotificationReadStore = readStore)
        runCurrent()

        assertEquals(listOf(notice), vm.state.orderNotifications)
        assertEquals(1, notifications.calls)
        assertFalse(notice.id in vm.state.readOrderNotificationIds)
        vm.markNotificationRead(notice.id)
        assertTrue(notice.id in vm.state.readOrderNotificationIds)
        assertEquals(setOf(notice.id), readStore.read(profile.user.id))
    }

    @Test fun `loads further notification pages without duplicates`() = runTest {
        val first = OrderNotificationDto("notice-1", "order-1", "1001", null, "PICKUP", "READY", "2026-12-06T00:00:00Z")
        val second = OrderNotificationDto("notice-2", "order-2", "1002", null, "DELIVERY", "IN_DELIVERY", "2026-12-05T00:00:00Z")
        val notifications = Notifications().apply {
            pages += OrderNotificationPageDto(listOf(first), "cursor-2")
            pages += OrderNotificationPageDto(listOf(first, second), null)
        }
        val vm = UserViewModel(Repository(), FakeLanguageStore(), orderNotificationRepository = notifications)
        runCurrent()
        vm.loadMoreNotifications(); runCurrent()

        assertEquals(listOf(first, second), vm.state.orderNotifications)
        assertNull(vm.state.orderNotificationsNextCursor)
        assertFalse(vm.state.orderNotificationsLoadingMore)
    }
    @Test fun `failed load has no invented profile and retry recovers`() = runTest {
        val r = Repository(); r.failure = IllegalStateException("Offline")
        val vm = UserViewModel(r, FakeLanguageStore()); runCurrent()
        assertNull(vm.state.profile); assertEquals(UiText.Res(R.string.user_profile_error_load), vm.state.error)
        r.failure = null; vm.refresh(); runCurrent()
        assertEquals(profile, vm.state.profile); assertNull(vm.state.error)
    }
    @Test fun `repeated retry does not overlap requests`() = runTest {
        val r = Repository(); r.gate = CompletableDeferred()
        val vm = UserViewModel(r, FakeLanguageStore()); vm.refresh(); vm.refresh(); runCurrent()
        assertTrue(vm.state.isLoading); assertEquals(1, r.calls)
        r.gate!!.complete(Unit); runCurrent(); assertFalse(vm.state.isLoading)
    }
    @Test fun `expired session clears previously displayed profile`() = runTest {
        val r = Repository(); val vm = UserViewModel(r, FakeLanguageStore()); runCurrent()
        r.failure = SessionExpiredException(); vm.refresh(); runCurrent()
        assertNull(vm.state.profile); assertFalse(vm.state.isLoading)
        assertEquals(UiText.Res(R.string.user_profile_error_session), vm.state.error)
    }

    @Test fun `starts with the stored language`() = runTest {
        val vm = viewModel(FakeLanguageStore(AppLanguage.SPANISH)); runCurrent()
        assertEquals(AppLanguage.SPANISH, vm.state.language)
        assertFalse(vm.state.showLanguageDialog)
    }

    @Test fun `loading the profile keeps the language and an open dialog`() = runTest {
        val r = Repository(); r.gate = CompletableDeferred()
        val vm = UserViewModel(r, FakeLanguageStore(AppLanguage.ENGLISH))
        vm.openLanguageDialog()
        r.gate!!.complete(Unit); runCurrent()
        assertEquals(profile, vm.state.profile)
        assertEquals(AppLanguage.ENGLISH, vm.state.language)
        assertTrue(vm.state.showLanguageDialog)
    }

    @Test fun `selecting a language stores it and closes the dialog`() = runTest {
        val store = FakeLanguageStore()
        val vm = viewModel(store); runCurrent()
        vm.openLanguageDialog()
        assertTrue(vm.state.showLanguageDialog)

        vm.selectLanguage(AppLanguage.ENGLISH)

        assertEquals(listOf(AppLanguage.ENGLISH), store.writes)
        assertEquals(AppLanguage.ENGLISH, vm.state.language)
        assertFalse(vm.state.showLanguageDialog)
    }

    @Test fun `selecting the current language changes nothing in the system`() = runTest {
        val store = FakeLanguageStore(AppLanguage.SPANISH)
        val vm = viewModel(store); runCurrent()
        vm.openLanguageDialog()
        vm.selectLanguage(AppLanguage.SPANISH)
        assertEquals(emptyList<AppLanguage>(), store.writes)
        assertFalse(vm.state.showLanguageDialog)
    }

    @Test fun `refresh picks up a language changed in the system settings`() = runTest {
        val store = FakeLanguageStore()
        val vm = viewModel(store); runCurrent()
        store.language = AppLanguage.ENGLISH
        vm.refreshLanguage()
        assertEquals(AppLanguage.ENGLISH, vm.state.language)
    }

    @Test fun `disabling biometrics migrates the refresh token before clearing its vault`() = runTest {
        val store = FakeBiometricStore()
        val session = SessionRepository(InMemoryStringStore())
        session.save(LoginResponse("access", "old-refresh", profile.user, profile.roles, emptyList()))
        session.protectCurrentRefreshToken()
        val vm = UserViewModel(Repository(), FakeLanguageStore(), store, session)
        runCurrent()

        vm.beginDisableBiometric()
        vm.completeBiometricDisable(vm.prepareBiometricDisableCipher())
        runCurrent()

        assertFalse(vm.state.biometricEnabled)
        assertFalse(vm.state.isDisablingBiometric)
        assertFalse(session.session()!!.biometricGated)
        assertEquals("rotated-refresh", session.refreshToken())
        assertFalse(store.enabled)
    }

    @Test fun `invalid biometric key clears local session and requires password sign in`() = runTest {
        val store = FakeBiometricStore().apply { failCipherCreation = true }
        val session = SessionRepository(InMemoryStringStore())
        session.save(LoginResponse("access", "refresh", profile.user, profile.roles, emptyList()))
        session.protectCurrentRefreshToken()
        val vm = UserViewModel(Repository(), FakeLanguageStore(), store, session)
        runCurrent()

        vm.beginDisableBiometric()
        assertNull(vm.prepareBiometricDisableCipher())

        assertFalse(vm.state.biometricEnabled)
        assertTrue(vm.state.requiresPasswordSignIn)
        assertNull(session.session())
        assertFalse(store.enabled)
    }

    @Test fun `dismissing the dialog keeps the language`() = runTest {
        val store = FakeLanguageStore()
        val vm = viewModel(store); runCurrent()
        vm.openLanguageDialog()
        vm.dismissLanguageDialog()
        assertFalse(vm.state.showLanguageDialog)
        assertEquals(emptyList<AppLanguage>(), store.writes)
    }

    @Test fun `a blocked password change reports both fields and sends nothing`() = runTest {
        val r = Repository(); val vm = UserViewModel(r, FakeLanguageStore()); runCurrent()
        vm.openPasswordDialog()
        vm.setNewPassword("short")
        vm.updatePassword(); runCurrent()
        assertEquals(setOf(AccountField.CURRENT_PASSWORD, AccountField.NEW_PASSWORD), vm.state.fieldErrors.keys)
        assertEquals(1, vm.state.blockedSaves)
        assertTrue(vm.state.showPasswordDialog)
        assertTrue(r.passwords.isEmpty())

        vm.setCurrentPassword("old-secret")
        assertEquals(setOf(AccountField.NEW_PASSWORD), vm.state.fieldErrors.keys)
        vm.setNewPassword("secret-pass-123")
        vm.updatePassword(); runCurrent()
        assertEquals(listOf("old-secret" to "secret-pass-123"), r.passwords)
        assertTrue(vm.state.passwordChanged)
        assertEquals("", vm.state.newPassword)
    }

    @Test fun `a failed password change stays in the dialog with its own message`() = runTest {
        val r = Repository(); val vm = UserViewModel(r, FakeLanguageStore()); runCurrent()
        r.failure = IllegalStateException("Offline")
        vm.openPasswordDialog(); vm.setCurrentPassword("old-secret"); vm.setNewPassword("secret-pass-123")
        vm.updatePassword(); runCurrent()
        assertTrue(vm.state.showPasswordDialog)
        assertFalse(vm.state.isSavingPassword)
        assertFalse(vm.state.passwordChanged)
        assertEquals(UiText.Res(R.string.user_change_password_error), vm.state.dialogError)
        assertNull(vm.state.error)
        vm.setCurrentPassword("other")
        assertNull(vm.state.dialogError)
    }

    @Test fun `email is checked on leaving the field and before it is sent`() = runTest {
        val r = Repository(); val vm = UserViewModel(r, FakeLanguageStore()); runCurrent()
        vm.openEmailDialog()
        vm.setEmailInput("")
        vm.validateField(AccountField.EMAIL)
        assertTrue(vm.state.fieldErrors.isEmpty())
        vm.setEmailInput("ana@")
        assertTrue(vm.state.fieldErrors.isEmpty())
        vm.validateField(AccountField.EMAIL)
        assertEquals(UiText.Res(R.string.register_error_email), vm.state.fieldErrors[AccountField.EMAIL])
        vm.requestEmailChange(); runCurrent()
        assertTrue(r.emails.isEmpty())
        vm.setEmailInput(" ana@example.test "); vm.requestEmailChange(); runCurrent()
        assertEquals(listOf("ana@example.test"), r.emails)
        assertTrue(vm.state.emailChangeRequested)
        assertFalse(vm.state.showEmailDialog)
    }

    @Test fun `a name that is too short is reported in the profile dialog`() = runTest {
        val vm = viewModel(); runCurrent()
        vm.openProfileDialog(); vm.setNameInput("A"); vm.saveProfile(); runCurrent()
        assertEquals(UiText.Res(R.string.user_profile_error_name), vm.state.fieldErrors[AccountField.NAME])
        assertTrue(vm.state.showProfileDialog)
        vm.setNameInput("Ana"); vm.saveProfile(); runCurrent()
        assertFalse(vm.state.showProfileDialog)
        assertEquals("Ana", vm.state.profile?.user?.name)
    }
}
