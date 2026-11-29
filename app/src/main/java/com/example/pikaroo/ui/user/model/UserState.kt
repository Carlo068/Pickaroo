package com.example.pikaroo.ui.user.model

import com.example.pikaroo.R
import com.example.pikaroo.common.locale.AppLanguage
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.model.MeResponse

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
    val nameInput: String = "",
    val usernameInput: String = "",
    val emailInput: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val passwordChanged: Boolean = false,
    val emailChangeRequested: Boolean = false
)
