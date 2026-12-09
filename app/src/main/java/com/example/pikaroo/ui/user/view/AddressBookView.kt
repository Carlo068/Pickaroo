package com.example.pikaroo.ui.user.view

import com.example.pikaroo.ui.user.model.AddressField
import com.example.pikaroo.common.text.UiText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.annotation.StringRes
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooTextField
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ConfirmDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.ui.user.model.AddressBookState
import com.example.pikaroo.ui.user.model.SavedAddress
import com.example.pikaroo.ui.user.viewmodel.AddressBookViewModel

@Composable
fun AddressBookView(onBack: () -> Unit, viewModel: AddressBookViewModel = viewModel(factory = AddressBookViewModel.Factory)) {
    AddressBookContent(
        state = viewModel.state,
        onBack = onBack,
        onRetry = viewModel::refresh,
        onCreate = viewModel::create,
        onEdit = viewModel::edit,
        onSetDefault = viewModel::setDefault,
        onDelete = viewModel::confirmDelete,
        onDismissEditor = viewModel::dismissEditor,
        onSave = viewModel::save,
        onLabel = viewModel::setLabel,
        onStreet = viewModel::setStreet,
        onCity = viewModel::setCity,
        onState = viewModel::setState,
        onZipCode = viewModel::setZipCode,
        onMakeDefault = viewModel::setMakeDefault,
        onDismissDelete = viewModel::dismissDelete,
        onConfirmDelete = viewModel::deleteConfirmed,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddressBookContent(
    state: AddressBookState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onCreate: () -> Unit = {},
    onEdit: (SavedAddress) -> Unit = {},
    onSetDefault: (SavedAddress) -> Unit = {},
    onDelete: (SavedAddress) -> Unit = {},
    onDismissEditor: () -> Unit = {},
    onSave: () -> Unit = {},
    onLabel: (String) -> Unit = {},
    onStreet: (String) -> Unit = {},
    onCity: (String) -> Unit = {},
    onState: (String) -> Unit = {},
    onZipCode: (String) -> Unit = {},
    onMakeDefault: (Boolean) -> Unit = {},
    onDismissDelete: () -> Unit = {},
    onConfirmDelete: () -> Unit = {},
) {
    if (state.showEditor) {
        val focus = remember { AddressField.entries.associateWith { FocusRequester() } }
        val blockedBefore = remember { state.blockedSaves }
        LaunchedEffect(state.blockedSaves) {
            if (state.blockedSaves != blockedBefore) AddressField.entries.firstOrNull { it in state.missingFields }?.let { focus.getValue(it).requestFocus() }
        }
        AlertDialog(
            onDismissRequest = onDismissEditor,
            title = { Text(stringResource(if (state.editing == null) R.string.address_add_title else R.string.address_edit_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddressTextField(state.label, onLabel, R.string.address_label, state, Modifier.focusRequester(focus.getValue(AddressField.LABEL)), AddressField.LABEL)
                    AddressTextField(state.street, onStreet, R.string.address_street, state, Modifier.focusRequester(focus.getValue(AddressField.STREET)), AddressField.STREET)
                    AddressTextField(state.city, onCity, R.string.address_city, state, Modifier.focusRequester(focus.getValue(AddressField.CITY)), AddressField.CITY)
                    AddressTextField(state.state, onState, R.string.address_state, state)
                    PickarooTextField(
                        state.zipCode, onZipCode,
                        label = stringResource(R.string.address_zip),
                        enabled = !state.isSaving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSave() }),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(state.makeDefault, enabled = !state.isSaving, role = Role.Checkbox, onValueChange = onMakeDefault),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(state.makeDefault, onCheckedChange = null, enabled = !state.isSaving)
                        Text(stringResource(R.string.address_make_default))
                    }
                    state.errorRes?.takeUnless { it == R.string.address_error_required }?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { LinkButton(stringResource(if (state.isSaving) R.string.user_profile_saving else R.string.common_save), onSave, loading = state.isSaving) },
            dismissButton = { LinkButton(stringResource(R.string.common_cancel), onDismissEditor, enabled = !state.isSaving, color = MaterialTheme.colorScheme.onSurface) },
        )
    }
    state.deleteTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.address_delete_title, target.label),
            message = stringResource(R.string.address_delete_message),
            confirmLabel = stringResource(R.string.address_delete),
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.address_book_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
            actions = { IconButton(onClick = onCreate, enabled = state.addresses.size < 25) { Icon(Icons.Outlined.AddLocationAlt, contentDescription = stringResource(R.string.address_add_title)) } },
        )
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.address_book_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.isLoading && state.addresses.isEmpty()) {
                ListSkeleton(Modifier.testTag("address_book_loading"))
            } else if (state.errorRes == R.string.address_error_load && state.addresses.isEmpty()) {
                ErrorState(UiText.Res(R.string.address_error_load), onRetry)
            } else if (state.addresses.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.address_empty_title),
                    message = stringResource(R.string.address_empty_body),
                    modifier = Modifier.testTag("address_book_empty"),
                    icon = Icons.Outlined.LocationOn,
                    actionLabel = stringResource(R.string.address_add_title),
                    onAction = onCreate,
                )
            } else {
                state.addresses.forEach { address ->
                    PickarooCard(Modifier.fillMaxWidth().testTag("saved_address_${address.id}")) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(address.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                if (address.isDefault) Text(stringResource(R.string.address_default_badge), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(address.displayAddress, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinkButton(stringResource(R.string.address_edit), { onEdit(address) })
                                if (!address.isDefault) LinkButton(stringResource(R.string.address_make_default_short), { onSetDefault(address) }, enabled = !state.isSaving)
                                LinkButton(stringResource(R.string.address_delete), { onDelete(address) }, enabled = !state.isSaving, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                if (state.addresses.size < 25) PrimaryButton(stringResource(R.string.address_add_title), onCreate, Modifier.fillMaxWidth())
            }
            state.noticeRes?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("address_book_notice")) }
            if (!state.showEditor && state.errorRes != null && state.errorRes != R.string.address_error_load) Text(stringResource(state.errorRes), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("address_book_error"))
            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun AddressTextField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes label: Int,
    state: AddressBookState,
    modifier: Modifier = Modifier,
    field: AddressField? = null,
) {
    PickarooTextField(
        value, onChange,
        label = stringResource(label),
        modifier = modifier,
        error = field?.takeIf { it in state.missingFields }?.let {
            UiText.Res(
                when (it) {
                    AddressField.LABEL -> R.string.address_error_label
                    AddressField.STREET -> R.string.address_error_street
                    AddressField.CITY -> R.string.address_error_city
                }
            )
        },
        enabled = !state.isSaving,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    )
}
