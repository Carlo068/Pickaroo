package com.example.pikaroo.ui.user.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

@OptIn(ExperimentalMaterial3Api::class)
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
        AlertDialog(
            onDismissRequest = onDismissEditor,
            title = { Text(stringResource(if (state.editing == null) R.string.address_add_title else R.string.address_edit_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(state.label, onLabel, label = { Text(stringResource(R.string.address_label)) }, singleLine = true, enabled = !state.isSaving)
                    OutlinedTextField(state.street, onStreet, label = { Text(stringResource(R.string.address_street)) }, singleLine = true, enabled = !state.isSaving)
                    OutlinedTextField(state.city, onCity, label = { Text(stringResource(R.string.address_city)) }, singleLine = true, enabled = !state.isSaving)
                    OutlinedTextField(state.state, onState, label = { Text(stringResource(R.string.address_state)) }, singleLine = true, enabled = !state.isSaving)
                    OutlinedTextField(state.zipCode, onZipCode, label = { Text(stringResource(R.string.address_zip)) }, singleLine = true, enabled = !state.isSaving)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(state.makeDefault, onMakeDefault, enabled = !state.isSaving)
                        Text(stringResource(R.string.address_make_default))
                    }
                    state.errorRes?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = onSave, enabled = !state.isSaving) { Text(stringResource(if (state.isSaving) R.string.user_profile_saving else R.string.common_save)) } },
            dismissButton = { TextButton(onClick = onDismissEditor, enabled = !state.isSaving) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    state.deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.address_delete_title)) },
            text = { Text(stringResource(R.string.address_delete_message, target.label)) },
            confirmButton = { TextButton(onClick = onConfirmDelete, enabled = !state.isSaving) { Text(stringResource(R.string.address_delete)) } },
            dismissButton = { TextButton(onClick = onDismissDelete) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.address_book_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
            actions = { IconButton(onClick = onCreate, enabled = state.addresses.size < 25) { Icon(Icons.Default.AddLocationAlt, contentDescription = stringResource(R.string.address_add_title)) } },
        )
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.address_book_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.isLoading && state.addresses.isEmpty()) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).testTag("address_book_loading"))
            } else if (state.errorRes == R.string.address_error_load && state.addresses.isEmpty()) {
                Text(stringResource(R.string.address_error_load), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
            } else if (state.addresses.isEmpty()) {
                Card(Modifier.fillMaxWidth().testTag("address_book_empty"), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Home, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
                        Text(stringResource(R.string.address_empty_title), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.address_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.address_add_title)) }
            } else {
                state.addresses.forEach { address ->
                    Card(Modifier.fillMaxWidth().testTag("saved_address_${address.id}"), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(address.label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (address.isDefault) Text(stringResource(R.string.address_default_badge), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                            }
                            Text(address.displayAddress, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onEdit(address) }) { Text(stringResource(R.string.address_edit)) }
                                if (!address.isDefault) TextButton(onClick = { onSetDefault(address) }, enabled = !state.isSaving) { Text(stringResource(R.string.address_make_default_short)) }
                                TextButton(onClick = { onDelete(address) }, enabled = !state.isSaving) { Text(stringResource(R.string.address_delete), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
                if (state.addresses.size < 25) Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.address_add_title)) }
            }
            state.noticeRes?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("address_book_notice")) }
            if (state.errorRes != null && state.errorRes != R.string.address_error_load) Text(stringResource(state.errorRes), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("address_book_error"))
            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }
}
