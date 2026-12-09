package com.example.pikaroo.ui.user.view

import com.example.pikaroo.ui.user.model.AccountField
import com.example.pikaroo.ui.theme.pikarooOutlinedButtonColors
import com.example.pikaroo.common.text.UiText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.BorderStroke
import com.example.pikaroo.common.ui.SkeletonGroup
import com.example.pikaroo.common.ui.SkeletonBox
import com.example.pikaroo.common.ui.SignOutDialog
import com.example.pikaroo.common.ui.PickarooTextField
import com.example.pikaroo.common.ui.PickarooPasswordField
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.EmptyState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import com.example.pikaroo.common.locale.AppLanguage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.view.ModeSwitchButtons
import com.example.pikaroo.ui.cart.view.CartIconButton
import com.example.pikaroo.ui.theme.PikarooTheme
import com.example.pikaroo.ui.user.viewmodel.UserViewModel
import com.example.pikaroo.ui.user.viewmodel.ShoppingListsViewModel
import com.example.pikaroo.ui.user.model.UserState
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.auth.model.UserDto
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.orders.model.OrderNotificationDto
import com.example.pikaroo.common.formatting.localizedDateTime
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import androidx.annotation.StringRes
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.ui.PickarooWordmark

object UserTestTags {
    const val LANGUAGE_ROW = "user_language"
    const val LANGUAGE_DIALOG = "language_dialog"
    const val BIOMETRIC_TOGGLE = "user_biometric_toggle"
    const val NOTIFICATIONS_SECTION = "user_order_notifications"
    const val NOTIFICATIONS_EMPTY = "user_order_notifications_empty"
    const val NOTIFICATIONS_UNREAD = "user_order_notification_unread"
    fun languageOption(language: AppLanguage) = "language_option_${language.name}"
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserView(
    onLogout: () -> Unit = {},
    otherModes: List<RoleMode> = emptyList(),
    onSwitchMode: (RoleMode) -> Unit = {},
    onOpenOrders: () -> Unit = {},
    onOpenAddresses: () -> Unit = {},
    onOpenNotification: (String, String) -> Unit = { _, _ -> },
    cartItemCount: Int = 0,
    onOpenCart: () -> Unit = {},
    cartStoreId: String? = null,
    cartStoreName: String? = null,
    onCartUpdated: () -> Unit = {},
    onBrowseProducts: () -> Unit = {},
    viewModel: UserViewModel = viewModel(factory = UserViewModel.Factory)
) {
    val shoppingListsViewModel: ShoppingListsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = ShoppingListsViewModel.Factory
    )
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val biometricPrompt = remember(activity, viewModel) {
        activity?.let { host ->
            BiometricPrompt(
                host,
                ContextCompat.getMainExecutor(host),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        viewModel.completeBiometricDisable(result.cryptoObject?.cipher)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        viewModel.cancelBiometricDisable()
                    }
                }
            )
        }
    }
    LaunchedEffect(viewModel.state.biometricDisablePromptRequestId) {
        if (!viewModel.state.biometricDisablePromptPending) return@LaunchedEffect
        val prompt = biometricPrompt
        val cipher = viewModel.prepareBiometricDisableCipher()
        if (prompt == null || cipher == null) {
            viewModel.cancelBiometricDisable()
            return@LaunchedEffect
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.user_biometric_disable_title))
            .setSubtitle(context.getString(R.string.user_biometric_disable_subtitle))
            .setNegativeButtonText(context.getString(R.string.common_cancel))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
    }
    LaunchedEffect(Unit) { viewModel.refreshLanguage() }
    LaunchedEffect(viewModel.state.passwordChanged) { if (viewModel.state.passwordChanged) onLogout() }
    LaunchedEffect(viewModel.state.requiresPasswordSignIn) {
        if (viewModel.state.requiresPasswordSignIn) onLogout()
    }
    UserContent(
        state = viewModel.state,
        onRetry = viewModel::refresh,
        onOpenLanguageDialog = viewModel::openLanguageDialog,
        onSelectLanguage = viewModel::selectLanguage,
        onDismissLanguageDialog = viewModel::dismissLanguageDialog,
        onOpenProfileDialog = viewModel::openProfileDialog,
        onDismissProfileDialog = viewModel::dismissProfileDialog,
        onSaveProfile = viewModel::saveProfile,
        onNameChange = viewModel::setNameInput,
        onOpenEmailDialog = viewModel::openEmailDialog,
        onDismissEmailDialog = viewModel::dismissEmailDialog,
        onEmailChange = viewModel::setEmailInput,
        onRequestEmailChange = viewModel::requestEmailChange,
        onOpenPasswordDialog = viewModel::openPasswordDialog,
        onDismissPasswordDialog = viewModel::dismissPasswordDialog,
        onCurrentPasswordChange = viewModel::setCurrentPassword,
        onNewPasswordChange = viewModel::setNewPassword,
        onUpdatePassword = viewModel::updatePassword,
        onDisableBiometric = viewModel::beginDisableBiometric,
        onLogout = onLogout,
        otherModes = otherModes,
        onSwitchMode = onSwitchMode,
        onOpenOrders = onOpenOrders,
        onOpenAddresses = onOpenAddresses,
        onOpenNotification = { notificationId, orderId ->
            viewModel.markNotificationRead(notificationId)
            onOpenNotification(notificationId, orderId)
        },
        onRefreshNotifications = viewModel::refreshNotifications,
        onLoadMoreNotifications = viewModel::loadMoreNotifications,
        cartItemCount = cartItemCount,
        onOpenCart = onOpenCart,
        cartStoreId = cartStoreId,
        cartStoreName = cartStoreName,
        onCartUpdated = onCartUpdated,
        onBrowseProducts = onBrowseProducts,
        onValidateField = viewModel::validateField,
        shoppingListsViewModel = shoppingListsViewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserContent(
    state: UserState,
    onRetry: () -> Unit = {},
    onOpenLanguageDialog: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onDismissLanguageDialog: () -> Unit = {},
    onOpenProfileDialog: () -> Unit = {}, onDismissProfileDialog: () -> Unit = {}, onSaveProfile: () -> Unit = {},
    onNameChange: (String) -> Unit = {},
    onOpenEmailDialog: () -> Unit = {}, onDismissEmailDialog: () -> Unit = {},
    onEmailChange: (String) -> Unit = {}, onRequestEmailChange: () -> Unit = {},
    onOpenPasswordDialog: () -> Unit = {}, onDismissPasswordDialog: () -> Unit = {},
    onCurrentPasswordChange: (String) -> Unit = {}, onNewPasswordChange: (String) -> Unit = {},
    onUpdatePassword: () -> Unit = {},
    onDisableBiometric: () -> Unit = {},
    onLogout: () -> Unit = {},
    otherModes: List<RoleMode> = emptyList(),
    onSwitchMode: (RoleMode) -> Unit = {},
    onOpenOrders: () -> Unit = {},
    onOpenAddresses: () -> Unit = {},
    onOpenNotification: (String, String) -> Unit = { _, _ -> },
    onRefreshNotifications: () -> Unit = {},
    onLoadMoreNotifications: () -> Unit = {},
    cartItemCount: Int = 0,
    onOpenCart: () -> Unit = {},
    cartStoreId: String? = null,
    cartStoreName: String? = null,
    onCartUpdated: () -> Unit = {},
    onBrowseProducts: () -> Unit = {},
    onValidateField: (AccountField) -> Unit = {},
    shoppingListsViewModel: ShoppingListsViewModel? = null,
) {
    val biometricLabel = stringResource(R.string.user_biometric_title)
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    if (confirmSignOut) {
        SignOutDialog(onConfirm = { confirmSignOut = false; onLogout() }, onDismiss = { confirmSignOut = false })
    }
    if (state.showLanguageDialog) {
        LanguageDialog(
            selected = state.language,
            onSelect = onSelectLanguage,
            onDismiss = onDismissLanguageDialog
        )
    }
    if (state.showProfileDialog) ProfileEditDialog(state, onNameChange, onValidateField, onSaveProfile, onDismissProfileDialog)
    if (state.showEmailDialog) EmailChangeDialog(state, onEmailChange, onValidateField, onRequestEmailChange, onDismissEmailDialog)
    if (state.showPasswordDialog) PasswordChangeDialog(state, onCurrentPasswordChange, onNewPasswordChange, onValidateField, onUpdatePassword, onDismissPasswordDialog)
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickarooWordmark()
                Spacer(modifier = Modifier.weight(1f))
                CartIconButton(itemCount = cartItemCount, onClick = onOpenCart)
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // Profile Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        modifier = Modifier.padding(16.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val profile = state.profile
                    if (profile != null) {
                        Text(profile.user.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("profile_name"))
                        Text(
                            profile.user.email,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("profile_email")
                        )
                        Text(
                            profile.roles.map { assignment ->
                                roleLabelRes(assignment.role)?.let { stringResource(it) } ?: assignment.role
                            }.distinct().joinToString(" · "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("profile_roles")
                        )
                    } else if (state.isLoading) {
                        SkeletonGroup(Modifier.testTag("profile_loading"), stringResource(R.string.user_profile_loading)) {
                            SkeletonBox(Modifier.fillMaxWidth(0.6f).height(20.dp))
                            SkeletonBox(Modifier.fillMaxWidth(0.8f).height(16.dp))
                        }
                    } else {
                        Text(stringResource(R.string.user_profile_placeholder), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            if (state.profileSaved) Text(stringResource(R.string.user_profile_saved), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("profile_saved"))
            if (state.emailChangeRequested) Text(stringResource(R.string.user_email_verification_pending), color = MaterialTheme.colorScheme.onSurface)
            state.error?.let {
                Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("profile_error"))
                LinkButton(stringResource(R.string.user_profile_retry), onRetry, Modifier.testTag("profile_retry"), enabled = !state.isLoading)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Cards
            ProfileActionCard(
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                title = stringResource(R.string.user_orders_title),
                subtitle = stringResource(R.string.user_orders_subtitle),
                onClick = onOpenOrders,
                modifier = Modifier.testTag("user_orders")
            )
            if (state.profile != null) {
                Spacer(modifier = Modifier.height(16.dp))
                OrderNotificationsSection(
                    state = state,
                    onOpenNotification = onOpenNotification,
                    onRetry = onRefreshNotifications,
                    onOpenOrders = onOpenOrders,
                    onLoadMore = onLoadMoreNotifications
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ProfileActionCard(
                icon = Icons.Outlined.Person,
                title = stringResource(R.string.user_edit_profile_title),
                subtitle = stringResource(R.string.user_edit_profile_subtitle),
                onClick = onOpenProfileDialog
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileActionCard(
                icon = Icons.Outlined.LocationOn,
                title = stringResource(R.string.address_book_title),
                subtitle = stringResource(R.string.address_book_description),
                onClick = onOpenAddresses,
                modifier = Modifier.testTag("user_saved_addresses")
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileActionCard(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.user_change_password_title),
                subtitle = stringResource(R.string.user_change_password_subtitle),
                onClick = onOpenPasswordDialog
            )
            if (state.biometricEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                PickarooCard(Modifier.fillMaxWidth().testTag(UserTestTags.BIOMETRIC_TOGGLE)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.user_biometric_title), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.user_biometric_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = state.biometricEnabled,
                            onCheckedChange = { enabled -> if (!enabled) onDisableBiometric() },
                            enabled = !state.isDisablingBiometric,
                            modifier = Modifier
                                .testTag("user_biometric_switch")
                                .semantics { contentDescription = biometricLabel }
                        )
                    }
                    if (state.isDisablingBiometric) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                state.biometricError?.let {
                    Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("user_biometric_error"))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            ProfileActionCard(
                icon = Icons.Outlined.Email,
                title = stringResource(R.string.user_change_email_title),
                subtitle = stringResource(R.string.user_change_email_subtitle),
                onClick = onOpenEmailDialog
            )

            Spacer(modifier = Modifier.height(8.dp))
            ProfileActionCard(
                icon = Icons.Outlined.Language,
                title = stringResource(R.string.user_language_title),
                subtitle = stringResource(state.language.labelRes()),
                onClick = onOpenLanguageDialog,
                modifier = Modifier.testTag(UserTestTags.LANGUAGE_ROW)
            )

            Spacer(modifier = Modifier.height(24.dp))

            shoppingListsViewModel?.let {
                ShoppingListsSection(
                    cartStoreId = cartStoreId,
                    cartStoreName = cartStoreName,
                    onCartUpdated = onCartUpdated,
                    onBrowseProducts = onBrowseProducts,
                    viewModel = it,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (otherModes.isNotEmpty()) {
                ModeSwitchButtons(modes = otherModes, onSwitch = onSwitchMode)
                Spacer(modifier = Modifier.height(8.dp))
            }

            OutlinedButton(
                onClick = { confirmSignOut = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = pikarooOutlinedButtonColors(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.common_logout))
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/** The role names shown under the profile; null for a role the app does not know (shown as sent). */
@StringRes
private fun roleLabelRes(role: String): Int? = when (role) {
    "customer" -> R.string.user_role_customer
    "owner" -> R.string.user_role_owner
    "staff" -> R.string.user_role_staff
    "driver" -> R.string.user_role_driver
    else -> null
}

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.user_language_system
    AppLanguage.SPANISH -> R.string.user_language_spanish
    AppLanguage.ENGLISH -> R.string.user_language_english
}

@Composable
private fun LanguageDialog(selected: AppLanguage, onSelect: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(UserTestTags.LANGUAGE_DIALOG),
        title = { Text(stringResource(R.string.user_language_title)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = language == selected, role = Role.RadioButton, onClick = { onSelect(language) })
                            .heightIn(min = 48.dp)
                            .testTag(UserTestTags.languageOption(language)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = language == selected,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(language.labelRes()))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            LinkButton(stringResource(R.string.common_cancel), onDismiss, color = MaterialTheme.colorScheme.onSurface)
        }
    )
}

@Composable
private fun ProfileEditDialog(state: UserState, onName: (String) -> Unit, onValidate: (AccountField) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val focus = rememberErrorFocus(state, listOf(AccountField.NAME))
    AccountDialog(stringResource(R.string.user_edit_profile_title), state.isSavingProfile, state.dialogError, onSave, onDismiss) {
        PickarooTextField(
            state.nameInput, onName,
            label = stringResource(R.string.user_profile_name),
            modifier = Modifier.focusRequester(focus.getValue(AccountField.NAME)),
            error = state.fieldErrors[AccountField.NAME],
            enabled = !state.isSavingProfile,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            onBlur = { onValidate(AccountField.NAME) },
        )
    }
}

@Composable
private fun EmailChangeDialog(state: UserState, onEmail: (String) -> Unit, onValidate: (AccountField) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val focus = rememberErrorFocus(state, listOf(AccountField.EMAIL))
    AccountDialog(stringResource(R.string.user_change_email_title), state.isSavingEmail, state.dialogError, onSave, onDismiss) {
        PickarooTextField(
            state.emailInput, onEmail,
            label = stringResource(R.string.user_change_email_new_label),
            modifier = Modifier.focusRequester(focus.getValue(AccountField.EMAIL)),
            error = state.fieldErrors[AccountField.EMAIL],
            enabled = !state.isSavingEmail,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            onBlur = { onValidate(AccountField.EMAIL) },
        )
    }
}

@Composable
private fun PasswordChangeDialog(state: UserState, onCurrent: (String) -> Unit, onNew: (String) -> Unit, onValidate: (AccountField) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val focus = rememberErrorFocus(state, listOf(AccountField.CURRENT_PASSWORD, AccountField.NEW_PASSWORD))
    AccountDialog(stringResource(R.string.user_change_password_title), state.isSavingPassword, state.dialogError, onSave, onDismiss) {
        PickarooPasswordField(
            state.currentPassword, onCurrent,
            label = stringResource(R.string.user_current_password),
            modifier = Modifier.focusRequester(focus.getValue(AccountField.CURRENT_PASSWORD)),
            error = state.fieldErrors[AccountField.CURRENT_PASSWORD],
            enabled = !state.isSavingPassword,
        )
        PickarooPasswordField(
            state.newPassword, onNew,
            label = stringResource(R.string.user_new_password),
            modifier = Modifier.focusRequester(focus.getValue(AccountField.NEW_PASSWORD)),
            error = state.fieldErrors[AccountField.NEW_PASSWORD],
            hint = stringResource(R.string.user_new_password_hint),
            enabled = !state.isSavingPassword,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            onBlur = { onValidate(AccountField.NEW_PASSWORD) },
        )
    }
}

/** One requester per field; a save stopped by an error moves the focus to the first wrong field. */
@Composable
private fun rememberErrorFocus(state: UserState, fields: List<AccountField>): Map<AccountField, FocusRequester> {
    val requesters = remember { fields.associateWith { FocusRequester() } }
    val blockedBefore = remember { state.blockedSaves }
    LaunchedEffect(state.blockedSaves) {
        if (state.blockedSaves != blockedBefore) fields.firstOrNull { it in state.fieldErrors }?.let { requesters.getValue(it).requestFocus() }
    }
    return requesters
}

@Composable
private fun AccountDialog(
    title: String,
    isSaving: Boolean,
    error: UiText?,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields()
                error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("profile_edit_error")) }
            }
        },
        confirmButton = { LinkButton(stringResource(if (isSaving) R.string.user_profile_saving else R.string.common_save), onSave, loading = isSaving) },
        dismissButton = { LinkButton(stringResource(R.string.common_cancel), onDismiss, enabled = !isSaving, color = MaterialTheme.colorScheme.onSurface) }
    )
}

@Composable
fun ProfileActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PickarooCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(text = subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OrderNotificationsSection(
    state: UserState,
    onOpenNotification: (String, String) -> Unit,
    onRetry: () -> Unit,
    onOpenOrders: () -> Unit,
    onLoadMore: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag(UserTestTags.NOTIFICATIONS_SECTION),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.user_notifications_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.orderNotificationsLoading && state.orderNotifications.isEmpty()) {
            ListSkeleton(Modifier.testTag("user_notifications_loading"), rows = 2)
        } else if (state.orderNotificationsError != null && state.orderNotifications.isEmpty()) {
            Text(state.orderNotificationsError.asString(), color = MaterialTheme.colorScheme.error)
            LinkButton(stringResource(R.string.user_profile_retry), onRetry)
        } else if (state.orderNotifications.isEmpty()) {
            PickarooCard(Modifier.fillMaxWidth().testTag(UserTestTags.NOTIFICATIONS_EMPTY)) {
                EmptyState(
                    title = stringResource(R.string.user_notifications_empty_title),
                    message = stringResource(R.string.user_notifications_empty_body),
                    icon = Icons.Outlined.Notifications,
                    actionLabel = stringResource(R.string.user_notifications_empty_action),
                    onAction = onOpenOrders,
                    primaryAction = false,
                )
            }
        } else {
            state.orderNotifications.forEach { notification ->
                val unread = notification.id !in state.readOrderNotificationIds
                PickarooCard(
                    modifier = Modifier.fillMaxWidth().testTag(if (unread) UserTestTags.NOTIFICATIONS_UNREAD else "user_order_notification_read"),
                    onClick = { onOpenNotification(notification.id, notification.orderId) },
                    border = BorderStroke(
                        1.dp,
                        if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (unread) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(notificationStatusLabel(notification), fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium)
                            Text(
                                stringResource(R.string.user_notification_order, notification.orderNumber),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            notification.storeName?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                            Text(
                                formatNotificationTime(notification.occurredAt),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (state.orderNotificationsError != null) {
                Text(state.orderNotificationsError.asString(), color = MaterialTheme.colorScheme.error)
                LinkButton(stringResource(R.string.user_profile_retry), onRetry)
            }
            if (state.orderNotificationsNextCursor != null) {
                LinkButton(stringResource(R.string.user_notifications_load_more), onLoadMore, loading = state.orderNotificationsLoadingMore)
            }
        }
    }
}

@Composable
private fun notificationStatusLabel(notification: OrderNotificationDto): String {
    val label = when (notification.status) {
        "CONFIRMED" -> R.string.order_status_accepted
        "PREPARING" -> R.string.order_status_preparing
        "READY" -> if (notification.mode == "PICKUP") R.string.order_status_ready_pickup else R.string.order_status_ready_delivery
        "IN_DELIVERY" -> R.string.order_status_out_for_delivery
        "DELIVERED" -> if (notification.mode == "PICKUP") R.string.order_status_picked_up else R.string.order_status_delivered
        "CANCELLED" -> R.string.order_status_cancelled
        else -> R.string.user_notifications_title
    }
    return stringResource(label)
}

@Composable
private fun formatNotificationTime(value: String): String = localizedDateTime(value) ?: value

@Preview(showBackground = true)
@Composable
fun UserViewPreview() {
    PikarooTheme {
        UserContent(UserState(profile = MeResponse(
            UserDto("preview", "Cliente Demo", "cliente@pickaroo.test"),
            listOf(RoleAssignment("customer")), emptyList()
        )))
    }
}
