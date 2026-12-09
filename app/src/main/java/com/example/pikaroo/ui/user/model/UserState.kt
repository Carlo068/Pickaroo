package com.example.pikaroo.ui.user.model

import com.example.pikaroo.R
import com.example.pikaroo.common.locale.AppLanguage
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.orders.model.OrderNotificationDto

/** The inputs of the profile, email and password dialogs. */
enum class AccountField { NAME, EMAIL, CURRENT_PASSWORD, NEW_PASSWORD }

data class UserState(
    val title: UiText = UiText.Res(R.string.user_title),
    val isLoading: Boolean = false,
    val profile: MeResponse? = null,
    val error: UiText? = null,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val showLanguageDialog: Boolean = false,
    val showProfileDialog: Boolean = false,
    val showEmailDialog: Boolean = false,
    val showPasswordDialog: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileSaved: Boolean = false,
    val isSavingEmail: Boolean = false,
    val isSavingPassword: Boolean = false,
    /** What the server answered when the open dialog was saved. */
    val dialogError: UiText? = null,
    val fieldErrors: Map<AccountField, UiText> = emptyMap(),
    /** Goes up with each save stopped by [fieldErrors], so the dialog can focus the first one. */
    val blockedSaves: Int = 0,
    val nameInput: String = "",
    val emailInput: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val passwordChanged: Boolean = false,
    val emailChangeRequested: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricDisablePromptPending: Boolean = false,
    val biometricDisablePromptRequestId: Int = 0,
    val isDisablingBiometric: Boolean = false,
    val biometricError: UiText? = null,
    val requiresPasswordSignIn: Boolean = false,
    val orderNotifications: List<OrderNotificationDto> = emptyList(),
    val orderNotificationsLoading: Boolean = false,
    val orderNotificationsLoadingMore: Boolean = false,
    val orderNotificationsError: UiText? = null,
    val orderNotificationsNextCursor: String? = null,
    val readOrderNotificationIds: Set<String> = emptySet()
)
