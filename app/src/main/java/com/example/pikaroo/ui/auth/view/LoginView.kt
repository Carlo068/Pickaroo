package com.example.pikaroo.ui.auth.view

import com.example.pikaroo.ui.theme.positive
import com.example.pikaroo.ui.theme.pikarooOutlinedButtonColors
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.LightStatusBarIcons
import com.example.pikaroo.ui.theme.DarkBand
import com.example.pikaroo.ui.auth.model.AuthField
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooTextField
import com.example.pikaroo.common.ui.PickarooPasswordField
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.ConfirmDialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.fragment.app.FragmentActivity
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.auth.viewmodel.LoginViewModel
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.ui.PickarooWordmarkWhite

/**
 * Pantalla de inicio de sesión. Solo dibuja: el estado (carga, error, sesión
 * iniciada) y la lógica viven en [LoginViewModel].
 *
 * Cuando el login es correcto, [LoginViewModel] pone isLoggedIn = true y esta
 * vista dispara [onLoginSuccess] para que quien la use decida a dónde navegar.
 *
 * Registro y login guardan la sesión antes de navegar al modo autorizado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginView(
    onLoginSuccess: () -> Unit,
    onBrowseCatalog: () -> Unit = {},
    onForgotPassword: () -> Unit = {},
    viewModel: LoginViewModel = viewModel()
) {
    val isLogin = viewModel.isLoginTab
    val loginState = viewModel.loginState
    val registerState = viewModel.registerState
    val uiState by viewModel.uiState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context.findFragmentActivity()
    val currentPromptAction by rememberUpdatedState(uiState.biometricPromptAction)
    val biometricPrompt = remember(activity, viewModel) {
        activity?.let { host ->
            lateinit var prompt: BiometricPrompt
            prompt = BiometricPrompt(
                host,
                ContextCompat.getMainExecutor(host),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (currentPromptAction == null) return
                        viewModel.completeBiometricPrompt(result.cryptoObject?.cipher)
                    }

                    override fun onAuthenticationFailed() {
                        if (viewModel.onBiometricAttemptFailed()) {
                            prompt.cancelAuthentication()
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        val enrollment = currentPromptAction == com.example.pikaroo.ui.auth.model.BiometricPromptAction.ENROLL
                        if (enrollment && errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            viewModel.skipBiometricEnrollment()
                        } else {
                            viewModel.onBiometricPromptError(enrollmentFailed = enrollment && errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_CANCELED)
                        }
                    }
                }
            )
            prompt
        }
    }

    LaunchedEffect(uiState.isLoggedIn) {
        if (uiState.isLoggedIn) onLoginSuccess()
    }
    LaunchedEffect(uiState.biometricPromptRequestId) {
        val action = uiState.biometricPromptAction ?: return@LaunchedEffect
        val prompt = biometricPrompt ?: run {
            viewModel.onBiometricPromptError(enrollmentFailed = action == com.example.pikaroo.ui.auth.model.BiometricPromptAction.ENROLL)
            return@LaunchedEffect
        }
        val isEnrollment = action == com.example.pikaroo.ui.auth.model.BiometricPromptAction.ENROLL
        val isTokenSave = action == com.example.pikaroo.ui.auth.model.BiometricPromptAction.SAVE_ROTATED_TOKEN
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(when {
                isEnrollment -> R.string.biometric_opt_in_title
                isTokenSave -> R.string.biometric_save_title
                else -> R.string.biometric_login_title
            }))
            .setSubtitle(context.getString(when {
                isEnrollment -> R.string.biometric_opt_in_subtitle
                isTokenSave -> R.string.biometric_save_subtitle
                else -> R.string.biometric_login_subtitle
            }))
            .setNegativeButtonText(context.getString(R.string.biometric_use_password))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        val cipher = viewModel.prepareBiometricPromptCipher()
        if (cipher == null) {
            viewModel.onBiometricPromptError(enrollmentFailed = isEnrollment)
        } else {
            prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        }
    }
    val focusRequesters = remember { AuthField.entries.associateWith { FocusRequester() } }
    LaunchedEffect(uiState.blockedSubmits) {
        uiState.fieldErrors.keys.firstOrNull()?.let { focusRequesters.getValue(it).requestFocus() }
    }
    fun Modifier.focusFor(field: AuthField) = focusRequester(focusRequesters.getValue(field))
    val submit = { if (isLogin) viewModel.login() else viewModel.register() }
    val submitOnDone = KeyboardActions(onDone = { submit() })

    // The dark header is drawn behind the status bar.
    LightStatusBarIcons()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp)
                .background(DarkBand)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .statusBarsPadding()
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                PickarooWordmarkWhite(modifier = Modifier.width(144.dp).height(36.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (isLogin) stringResource(R.string.login_welcome) else stringResource(R.string.login_title_register),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = if (isLogin) stringResource(R.string.login_subtitle) else stringResource(R.string.login_subtitle_register),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Keeps the footer link above the navigation bar; the keyboard inset (imePadding on
                // the parent) already covers it, so nothing is added while the keyboard is open.
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // Centred, width-limited form so tablets do not stretch it edge to edge.
          Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            // Tab Selector
            TabSelector(
                isLogin = isLogin,
                onTabSelected = { viewModel.toggleTab(it) }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Form Fields
            if (!isLogin) {
                PickarooTextField(
                    value = registerState.name,
                    onValueChange = { viewModel.onRegisterNameChange(it) },
                    label = stringResource(R.string.login_full_name),
                    error = uiState.fieldErrors[AuthField.NAME],
                    onBlur = { viewModel.validateField(AuthField.NAME) },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.focusFor(AuthField.NAME).testTag("register_name")
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            PickarooTextField(
                value = if (isLogin) loginState.email else registerState.email,
                onValueChange = { if (isLogin) viewModel.onLoginEmailChange(it) else viewModel.onRegisterEmailChange(it) },
                label = stringResource(R.string.register_email),
                error = uiState.fieldErrors[AuthField.EMAIL],
                onBlur = { viewModel.validateField(AuthField.EMAIL) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.focusFor(AuthField.EMAIL).testTag(if (isLogin) "login_email" else "register_email"),
                enabled = !uiState.isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            PickarooPasswordField(
                value = if (isLogin) loginState.password else registerState.password,
                onValueChange = { if (isLogin) viewModel.onLoginPasswordChange(it) else viewModel.onRegisterPasswordChange(it) },
                label = stringResource(R.string.login_password),
                error = uiState.fieldErrors[AuthField.PASSWORD],
                hint = if (isLogin) null else stringResource(R.string.register_password_hint),
                onBlur = { viewModel.validateField(AuthField.PASSWORD) },
                visible = if (isLogin) loginState.isPasswordVisible else registerState.isPasswordVisible,
                onToggleVisible = { if (isLogin) viewModel.toggleLoginPasswordVisibility() else viewModel.toggleRegisterPasswordVisibility() },
                imeAction = if (isLogin) ImeAction.Done else ImeAction.Next,
                keyboardActions = submitOnDone,
                modifier = Modifier.focusFor(AuthField.PASSWORD).testTag(if (isLogin) "login_password" else "register_password"),
                enabled = !uiState.isLoading
            )

            if (!isLogin) {
                Spacer(modifier = Modifier.height(16.dp))
                PickarooPasswordField(
                    value = registerState.confirmPassword,
                    onValueChange = { viewModel.onRegisterConfirmPasswordChange(it) },
                    label = stringResource(R.string.login_confirm_password),
                    error = uiState.fieldErrors[AuthField.CONFIRM],
                    onBlur = { viewModel.validateField(AuthField.CONFIRM) },
                    visible = registerState.isPasswordVisible,
                    onToggleVisible = { viewModel.toggleRegisterPasswordVisibility() },
                    imeAction = ImeAction.Done,
                    keyboardActions = submitOnDone,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.focusFor(AuthField.CONFIRM).testTag("register_confirm")
                )
            }

            if (isLogin) {
                LinkButton(
                    stringResource(R.string.login_forgot_password),
                    onForgotPassword,
                    Modifier.align(Alignment.End).testTag("login_forgot_password"),
                    enabled = !uiState.isLoading,
                )
            }

            uiState.error?.let { error ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = error.asString(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().testTag("auth_error")
                )
            }
            if (uiState.registrationSubmitted && uiState.error == null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    stringResource(R.string.register_verify_email),
                    color = MaterialTheme.colorScheme.positive,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().testTag("register_verify_email")
                )
            }
            uiState.resendNotice?.let { notice ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = notice.asString(),
                    color = MaterialTheme.colorScheme.positive,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().testTag("verification_resend_notice")
                )
            }
            val canResend = if (isLogin) uiState.emailNotVerified
                else uiState.registrationSubmitted && uiState.verificationEmail != null
            if (canResend) {
                LinkButton(
                    stringResource(R.string.register_verify_resend),
                    viewModel::resendVerification,
                    Modifier.align(Alignment.Start).testTag("resend_verification"),
                    enabled = !uiState.isLoading,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            PrimaryButton(
                text = stringResource(if (isLogin) R.string.login_submit else R.string.register_submit),
                onClick = { submit() },
                modifier = Modifier.fillMaxWidth().testTag("login_submit"),
                loading = uiState.isLoading,
            )

            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.login_connecting),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (isLogin && uiState.biometricEnabled && uiState.biometricAvailable && !uiState.biometricFallbackRequired) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = viewModel::beginBiometricSignIn,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("biometric_login"),
                    colors = pikarooOutlinedButtonColors(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.biometric_login_button))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Footer Link
            FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.Center) {
                Text(
                    text = if (isLogin) stringResource(R.string.login_footer_no_account) else stringResource(R.string.login_footer_has_account),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                LinkButton(
                    stringResource(if (isLogin) R.string.login_footer_register_link else R.string.login_footer_login_link),
                    { viewModel.toggleTab(!isLogin) },
                    Modifier.testTag("login_footer_link"),
                )
            }

            LinkButton(
                stringResource(R.string.login_browse_catalog),
                onBrowseCatalog,
                Modifier.testTag("browse_catalog"),
                color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
    }

    if (uiState.showBiometricOptIn) {
        ConfirmDialog(
            title = stringResource(R.string.biometric_opt_in_title),
            message = stringResource(R.string.biometric_opt_in_message),
            confirmLabel = stringResource(R.string.biometric_opt_in_action),
            onConfirm = viewModel::beginBiometricEnrollment,
            onDismiss = viewModel::skipBiometricEnrollment,
            dismissLabel = stringResource(R.string.biometric_opt_in_skip),
            destructive = false,
            confirmModifier = Modifier.testTag("biometric_opt_in_enable"),
            dismissModifier = Modifier.testTag("biometric_opt_in_skip"),
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@Composable
fun TabSelector(isLogin: Boolean, onTabSelected: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = PillShape
    ) {
        Row(modifier = Modifier.padding(4.dp).height(IntrinsicSize.Min).selectableGroup()) {
            TabItem(
                text = stringResource(R.string.login_submit),
                isSelected = isLogin,
                onClick = { onTabSelected(true) },
                modifier = Modifier.weight(1f),
                testTag = "login_tab_sign_in"
            )
            TabItem(
                text = stringResource(R.string.login_tab_register),
                isSelected = !isLogin,
                onClick = { onTabSelected(false) },
                modifier = Modifier.weight(1f),
                testTag = "login_tab_register"
            )
        }
    }
}

@Composable
fun TabItem(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier, testTag: String) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .testTag(testTag),
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = PillShape
    ) {
        Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}
