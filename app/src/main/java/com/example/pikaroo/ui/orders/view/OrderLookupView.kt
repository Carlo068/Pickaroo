package com.example.pikaroo.ui.orders.view

import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import com.example.pikaroo.common.ui.SecondaryButton
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooTextField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.orders.viewmodel.OrderLookupUiState
import com.example.pikaroo.ui.orders.viewmodel.OrderLookupViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString

@Composable
fun OrderLookupView(onBack: () -> Unit, onFound: (String) -> Unit) {
    val model: OrderLookupViewModel = viewModel(factory = OrderLookupViewModel.Factory)
    val state by model.state.collectAsState()
    val scanPrompt = stringResource(R.string.lookup_scan_prompt)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents
        if (raw == null) model.scanCancelled() else model.scanned(raw) { onFound(it.id) }
    }
    OrderLookupContent(state, model::updateInput,
        onLookup = { model.lookup { onFound(it.id) } },
        onScan = {
            scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(scanPrompt).setBeepEnabled(false).setOrientationLocked(false))
        },
        onBack = onBack)
}

@Composable
fun OrderLookupContent(
    state: OrderLookupUiState,
    onInput: (String) -> Unit,
    onLookup: () -> Unit,
    onScan: () -> Unit,
    onBack: () -> Unit
) {
    val inputFocus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.common_return)) }
            Text(stringResource(R.string.lookup_title), style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(R.string.lookup_instructions))
        SecondaryButton(stringResource(R.string.lookup_scan), onScan, Modifier.fillMaxWidth(), enabled = !state.isLoading)
        state.notice?.let { Text(it.asString()) }
        PickarooTextField(
            value = state.input, onValueChange = onInput, enabled = !state.isLoading,
            label = stringResource(R.string.order_id_label),
            error = state.error,
            supportModifier = Modifier.testTag("order_lookup_error"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onLookup() }),
            modifier = Modifier.focusRequester(inputFocus).testTag("order_lookup_id")
        )
        PrimaryButton(
            stringResource(if (state.isLoading) R.string.lookup_searching else R.string.lookup_search),
            {
                onLookup()
                if (state.input.isBlank()) inputFocus.requestFocus()
            },
            Modifier.fillMaxWidth().testTag("order_lookup_search"),
            loading = state.isLoading,
        )
    }
}
