package com.example.pikaroo.ui.user.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.locale.AppCompatLanguageStore
import com.example.pikaroo.common.locale.AppLanguage
import com.example.pikaroo.common.locale.AppLanguageStore
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.common.notifications.OrderNotificationReadStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.data.SessionExpiredException
import com.example.pikaroo.ui.user.data.UserRepository
import com.example.pikaroo.ui.user.model.UserState
import com.example.pikaroo.ui.orders.data.OrderNotificationRepository
import com.example.pikaroo.common.mock.toApiError
import retrofit2.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.util.Log
import javax.crypto.Cipher

class UserViewModel(
    private val repository: UserRepository,
    private val languages: AppLanguageStore = AppCompatLanguageStore(),
    private val biometricStore: BiometricCredentialStore? = null,
    private val sessionRepository: SessionRepository? = null,
    private val orderNotificationRepository: OrderNotificationRepository? = null,
    private val orderNotificationReadStore: OrderNotificationReadStore? = null
) : ViewModel() {
    var state by mutableStateOf(UserState(
        language = languages.current(),
        biometricEnabled = biometricStore?.let { it.isEnabled() && it.isAvailable() } == true
    ))
        private set

    init { refresh() }

    // Profile results replace only the profile fields, so the language setting is kept.
    fun refresh() {
        if (state.isLoading) return
        state = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val profile = repository.me()
                state = state.copy(isLoading = false, profile = profile, error = null,
                    nameInput = profile.user.name, emailInput = profile.user.email)
                loadNotifications(profile.user.id, reset = true)
            } catch (e: CancellationException) { throw e
            } catch (_: SessionExpiredException) {
                state = state.copy(isLoading = false, profile = null, error = UiText.Res(R.string.user_profile_error_session))
            } catch (_: Exception) {
                state = state.copy(isLoading = false, error = UiText.Res(R.string.user_profile_error_load))
            }
        }
    }

    fun refreshNotifications() {
        val accountId = state.profile?.user?.id ?: sessionRepository?.userId().orEmpty()
        if (accountId.isNotBlank()) loadNotifications(accountId, reset = true)
    }

    fun loadMoreNotifications() {
        val cursor = state.orderNotificationsNextCursor ?: return
        if (state.orderNotificationsLoading || state.orderNotificationsLoadingMore) return
        val accountId = state.profile?.user?.id ?: sessionRepository?.userId().orEmpty()
        if (accountId.isBlank()) return
        state = state.copy(orderNotificationsLoadingMore = true, orderNotificationsError = null)
        viewModelScope.launch {
            try {
                val page = requireNotNull(orderNotificationRepository).listNotifications(after = cursor)
                state = state.copy(
                    orderNotifications = (state.orderNotifications + page.items).distinctBy { it.id },
                    orderNotificationsNextCursor = page.nextCursor,
                    orderNotificationsLoadingMore = false,
                    orderNotificationsError = null
                )
            } catch (e: CancellationException) { throw e
            } catch (_: Exception) {
                state = state.copy(orderNotificationsLoadingMore = false, orderNotificationsError = UiText.Res(R.string.user_notifications_error))
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        val accountId = state.profile?.user?.id ?: sessionRepository?.userId().orEmpty()
        if (accountId.isBlank() || notificationId.isBlank() || notificationId in state.readOrderNotificationIds) return
        state = state.copy(readOrderNotificationIds = state.readOrderNotificationIds + notificationId)
        orderNotificationReadStore?.markRead(accountId, notificationId)
    }

    private fun loadNotifications(accountId: String, reset: Boolean) {
        val repository = orderNotificationRepository ?: return
        if (state.orderNotificationsLoading || state.orderNotificationsLoadingMore) return
        state = if (reset) state.copy(
            orderNotifications = emptyList(),
            orderNotificationsNextCursor = null,
            orderNotificationsLoading = true,
            orderNotificationsError = null,
            readOrderNotificationIds = orderNotificationReadStore?.read(accountId).orEmpty()
        ) else state.copy(
            orderNotificationsLoading = true,
            orderNotificationsError = null,
            readOrderNotificationIds = orderNotificationReadStore?.read(accountId).orEmpty()
        )
        viewModelScope.launch {
            try {
                val page = repository.listNotifications()
                state = state.copy(
                    orderNotifications = if (reset) page.items else (state.orderNotifications + page.items).distinctBy { it.id },
                    orderNotificationsNextCursor = page.nextCursor,
                    orderNotificationsLoading = false,
                    orderNotificationsError = null
                )
            } catch (e: CancellationException) { throw e
            } catch (_: Exception) {
                state = state.copy(orderNotificationsLoading = false, orderNotificationsError = UiText.Res(R.string.user_notifications_error))
            }
        }
    }

    /** The language can also change in the system settings while this ViewModel lives on. */
    fun refreshLanguage() {
        state = state.copy(language = languages.current())
    }

    /** Requests biometric confirmation before moving the refresh token out of the biometric vault. */
    fun beginDisableBiometric() {
        if (!state.biometricEnabled || state.isDisablingBiometric) return
        state = state.copy(
            biometricDisablePromptPending = true,
            biometricDisablePromptRequestId = state.biometricDisablePromptRequestId + 1,
            biometricError = null
        )
    }

    fun prepareBiometricDisableCipher(): Cipher? {
        if (!state.biometricDisablePromptPending) return null
        return try {
            biometricStore?.createDecryptionCipher()
        } catch (_: Exception) {
            invalidateBiometricCredential()
            null
        }
    }

    fun cancelBiometricDisable() {
        state = state.copy(biometricDisablePromptPending = false)
    }

    fun completeBiometricDisable(cipher: Cipher?) {
        if (!state.biometricDisablePromptPending || cipher == null) {
            cancelBiometricDisable()
            return
        }
        state = state.copy(biometricDisablePromptPending = false, isDisablingBiometric = true, biometricError = null)
        viewModelScope.launch {
            var sessionRefreshRestored = false
            try {
                val token = biometricStore?.decrypt(cipher).orEmpty()
                require(token.isNotBlank()) { "Biometric credential is empty" }
                val session = requireNotNull(sessionRepository) { "Secure session storage is unavailable" }
                session.restoreRefreshTokenAfterBiometricDisable(token)
                sessionRefreshRestored = true
                requireNotNull(biometricStore) { "Biometric credential storage is unavailable" }.clear()
                state = state.copy(isDisablingBiometric = false, biometricEnabled = false, biometricError = null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val credentialStillExists = biometricStore?.isEnabled() == true
                if (sessionRefreshRestored && credentialStillExists) {
                    runCatching { sessionRepository?.protectCurrentRefreshToken() }
                }
                state = state.copy(
                    isDisablingBiometric = false,
                    biometricEnabled = credentialStillExists,
                    biometricError = if (credentialStillExists) UiText.Res(R.string.user_biometric_disable_error) else null
                )
            }
        }
    }

    private fun invalidateBiometricCredential() {
        runCatching { biometricStore?.clear() }
        sessionRepository?.clear()
        state = state.copy(
            biometricEnabled = false,
            biometricDisablePromptPending = false,
            biometricError = UiText.Res(R.string.biometric_error_invalidated),
            requiresPasswordSignIn = true
        )
    }

    fun openLanguageDialog() {
        state = state.copy(showLanguageDialog = true)
    }

    fun dismissLanguageDialog() {
        state = state.copy(showLanguageDialog = false)
    }

    fun openProfileDialog() { state = state.copy(showProfileDialog = true, error = null, profileEditError = null, profileSaved = false,
        nameInput = state.profile?.user?.name.orEmpty()) }
    fun dismissProfileDialog() { state = state.copy(showProfileDialog = false, profileEditError = null) }
    fun setNameInput(value: String) { state = state.copy(nameInput = value, profileEditError = null) }
    fun openEmailDialog() { state = state.copy(showEmailDialog = true, emailInput = state.profile?.user?.email.orEmpty(), error = null, emailChangeRequested = false) }
    fun dismissEmailDialog() { state = state.copy(showEmailDialog = false) }
    fun setEmailInput(value: String) { state = state.copy(emailInput = value) }
    fun openPasswordDialog() { state = state.copy(showPasswordDialog = true, error = null) }
    fun dismissPasswordDialog() { state = state.copy(showPasswordDialog = false, currentPassword = "", newPassword = "") }
    fun setCurrentPassword(value: String) { state = state.copy(currentPassword = value.take(1024)) }
    fun setNewPassword(value: String) { state = state.copy(newPassword = value.take(1024)) }

    fun saveProfile() {
        val name = state.nameInput.trim()
        if (name.length !in 2..120) { state = state.copy(profileEditError = UiText.Res(R.string.user_profile_error_name)); return }
        if (state.isSavingProfile) return
        state = state.copy(isSavingProfile = true, profileEditError = null, profileSaved = false)
        viewModelScope.launch {
        try {
            val updated = repository.updateCustomerProfile(name)
            val current = state.profile
            state = state.copy(showProfileDialog = false, isSavingProfile = false, profileEditError = null, profileSaved = true,
                profile = current?.copy(user = updated), nameInput = updated.name)
        } catch (e: CancellationException) { throw e
        } catch (_: SessionExpiredException) {
            state = state.copy(isSavingProfile = false, profileEditError = UiText.Res(R.string.user_profile_error_session))
        } catch (e: Exception) {
            val http = e as? HttpException
            val apiError = http?.toApiError()
            val message = when (apiError?.code) {
                "VALIDATION_ERROR", "INVALID_NAME" -> UiText.Res(R.string.user_profile_error_name)
                "UNAUTHENTICATED", "INVALID_CREDENTIALS" -> UiText.Res(R.string.user_profile_error_session)
                "FORBIDDEN" -> UiText.Res(R.string.user_profile_error_forbidden)
                "SERVICE_UNAVAILABLE" -> UiText.Res(R.string.user_profile_error_unavailable)
                else -> when (http?.code()) {
                    401 -> UiText.Res(R.string.user_profile_error_session)
                    403 -> UiText.Res(R.string.user_profile_error_forbidden)
                    400 -> UiText.Res(R.string.user_profile_error_name)
                    in 500..599 -> UiText.Res(R.string.user_profile_error_unavailable)
                    else -> UiText.Res(R.string.user_profile_error_save)
                }
            }
            // Never log profile values, tokens, GraphQL variables, or response bodies.
            Log.w("UserViewModel", "Profile update failed: ${e::class.java.simpleName}, HTTP ${http?.code() ?: "n/a"}, API ${apiError?.code ?: "n/a"}")
            state = state.copy(isSavingProfile = false, profileEditError = message)
        }
    } }
    fun requestEmailChange() { viewModelScope.launch {
        try {
            repository.requestCustomerEmailChange(state.emailInput.trim())
            state = state.copy(showEmailDialog = false, error = null, emailChangeRequested = true)
        } catch (_: Exception) { state = state.copy(error = UiText.Res(R.string.user_profile_error_load)) }
    } }
    fun updatePassword() { viewModelScope.launch {
        if (state.newPassword.length < 10) { state = state.copy(error = UiText.Res(R.string.user_profile_error_load)); return@launch }
        try {
            repository.changeCustomerPassword(state.currentPassword, state.newPassword)
            state = state.copy(showPasswordDialog = false, currentPassword = "", newPassword = "", passwordChanged = true)
        } catch (_: Exception) { state = state.copy(error = UiText.Res(R.string.user_profile_error_load)) }
    } }

    /** Closes the dialog and applies the language; the system then recreates the activity. */
    fun selectLanguage(language: AppLanguage) {
        state = state.copy(language = language, showLanguageDialog = false)
        if (language != languages.current()) languages.set(language)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                UserViewModel(
                    container.userRepository,
                    biometricStore = container.biometricCredentialStore,
                    sessionRepository = container.sessionRepository,
                    orderNotificationRepository = container.orderNotificationRepository,
                    orderNotificationReadStore = container.orderNotificationReadStore
                )
            }
        }
    }
}
