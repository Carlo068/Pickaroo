package com.example.pikaroo.ui.auth.view

import com.example.pikaroo.ui.theme.pikarooTextButtonColors
import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.ui.auth.data.PasswordRecoveryRules
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooWordmark
import com.example.pikaroo.common.ui.PickarooTextField
import com.example.pikaroo.common.ui.PickarooPasswordField
import com.example.pikaroo.common.text.UiText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLink
import com.example.pikaroo.ui.auth.viewmodel.PasswordRecoveryViewModel

@Composable
fun PasswordRecoveryView(
    initialLink: PasswordRecoveryLink? = null,
    linkRequestId: Long = 0L,
    onLinkHandled: () -> Unit = {},
    onBackToLogin: () -> Unit,
    viewModel: PasswordRecoveryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords are not saved with the screen state: they must never reach the disk.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var fieldErrors by remember { mutableStateOf(emptyMap<AuthField, UiText>()) }
    val focusRequesters = remember { AuthField.entries.associateWith { FocusRequester() } }

    fun submitIfReady(errors: Map<AuthField, UiText>, action: () -> Unit) {
        fieldErrors = errors
        val first = errors.keys.firstOrNull()
        if (first != null) focusRequesters.getValue(first).requestFocus() else action()
    }
    fun validate(field: AuthField, value: String, errors: Map<AuthField, UiText>) {
        val error = errors[field]
        if (value.isNotBlank() && error != null) fieldErrors = fieldErrors + (field to error)
    }
    val emailErrors = {
        if (PasswordRecoveryRules.isValidEmail(email)) emptyMap()
        else mapOf<AuthField, UiText>(AuthField.EMAIL to UiText.Res(R.string.recovery_email_invalid))
    }
    val sendRequest = { submitIfReady(emailErrors()) { viewModel.requestRecovery(email) } }
    val savePassword = {
        submitIfReady(PasswordRecoveryRules.resetErrors(password, confirmation)) { viewModel.resetPassword(password, confirmation) }
    }

    LaunchedEffect(linkRequestId) {
        if (initialLink != null) {
            viewModel.acceptIncomingLink(initialLink.token)
            password = ""
            confirmation = ""
            onLinkHandled()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PickarooWordmark()
            Spacer(Modifier.height(24.dp))

            Text(
                text = stringResource(
                    when {
                        state.resetCompleted -> R.string.recovery_complete_title
                        state.token != null -> R.string.recovery_reset_title
                        else -> R.string.recovery_request_title
                    }
                ),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp).testTag("recovery_title"),
            )
            Spacer(Modifier.height(8.dp))

            when {
                state.resetCompleted -> {
                    Text(stringResource(R.string.recovery_complete_message), modifier = Modifier.padding(horizontal = 24.dp))
                }
                state.invalidLink -> {
                    Text(
                        stringResource(R.string.recovery_invalid_link),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 24.dp).testTag("recovery_invalid_link"),
                    )
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        stringResource(R.string.recovery_request_another),
                        viewModel::startNewRequest,
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("recovery_new_request"),
                    )
                }
                state.token != null -> {
                    Text(stringResource(R.string.recovery_reset_description), modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(Modifier.height(20.dp))
                    PickarooPasswordField(
                        value = password,
                        onValueChange = { password = it.take(1024); fieldErrors = emptyMap() },
                        label = stringResource(R.string.recovery_new_password),
                        error = fieldErrors[AuthField.PASSWORD],
                        hint = stringResource(R.string.register_password_hint),
                        onBlur = { validate(AuthField.PASSWORD, password, PasswordRecoveryRules.resetErrors(password, confirmation)) },
                        enabled = !state.isLoading,
                        modifier = Modifier.padding(horizontal = 24.dp).focusRequester(focusRequesters.getValue(AuthField.PASSWORD)).testTag("recovery_password"),
                    )
                    Spacer(Modifier.height(12.dp))
                    PickarooPasswordField(
                        value = confirmation,
                        onValueChange = { confirmation = it.take(1024); fieldErrors = fieldErrors - AuthField.CONFIRM },
                        label = stringResource(R.string.recovery_confirm_password),
                        error = fieldErrors[AuthField.CONFIRM],
                        onBlur = { validate(AuthField.CONFIRM, confirmation, PasswordRecoveryRules.resetErrors(password, confirmation)) },
                        enabled = !state.isLoading,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { savePassword() }),
                        modifier = Modifier.padding(horizontal = 24.dp).focusRequester(focusRequesters.getValue(AuthField.CONFIRM)).testTag("recovery_confirm_password"),
                    )
                    RecoveryError(state.error?.asString())
                    Spacer(Modifier.height(20.dp))
                    RecoveryActionButton(
                        label = stringResource(if (state.isLoading) R.string.recovery_saving else R.string.recovery_save_password),
                        isLoading = state.isLoading,
                        onClick = { savePassword() },
                        tag = "recovery_reset_submit",
                    )
                }
                else -> {
                    Text(stringResource(R.string.recovery_request_description), modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(Modifier.height(20.dp))
                    PickarooTextField(
                        value = email,
                        onValueChange = { email = it.take(320); fieldErrors = emptyMap() },
                        label = stringResource(R.string.register_email),
                        error = fieldErrors[AuthField.EMAIL],
                        onBlur = { validate(AuthField.EMAIL, email, emailErrors()) },
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { sendRequest() }),
                        modifier = Modifier.padding(horizontal = 24.dp).focusRequester(focusRequesters.getValue(AuthField.EMAIL)).testTag("recovery_email"),
                    )
                    if (state.requestSubmitted) {
                        Text(
                            stringResource(R.string.recovery_request_submitted),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).testTag("recovery_request_submitted"),
                        )
                    }
                    RecoveryError(state.error?.asString())
                    Spacer(Modifier.height(20.dp))
                    RecoveryActionButton(
                        label = stringResource(if (state.isLoading) R.string.recovery_sending else R.string.recovery_send_link),
                        isLoading = state.isLoading,
                        onClick = { sendRequest() },
                        tag = "recovery_request_submit",
                    )
                }
            }
        }

        TextButton(
            onClick = onBackToLogin,
            colors = pikarooTextButtonColors(MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).heightIn(min = 48.dp).testTag("recovery_back_to_login"),
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            Text(stringResource(R.string.recovery_back_to_login), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RecoveryActionButton(label: String, isLoading: Boolean, onClick: () -> Unit, tag: String) {
    PrimaryButton(label, onClick, Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag(tag), loading = isLoading)
}

@Composable
private fun RecoveryError(message: String?) {
    if (message != null) {
        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("recovery_error"))
    }
}
