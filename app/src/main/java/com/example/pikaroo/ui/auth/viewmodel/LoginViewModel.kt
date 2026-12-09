package com.example.pikaroo.ui.auth.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.LoginState
import com.example.pikaroo.ui.auth.model.LoginUiState
import com.example.pikaroo.ui.auth.model.BiometricPromptAction
import com.example.pikaroo.ui.auth.data.BiometricCredentialPersistenceException
import com.example.pikaroo.ui.auth.data.BiometricIdentityLookupException
import com.example.pikaroo.ui.auth.data.BiometricRefreshRejectedException
import com.example.pikaroo.ui.auth.data.PendingBiometricSignIn
import com.example.pikaroo.ui.auth.model.RegisterState
import com.example.pikaroo.PikarooApp
import com.example.pikaroo.ui.auth.model.RegisterRequest
import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.ui.auth.model.fieldErrors
import com.example.pikaroo.ui.auth.model.registrationErrorMessage
import com.example.pikaroo.common.mock.toApiError
import com.example.pikaroo.common.di.AppContainer
import com.example.pikaroo.common.network.ApiErrorMessageMapper
import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.ui.auth.data.BiometricSignInCoordinator
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.network.AuthApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.net.SocketTimeoutException
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import javax.crypto.Cipher

/**
 * ViewModel de la pantalla de login. Dueño del estado ([LoginUiState]) y de la
 * lógica: llamar a la API, guardar la sesión y traducir los errores a mensajes.
 *
 * Extiende [AndroidViewModel] para pasarle el Context al contenedor de dependencias
 * sin arriesgar fugas de memoria (mismo criterio que OnboardingViewModel).
 */
class LoginViewModel internal constructor(
    application: Application,
    private val authService: AuthApi,
    private val session: SessionRepository,
    private val biometricStore: BiometricCredentialStore?,
    private val biometricSignIn: BiometricSignInCoordinator?
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, (application as PikarooApp).container)

    private constructor(application: Application, container: AppContainer) : this(
        application,
        container.authApi,
        container.sessionRepository,
        container.biometricCredentialStore,
        container.biometricSignInCoordinator
    )

    private var pendingBiometricSignIn: PendingBiometricSignIn? = null

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    var isLoginTab by mutableStateOf(true)
        private set

    var loginState by mutableStateOf(LoginState())
        private set

    var registerState by mutableStateOf(RegisterState())
        private set

    init {
        val store = biometricStore
        _uiState.update {
            it.copy(
                biometricAvailable = store?.isAvailable() == true,
                biometricEnabled = store?.isEnabled() == true
            )
        }
    }

    fun toggleTab(isLogin: Boolean) {
        if (_uiState.value.isLoading) return
        isLoginTab = isLogin
        _uiState.update { it.copy(fieldErrors = emptyMap()) }
        clearError()
    }

    fun onLoginEmailChange(email: String) {
        loginState = loginState.copy(email = email)
        clearFieldError(AuthField.EMAIL)
        clearError()
    }

    fun onLoginPasswordChange(password: String) {
        loginState = loginState.copy(password = password)
        clearFieldError(AuthField.PASSWORD)
        // Typing the password must not hide the resend offered for this (unverified) email.
        if (!_uiState.value.emailNotVerified) clearError()
    }

    fun toggleLoginPasswordVisibility() {
        loginState = loginState.copy(isPasswordVisible = !loginState.isPasswordVisible)
    }

    fun onRegisterNameChange(name: String) {
        registerState = registerState.copy(name = name)
        clearFieldError(AuthField.NAME)
        clearError()
    }

    fun onRegisterEmailChange(email: String) {
        registerState = registerState.copy(email = email)
        clearFieldError(AuthField.EMAIL)
        clearError()
    }

    fun onRegisterPasswordChange(password: String) {
        registerState = registerState.copy(password = password)
        clearFieldError(AuthField.PASSWORD)
        // The other password may match this one now.
        clearFieldError(AuthField.CONFIRM)
        clearError()
    }

    fun onRegisterConfirmPasswordChange(confirmPassword: String) {
        registerState = registerState.copy(confirmPassword = confirmPassword)
        clearFieldError(AuthField.CONFIRM)
        clearError()
    }

    fun toggleRegisterPasswordVisibility() {
        registerState = registerState.copy(isPasswordVisible = !registerState.isPasswordVisible)
    }

    /** Checks one field when the user leaves it. Empty fields wait for the submit. */
    fun validateField(field: AuthField) {
        val isBlank = when (field) {
            AuthField.NAME -> registerState.name
            AuthField.EMAIL -> if (isLoginTab) loginState.email else registerState.email
            AuthField.PASSWORD -> if (isLoginTab) loginState.password else registerState.password
            AuthField.CONFIRM -> registerState.confirmPassword
        }.isBlank()
        if (isBlank) return
        val error = currentFieldErrors()[field] ?: return
        _uiState.update { it.copy(fieldErrors = it.fieldErrors + (field to error)) }
    }

    private fun currentFieldErrors() = if (isLoginTab) loginState.fieldErrors() else registerState.fieldErrors()

    private fun clearFieldError(field: AuthField) {
        _uiState.update { it.copy(fieldErrors = it.fieldErrors - field) }
    }

    /** Shows every problem of the form and returns true when there is at least one. */
    private fun blockSubmit(): Boolean {
        val errors = currentFieldErrors()
        _uiState.update {
            if (errors.isEmpty()) it.copy(fieldErrors = errors)
            else it.copy(fieldErrors = errors, error = null, blockedSubmits = it.blockedSubmits + 1)
        }
        return errors.isNotEmpty()
    }

    /**
     * Intenta iniciar sesión con lo escrito en el formulario. Flujo:
     * 1. Valida que los campos no estén vacíos.
     * 2. isLoading = true, limpia error previo.
     * 3. POST /api/auth/login/ (con un reintento si el servidor está dormido).
     * 4. Guarda access + refresh + user y pone isLoggedIn = true.
     * 5. Cualquier fallo se traduce a un mensaje para el formulario.
     */
    fun login() {
        if (_uiState.value.isLoading) return
        if (blockSubmit()) return
        val email = loginState.email.trim()
        val password = loginState.password

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, emailNotVerified = false, resendNotice = null, registrationSubmitted = false, verificationEmail = null) }
            try {
                val response = loginWithRetry(LoginRequest(email, password))
                // One device credential belongs to one account. Re-enrollment is explicit.
                runCatching { biometricStore?.clear() }
                session.save(response)
                val canOfferBiometrics = biometricStore?.isAvailable() == true
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        biometricEnabled = false,
                        biometricAvailable = canOfferBiometrics,
                        biometricFallbackRequired = false,
                        biometricFailureCount = 0,
                        showBiometricOptIn = canOfferBiometrics,
                        isLoggedIn = !canOfferBiometrics
                    )
                }
            } catch (e: CancellationException) { throw e
            } catch (e: HttpException) {
                val code = e.toApiError()?.code
                _uiState.update {
                    when (code) {
                        "EMAIL_NOT_VERIFIED" -> it.copy(
                            isLoading = false,
                            emailNotVerified = true,
                            error = ApiErrorMessageMapper.fromCode(code)
                        )
                        "RATE_LIMITED", "SERVICE_UNAVAILABLE" ->
                            it.copy(isLoading = false, error = ApiErrorMessageMapper.fromCode(code))
                        else -> it.copy(isLoading = false, error = messageForHttp(e.code()))
                    }
                }
            } catch (e: SocketTimeoutException) {
                _uiState.update {
                    it.copy(isLoading = false, error = UiText.Res(R.string.login_error_server_starting))
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = UiText.Res(R.string.login_error_offline))
                }
            }
        }
    }

    /**
     * El registro no inicia sesión: la cuenta queda pendiente de verificar el correo y el
     * usuario entra después, desde la pestaña de inicio de sesión.
     */
    fun register() {
        if (_uiState.value.isLoading) return
        if (blockSubmit()) return
        val fields = registerState
        val request = RegisterRequest(fields.name.trim(), fields.email.trim(), fields.password)
        _uiState.update {
            it.copy(isLoading = true, error = null, registrationSubmitted = false, verificationEmail = null, resendNotice = null)
        }
        viewModelScope.launch {
            try {
                // No se reintenta el registro automáticamente: una respuesta perdida podría duplicar la petición.
                authService.register(request)
                registerState = RegisterState()
                _uiState.update {
                    it.copy(isLoading = false, registrationSubmitted = true, verificationEmail = request.email)
                }
            } catch (e: CancellationException) { throw e
            } catch (e: HttpException) {
                _uiState.update { it.copy(isLoading = false, error = registrationErrorMessage(e.toApiError()?.code)) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = UiText.Res(R.string.register_error_offline)) }
            }
        }
    }

    /**
     * Reenvía el correo de verificación a la dirección registrada o, en el login, a la escrita.
     * La API responde true aunque la cuenta no exista, así que el aviso no revela nada.
     */
    fun resendVerification() {
        val state = _uiState.value
        if (state.isLoading) return
        // The active tab decides which address: the login field, or the one just registered.
        val email = (if (isLoginTab) loginState.email else state.verificationEmail.orEmpty()).trim()
        if (email.isBlank()) return
        _uiState.update { it.copy(isLoading = true, error = null, resendNotice = null) }
        viewModelScope.launch {
            try {
                authService.resendCustomerVerification(email)
                _uiState.update { it.copy(isLoading = false, resendNotice = UiText.Res(R.string.verification_resend_sent)) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(e), resendNotice = null)
                }
            }
        }
    }

    /** Limpia el mensaje de error y el aviso de verificación (p. ej. cuando el usuario vuelve a escribir). */
    fun clearError() {
        val s = _uiState.value
        if (s.error != null || s.registrationSubmitted || s.emailNotVerified || s.resendNotice != null || s.verificationEmail != null) {
            _uiState.update {
                it.copy(
                    error = null,
                    registrationSubmitted = false,
                    emailNotVerified = false,
                    resendNotice = null,
                    verificationEmail = null
                )
            }
        }
    }

    fun beginBiometricEnrollment() {
        if (_uiState.value.isLoading || biometricStore?.isAvailable() != true) return
        _uiState.update {
            it.copy(
                biometricPromptAction = BiometricPromptAction.ENROLL,
                biometricPromptRequestId = it.biometricPromptRequestId + 1,
                biometricFailureCount = 0,
                error = null
            )
        }
    }

    fun skipBiometricEnrollment() {
        _uiState.update {
            it.copy(
                showBiometricOptIn = false,
                biometricPromptAction = null,
                isLoggedIn = true
            )
        }
    }

    fun beginBiometricSignIn() {
        if (_uiState.value.isLoading || biometricStore?.isEnabled() != true) return
        _uiState.update {
            it.copy(
                biometricPromptAction = BiometricPromptAction.SIGN_IN,
                biometricPromptRequestId = it.biometricPromptRequestId + 1,
                biometricFailureCount = 0,
                error = null
            )
        }
    }

    /** Prepare the exact Keystore operation that Android's prompt will authorize. */
    fun prepareBiometricPromptCipher(): Cipher? {
        val action = _uiState.value.biometricPromptAction
        return try {
            when (action) {
                BiometricPromptAction.ENROLL, BiometricPromptAction.SAVE_ROTATED_TOKEN ->
                    biometricStore?.createEncryptionCipher()
                BiometricPromptAction.SIGN_IN -> biometricStore?.createDecryptionCipher()
                null -> null
            }
        } catch (_: Exception) {
            if (action == BiometricPromptAction.SIGN_IN) {
                // Keystore keys are invalidated when the enrolled biometric set changes.
                clearBiometricCredential()
                _uiState.update {
                    it.copy(
                        biometricPromptAction = null,
                        biometricEnabled = false,
                        biometricFallbackRequired = true,
                        error = UiText.Res(R.string.biometric_error_invalidated)
                    )
                }
            }
            null
        }
    }

    /** The successful CryptoObject carries the Keystore-authorized operation. */
    fun completeBiometricPrompt(authenticatedCipher: Cipher?) {
        if (authenticatedCipher == null) {
            onBiometricPromptError(enrollmentFailed = _uiState.value.biometricPromptAction == BiometricPromptAction.ENROLL)
            return
        }
        when (_uiState.value.biometricPromptAction) {
            BiometricPromptAction.ENROLL -> completeBiometricEnrollment(authenticatedCipher)
            BiometricPromptAction.SIGN_IN -> completeBiometricSignIn(authenticatedCipher)
            BiometricPromptAction.SAVE_ROTATED_TOKEN -> completeRotatedTokenSave(authenticatedCipher)
            null -> Unit
        }
    }

    private fun completeBiometricEnrollment(authenticatedCipher: Cipher) {
        try {
            val refreshToken = session.refreshToken()
            biometricStore?.encryptAndStore(authenticatedCipher, refreshToken)
                ?: error("Biometric storage is unavailable")
            session.protectCurrentRefreshToken()
            _uiState.update {
                it.copy(
                    showBiometricOptIn = false,
                    biometricPromptAction = null,
                    biometricEnabled = true,
                    isLoggedIn = true,
                    biometricFailureCount = 0
                )
            }
        } catch (_: Exception) {
            clearBiometricCredential()
            _uiState.update {
                it.copy(
                    showBiometricOptIn = false,
                    biometricPromptAction = null,
                    biometricEnabled = false,
                    isLoggedIn = true
                )
            }
        }
    }

    private fun completeBiometricSignIn(authenticatedCipher: Cipher) {
        val coordinator = biometricSignIn ?: run {
            onBiometricPromptError(enrollmentFailed = false)
            return
        }
        session.clear()
        _uiState.update { it.copy(isLoading = true, error = null, biometricPromptAction = null) }
        viewModelScope.launch {
            try {
                val pending = coordinator.refreshAfterBiometric(authenticatedCipher)
                // Compose can react to the new request immediately; publish its backing token pair first.
                pendingBiometricSignIn = pending
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        biometricPromptAction = BiometricPromptAction.SAVE_ROTATED_TOKEN,
                        biometricPromptRequestId = it.biometricPromptRequestId + 1,
                        biometricFailureCount = 0,
                        biometricFallbackRequired = false,
                        error = null
                    )
                }
            } catch (e: BiometricRefreshRejectedException) {
                clearBiometricCredential()
                session.clear()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        biometricEnabled = biometricStore?.isEnabled() == true,
                        error = UiText.Res(R.string.biometric_error_expired)
                    )
                }
            } catch (e: BiometricCredentialPersistenceException) {
                clearBiometricCredential()
                session.clear()
                _uiState.update {
                    it.copy(isLoading = false, biometricEnabled = false, error = UiText.Res(R.string.biometric_error_fallback))
                }
            } catch (e: BiometricIdentityLookupException) {
                session.clear()
                _uiState.update {
                    it.copy(isLoading = false, biometricEnabled = biometricStore?.isEnabled() == true, error = UiText.Res(R.string.login_error_offline))
                }
            } catch (_: HttpException) {
                session.clear()
                _uiState.update {
                    it.copy(isLoading = false, biometricEnabled = biometricStore?.isEnabled() == true, error = UiText.Res(R.string.biometric_error_fallback))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Network failure may have happened before or after token rotation; keep the encrypted
                // credential so the user can retry. No local session is created until `me` succeeds.
                session.clear()
                _uiState.update { it.copy(isLoading = false, error = UiText.Res(R.string.login_error_offline)) }
            }
        }
    }

    private fun completeRotatedTokenSave(authenticatedCipher: Cipher) {
        val coordinator = biometricSignIn
        val pending = pendingBiometricSignIn
        if (coordinator == null || pending == null) {
            clearBiometricCredential()
            session.clear()
            _uiState.update { it.copy(biometricPromptAction = null, biometricEnabled = false, error = UiText.Res(R.string.biometric_error_fallback)) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null, biometricPromptAction = null) }
        viewModelScope.launch {
            try {
                coordinator.finishSignIn(pending, authenticatedCipher)
                pendingBiometricSignIn = null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        biometricEnabled = biometricStore?.isEnabled() == true,
                        biometricFailureCount = 0,
                        biometricFallbackRequired = false
                    )
                }
            } catch (e: BiometricCredentialPersistenceException) {
                pendingBiometricSignIn = null
                clearBiometricCredential()
                session.clear()
                _uiState.update { it.copy(isLoading = false, biometricEnabled = false, error = UiText.Res(R.string.biometric_error_fallback)) }
            } catch (e: BiometricIdentityLookupException) {
                pendingBiometricSignIn = null
                session.clear()
                _uiState.update { it.copy(isLoading = false, biometricEnabled = biometricStore?.isEnabled() == true, error = UiText.Res(R.string.login_error_offline)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                pendingBiometricSignIn = null
                session.clear()
                _uiState.update { it.copy(isLoading = false, biometricEnabled = biometricStore?.isEnabled() == true, error = UiText.Res(R.string.login_error_offline)) }
            }
        }
    }

    fun onBiometricAttemptFailed(): Boolean {
        val count = _uiState.value.biometricFailureCount + 1
        val exhausted = count >= MAX_BIOMETRIC_ATTEMPTS
        val saveWasPending = _uiState.value.biometricPromptAction == BiometricPromptAction.SAVE_ROTATED_TOKEN
        if (exhausted && saveWasPending) {
            pendingBiometricSignIn = null
            clearBiometricCredential()
            session.clear()
        }
        _uiState.update {
            it.copy(
                biometricFailureCount = count,
                biometricFallbackRequired = exhausted,
                biometricPromptAction = if (exhausted) null else it.biometricPromptAction,
                error = if (exhausted) UiText.Res(R.string.biometric_error_attempts) else it.error,
                showBiometricOptIn = if (exhausted && it.biometricPromptAction == BiometricPromptAction.ENROLL) false else it.showBiometricOptIn,
                isLoggedIn = if (exhausted && it.biometricPromptAction == BiometricPromptAction.ENROLL) true else it.isLoggedIn
            )
        }
        return exhausted
    }

    fun onBiometricPromptError(enrollmentFailed: Boolean) {
        if (!enrollmentFailed && _uiState.value.biometricFallbackRequired) return
        val rotatedTokenWasPending = _uiState.value.biometricPromptAction == BiometricPromptAction.SAVE_ROTATED_TOKEN
        if (rotatedTokenWasPending) {
            pendingBiometricSignIn = null
            clearBiometricCredential()
            session.clear()
        }
        if (enrollmentFailed) {
            clearBiometricCredential()
            _uiState.update {
                it.copy(
                    showBiometricOptIn = false,
                    biometricPromptAction = null,
                    biometricEnabled = false,
                    isLoggedIn = true
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    biometricPromptAction = null,
                    biometricFailureCount = 0,
                    biometricEnabled = biometricStore?.isEnabled() == true,
                    error = UiText.Res(R.string.biometric_error_fallback)
                )
            }
        }
    }

    private fun clearBiometricCredential() {
        runCatching { biometricStore?.clear() }
    }

    /**
     * Llama al login y, si el primer intento cae por timeout (cold start de Render),
     * reintenta una sola vez.
     */
    private suspend fun loginWithRetry(request: LoginRequest): LoginResponse =
        try {
            authService.login(request)
        } catch (e: SocketTimeoutException) {
            authService.login(request)
        }

    private fun messageForHttp(code: Int): UiText = when (code) {
        401 -> UiText.Res(R.string.login_error_invalid_credentials)
        400 -> UiText.Res(R.string.login_error_bad_request)
        else -> UiText.Res(R.string.login_error_generic)
    }

    private companion object {
        const val MAX_BIOMETRIC_ATTEMPTS = 3
    }
}
