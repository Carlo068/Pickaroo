package com.example.pikaroo.ui.auth.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikaroo.PikarooApp
import com.example.pikaroo.common.network.ApiErrorMessageMapper
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.auth.network.AuthApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** FAILED is a definitive rejection; RETRYABLE is a transient network, rate-limit or outage error. */
enum class EmailVerificationStatus { VERIFYING, VERIFIED, FAILED, RETRYABLE }

/** Redeems the one-time token from the emailed verification link (verifyCustomerEmail). */
class VerifyEmailViewModel internal constructor(
    application: Application,
    private val authApi: AuthApi
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, (application as PikarooApp).container.authApi)

    private val _status = MutableStateFlow(EmailVerificationStatus.VERIFYING)
    val status: StateFlow<EmailVerificationStatus> = _status.asStateFlow()

    private val _retryMessage = MutableStateFlow<UiText?>(null)
    /** Specific text for the RETRYABLE state (offline, rate limited, service unavailable). */
    val retryMessage: StateFlow<UiText?> = _retryMessage.asStateFlow()

    private var currentToken: String? = null
    private var job: Job? = null

    /**
     * A null token (malformed link) fails without calling the API. Repeats of the same token
     * are ignored while the call is in flight or once it succeeded, because the token is
     * single-use and the screen can be recomposed or re-entered with the same link.
     */
    fun verify(token: String?) {
        if (token == null) {
            job?.cancel()
            currentToken = null
            _status.value = EmailVerificationStatus.FAILED
            return
        }
        if (token == currentToken &&
            (job?.isActive == true || _status.value == EmailVerificationStatus.VERIFIED)
        ) return
        job?.cancel()
        currentToken = token
        _retryMessage.value = null
        _status.value = EmailVerificationStatus.VERIFYING
        job = viewModelScope.launch {
            try {
                _status.value =
                    if (authApi.verifyCustomerEmail(token)) EmailVerificationStatus.VERIFIED
                    else EmailVerificationStatus.FAILED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.isTransient()) {
                    _retryMessage.value = ApiErrorMessageMapper.fromThrowable(e)
                    _status.value = EmailVerificationStatus.RETRYABLE
                } else {
                    _status.value = EmailVerificationStatus.FAILED
                }
            }
        }
    }

    /** Retries the last token after a transient error. */
    fun retry() {
        if (_status.value == EmailVerificationStatus.RETRYABLE) verify(currentToken)
    }

    private fun Exception.isTransient() =
        this is IOException || (this is HttpException && code() in setOf(429, 503))
}
