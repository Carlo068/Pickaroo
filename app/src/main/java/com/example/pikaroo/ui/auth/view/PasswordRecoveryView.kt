package com.example.pikaroo.ui.auth.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.ui.PickarooWordmarkWhite
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLink
import com.example.pikaroo.ui.auth.viewmodel.PasswordRecoveryViewModel
import com.example.pikaroo.ui.theme.PikarooOrange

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
    var password by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(linkRequestId) {
        if (initialLink != null) {
            viewModel.acceptIncomingLink(initialLink.token)
            password = ""
            confirmation = ""
            onLinkHandled()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).imePadding()
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(color = PikarooOrange, shape = MaterialTheme.shapes.large) {
                PickarooWordmarkWhite(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).width(176.dp).height(44.dp))
            }
            Spacer(Modifier.height(24.dp))

            Text(
                text = stringResource(
                    when {
                        state.resetCompleted -> R.string.recovery_complete_title
                        state.token != null -> R.string.recovery_reset_title
                        else -> R.string.recovery_request_title
                    }
                ),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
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
                    TextButton(onClick = viewModel::startNewRequest, modifier = Modifier.testTag("recovery_new_request")) {
                        Text(stringResource(R.string.recovery_request_another))
                    }
                }
                state.token != null -> {
                    Text(stringResource(R.string.recovery_reset_description), modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(1024) },
                        label = { Text(stringResource(R.string.recovery_new_password)) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        singleLine = true,
                        enabled = !state.isLoading,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("recovery_password"),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it.take(1024) },
                        label = { Text(stringResource(R.string.recovery_confirm_password)) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        singleLine = true,
                        enabled = !state.isLoading,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("recovery_confirm_password"),
                    )
                    RecoveryError(state.error?.asString())
                    Spacer(Modifier.height(20.dp))
                    RecoveryActionButton(
                        label = stringResource(if (state.isLoading) R.string.recovery_saving else R.string.recovery_save_password),
                        isLoading = state.isLoading,
                        onClick = { viewModel.resetPassword(password, confirmation) },
                        tag = "recovery_reset_submit",
                    )
                }
                else -> {
                    Text(stringResource(R.string.recovery_request_description), modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.take(320) },
                        label = { Text(stringResource(R.string.register_email)) },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("recovery_email"),
                    )
                    if (state.requestSubmitted) {
                        Text(
                            stringResource(R.string.recovery_request_submitted),
                            color = PikarooOrange,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).testTag("recovery_request_submitted"),
                        )
                    }
                    RecoveryError(state.error?.asString())
                    Spacer(Modifier.height(20.dp))
                    RecoveryActionButton(
                        label = stringResource(if (state.isLoading) R.string.recovery_sending else R.string.recovery_send_link),
                        isLoading = state.isLoading,
                        onClick = { viewModel.requestRecovery(email) },
                        tag = "recovery_request_submit",
                    )
                }
            }
        }

        TextButton(onClick = onBackToLogin, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).testTag("recovery_back_to_login")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            Text(stringResource(R.string.recovery_back_to_login), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RecoveryActionButton(label: String, isLoading: Boolean, onClick: () -> Unit, tag: String) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = PikarooOrange),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(52.dp).testTag(tag),
    ) {
        if (isLoading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(22.dp))
        else Text(label, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RecoveryError(message: String?) {
    if (message != null) {
        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("recovery_error"))
    }
}
