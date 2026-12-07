package com.example.pikaroo.ui.auth.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikaroo.PikarooApp
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLinkParser
import com.example.pikaroo.ui.auth.data.PasswordRecoveryRules
import com.example.pikaroo.ui.auth.model.PasswordRecoveryUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PasswordRecoveryViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PikarooApp).container
    private val authApi = container.authApi
    private val sessionRepository = container.sessionRepository
    private val biometricCredentialStore = container.biometricCredentialStore

    private val _uiState = MutableStateFlow(PasswordRecoveryUiState())
    val uiState: StateFlow<PasswordRecoveryUiState> = _uiState.asStateFlow()

    fun acceptIncomingLink(token: String?) {
        val validToken = token?.takeIf(PasswordRecoveryLinkParser::isValidToken)
        _uiState.update {
            it.copy(
                token = validToken,
                invalidLink = validToken == null,
                requestSubmitted = false,
                resetCompleted = false,
                error = if (validToken == null) UiText.Res(R.string.recovery_invalid_link) else null,
            )
        }
    }

    fun startNewRequest() {
        _uiState.update { it.copy(token = null, invalidLink = false, requestSubmitted = false, resetCompleted = false, error = null) }
    }

    fun requestRecovery(email: String) {
        if (_uiState.value.isLoading) return
        val normalizedEmail = email.trim()
        if (!PasswordRecoveryRules.isValidEmail(normalizedEmail)) {
            _uiState.update { it.copy(error = UiText.Res(R.string.recovery_email_invalid), requestSubmitted = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, requestSubmitted = false) }
            try {
                if (!authApi.requestPasswordRecovery(normalizedEmail)) throw IllegalStateException("Recovery request was not accepted")
                _uiState.update { it.copy(isLoading = false, requestSubmitted = true) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = UiText.Res(R.string.recovery_request_error)) }
            }
        }
    }

    fun resetPassword(password: String, confirmation: String) {
        if (_uiState.value.isLoading) return
        val token = _uiState.value.token
        if (token == null) {
            _uiState.update { it.copy(invalidLink = true, error = UiText.Res(R.string.recovery_invalid_link)) }
            return
        }
        if (!PasswordRecoveryRules.isValidPassword(password)) {
            _uiState.update { it.copy(error = UiText.Res(R.string.recovery_password_invalid)) }
            return
        }
        if (password != confirmation) {
            _uiState.update { it.copy(error = UiText.Res(R.string.recovery_password_mismatch)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                if (!authApi.resetPassword(token, password)) {
                    _uiState.update { it.copy(isLoading = false, token = null, invalidLink = true, error = UiText.Res(R.string.recovery_invalid_link)) }
                    return@launch
                }
                // The backend revokes every session; discard this device's stale session and biometric refresh credential too.
                sessionRepository.clear()
                runCatching { biometricCredentialStore?.clear() }
                _uiState.update { it.copy(isLoading = false, token = null, resetCompleted = true) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = UiText.Res(R.string.recovery_reset_error)) }
            }
        }
    }
}
