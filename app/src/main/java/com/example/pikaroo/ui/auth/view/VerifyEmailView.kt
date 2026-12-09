package com.example.pikaroo.ui.auth.view

import com.example.pikaroo.common.ui.PrimaryButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.ui.auth.data.EmailVerificationLink
import com.example.pikaroo.ui.auth.viewmodel.EmailVerificationStatus
import com.example.pikaroo.ui.auth.viewmodel.VerifyEmailViewModel

/** Shown when the verification link from the email opens the app. */
@Composable
fun VerifyEmailView(
    link: EmailVerificationLink?,
    linkRequestId: Long,
    onLinkHandled: () -> Unit,
    onGoToLogin: () -> Unit,
    hasSession: Boolean = false,
    viewModel: VerifyEmailViewModel = viewModel(),
) {
    val status by viewModel.status.collectAsState()
    val retryMessage by viewModel.retryMessage.collectAsState()

    LaunchedEffect(linkRequestId) {
        if (link != null) {
            viewModel.verify(link.token)
            onLinkHandled()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.verify_email_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        when (status) {
            EmailVerificationStatus.VERIFYING -> {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.verify_email_progress), textAlign = TextAlign.Center)
            }
            EmailVerificationStatus.VERIFIED -> Text(
                stringResource(R.string.verify_email_success),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("verify_email_success"),
            )
            EmailVerificationStatus.RETRYABLE -> {
                Text(
                    retryMessage?.asString() ?: stringResource(R.string.common_error_generic),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("verify_email_retryable"),
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(
                    stringResource(R.string.verify_email_retry),
                    viewModel::retry,
                    Modifier.fillMaxWidth().testTag("verify_email_retry"),
                )
            }
            EmailVerificationStatus.FAILED -> Text(
                stringResource(R.string.verify_email_failed),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("verify_email_failed"),
            )
        }
        if (status == EmailVerificationStatus.VERIFIED || status == EmailVerificationStatus.FAILED) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                stringResource(if (hasSession) R.string.verify_email_continue else R.string.verify_email_to_login),
                onGoToLogin,
                Modifier.fillMaxWidth().testTag("verify_email_to_login"),
            )
        }
    }
}
