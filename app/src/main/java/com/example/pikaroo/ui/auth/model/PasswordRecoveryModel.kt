package com.example.pikaroo.ui.auth.model

import com.example.pikaroo.common.text.UiText

data class PasswordRecoveryUiState(
    val isLoading: Boolean = false,
    val token: String? = null,
    val invalidLink: Boolean = false,
    val requestSubmitted: Boolean = false,
    val resetCompleted: Boolean = false,
    val error: UiText? = null,
)
