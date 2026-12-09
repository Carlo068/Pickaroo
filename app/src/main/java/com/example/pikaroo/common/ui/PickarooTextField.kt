package com.example.pikaroo.common.ui

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.ui.theme.pikarooTextFieldColors

/**
 * Form field: the label stays visible, and [error] (or else [hint]) shows underneath.
 * [onBlur] runs when the focus leaves the field, which is when forms validate it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickarooTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: UiText? = null,
    hint: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportModifier: Modifier = Modifier,
    onBlur: () -> Unit = {},
) {
    // Keeps the field above the keyboard when it gains focus.
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var wasFocused by remember { mutableStateOf(false) }
    val errorText = error?.asString()
    val support = errorText ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .onFocusChanged {
                if (it.isFocused && !wasFocused) scope.launch { bringIntoView.bringIntoView() }
                if (wasFocused && !it.isFocused) onBlur()
                wasFocused = it.isFocused
            }
            .semantics { if (errorText != null) error(errorText) },
        enabled = enabled,
        label = { Text(label) },
        supportingText = support?.let { { Text(it, supportModifier) } },
        isError = errorText != null,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        shape = MaterialTheme.shapes.small,
        colors = pikarooTextFieldColors(),
    )
}

/**
 * A [PickarooTextField] for passwords, with a button to show what was typed. Screens that hold the
 * visibility themselves pass [visible] and [onToggleVisible].
 */
@Composable
fun PickarooPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: UiText? = null,
    hint: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visible: Boolean? = null,
    onToggleVisible: (() -> Unit)? = null,
    onBlur: () -> Unit = {},
) {
    var ownVisible by remember { mutableStateOf(false) }
    val isVisible = visible ?: ownVisible
    PickarooTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        error = error,
        hint = hint,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = keyboardActions,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisible ?: { ownVisible = !ownVisible }) {
                Icon(
                    if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(if (isVisible) R.string.password_hide else R.string.password_show),
                )
            }
        },
        onBlur = onBlur,
    )
}
