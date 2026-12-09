package com.example.pikaroo.ui.auth.view

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.fragment.app.FragmentActivity
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.auth.viewmodel.LoginViewModel
import com.example.pikaroo.ui.theme.*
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
    // The black header is drawn behind the status bar.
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
                .height(220.dp)
                .background(MaterialTheme.colorScheme.primary)
        ) {
            // Background circles decorative
            Surface(
                modifier = Modifier
                    .size(180.dp)
                    .offset(x = 280.dp, y = (-60).dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.08f),
                shape = PillShape
            ) {}

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                PickarooWordmarkWhite(modifier = Modifier.width(144.dp).height(36.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (isLogin) stringResource(R.string.login_welcome) else stringResource(R.string.login_title_register),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = if (isLogin) stringResource(R.string.login_subtitle) else stringResource(R.string.login_subtitle_register),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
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
                LoginTextField(
                    value = registerState.name,
                    onValueChange = { viewModel.onRegisterNameChange(it) },
                    label = stringResource(R.string.login_full_name),
                    placeholder = stringResource(R.string.login_full_name_placeholder),
                    icon = Icons.Default.Person,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.testTag("register_name")
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            LoginTextField(
                value = if (isLogin) loginState.email else registerState.email,
                onValueChange = { if (isLogin) viewModel.onLoginEmailChange(it) else viewModel.onRegisterEmailChange(it) },
                label = stringResource(R.string.register_email),
                placeholder = stringResource(R.string.login_email_placeholder),
                icon = Icons.Default.Email,
                keyboardType = KeyboardType.Email,
                modifier = Modifier.testTag(if (isLogin) "login_email" else "register_email"),
                enabled = !uiState.isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            LoginTextField(
                value = if (isLogin) loginState.password else registerState.password,
                onValueChange = { if (isLogin) viewModel.onLoginPasswordChange(it) else viewModel.onRegisterPasswordChange(it) },
                label = stringResource(R.string.login_password),
                placeholder = ".........",
                icon = Icons.Default.Lock,
                isPassword = true,
                isPasswordVisible = if (isLogin) loginState.isPasswordVisible else registerState.isPasswordVisible,
                onPasswordToggle = { if (isLogin) viewModel.toggleLoginPasswordVisibility() else viewModel.toggleRegisterPasswordVisibility() },
                modifier = Modifier.testTag(if (isLogin) "login_password" else "register_password"),
                enabled = !uiState.isLoading
            )
            if (!isLogin) {
                Text(
                    stringResource(R.string.register_password_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("register_password_hint")
                )
            }

            if (!isLogin) {
                Spacer(modifier = Modifier.height(16.dp))
                LoginTextField(
                    value = registerState.confirmPassword,
                    onValueChange = { viewModel.onRegisterConfirmPasswordChange(it) },
                    label = stringResource(R.string.login_confirm_password),
                    placeholder = ".........",
                    icon = Icons.Default.Lock,
                    isPassword = true,
                    isPasswordVisible = registerState.isPasswordVisible,
                    onPasswordToggle = { viewModel.toggleRegisterPasswordVisibility() },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.testTag("register_confirm")
                )
            }

            if (isLogin) {
                TextButton(
                    onClick = onForgotPassword,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp).testTag("login_forgot_password")
                ) { Text(stringResource(R.string.login_forgot_password), color = MaterialTheme.colorScheme.onSurface) }
            }

            if (uiState.error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.error!!.asString(),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().testTag("auth_error")
                )
            }
            if (uiState.registrationSubmitted && uiState.error == null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    stringResource(R.string.register_verify_email),
                    color = PikarooSuccess,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().testTag("register_verify_email")
                )
            }
            uiState.resendNotice?.let { notice ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = notice.asString(),
                    color = PikarooSuccess,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().testTag("verification_resend_notice")
                )
            }
            val canResend = if (isLogin) uiState.emailNotVerified
                else uiState.registrationSubmitted && uiState.verificationEmail != null
            if (canResend) {
                TextButton(
                    onClick = viewModel::resendVerification,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.align(Alignment.Start).testTag("resend_verification")
                ) { Text(stringResource(R.string.register_verify_resend), color = MaterialTheme.colorScheme.onSurface) }
            }

            if (isLogin && uiState.biometricEnabled && uiState.biometricAvailable && !uiState.biometricFallbackRequired) {
                OutlinedButton(
                    onClick = viewModel::beginBiometricSignIn,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("biometric_login"),
                    shape = PillShape
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.biometric_login_button))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Action Button
            Button(
                onClick = { if (isLogin) viewModel.login() else viewModel.register() },
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("login_submit"),
                colors = ButtonDefaults.buttonColors(),
                shape = PillShape
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isLogin) stringResource(R.string.login_submit) else stringResource(R.string.register_submit),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null
                        )
                    }
                }
            }

            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.login_connecting),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Footer Link
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isLogin) stringResource(R.string.login_footer_no_account) else stringResource(R.string.login_footer_has_account),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = if (isLogin) stringResource(R.string.login_footer_register_link) else stringResource(R.string.login_footer_login_link),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { viewModel.toggleTab(!isLogin) }.testTag("login_footer_link")
                )
            }

            TextButton(onClick = onBrowseCatalog, modifier = Modifier.testTag("browse_catalog")) {
                Text(text = stringResource(R.string.login_browse_catalog), color = MaterialTheme.colorScheme.onSurface)
            }
          }
        }
    }

    if (uiState.showBiometricOptIn) {
        AlertDialog(
            onDismissRequest = viewModel::skipBiometricEnrollment,
            title = { Text(stringResource(R.string.biometric_opt_in_title)) },
            text = { Text(stringResource(R.string.biometric_opt_in_message)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::beginBiometricEnrollment,
                    modifier = Modifier.testTag("biometric_opt_in_enable")
                ) {
                    Text(stringResource(R.string.biometric_opt_in_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::skipBiometricEnrollment,
                    modifier = Modifier.testTag("biometric_opt_in_skip")
                ) {
                    Text(stringResource(R.string.biometric_opt_in_skip))
                }
            }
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
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = PillShape
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .fillMaxSize()
        ) {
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
            .clickable { onClick() }
            .testTag(testTag),
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = PillShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    isPasswordVisible: Boolean = false,
    onPasswordToggle: () -> Unit = {},
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Scrolls the field above the keyboard when it gains focus (the root column also has imePadding).
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxWidth().bringIntoViewRequester(bringIntoView)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth().onFocusEvent { focus ->
                if (focus.isFocused) scope.launch { bringIntoView.bringIntoView() }
            },
            enabled = enabled,
            placeholder = { Text(text = placeholder, color = Muted) },
            leadingIcon = { Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = {
                if (isPassword) {
                    IconButton(onClick = onPasswordToggle) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = stringResource(if (isPasswordVisible) R.string.password_hide else R.string.password_show),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            visualTransformation = if (isPassword && !isPasswordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent
            ),
            singleLine = true
        )
    }
}
