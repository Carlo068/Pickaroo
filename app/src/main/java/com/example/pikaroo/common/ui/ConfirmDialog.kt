package com.example.pikaroo.common.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.ui.theme.link

/** Asks before an action. [destructive] ones show their verb in the error colour; the safe choice is always there. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = stringResource(R.string.common_cancel),
    destructive: Boolean = true,
    confirmModifier: Modifier = Modifier,
    dismissModifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            LinkButton(
                confirmLabel,
                onConfirm,
                confirmModifier,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.link,
            )
        },
        dismissButton = { LinkButton(dismissLabel, onDismiss, dismissModifier, color = MaterialTheme.colorScheme.onSurface) },
    )
}

/** Signing out ends the session on the server too, so every entry point asks first. */
@Composable
fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.sign_out_confirm_title),
        message = stringResource(R.string.sign_out_confirm_message),
        confirmLabel = stringResource(R.string.common_logout),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        dismissLabel = stringResource(R.string.sign_out_stay),
        confirmModifier = Modifier.testTag(SIGN_OUT_CONFIRM_TAG),
    )
}

const val SIGN_OUT_CONFIRM_TAG = "sign_out_confirm"
