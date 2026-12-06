package com.example.pikaroo.ui.user.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pikaroo.R
import com.example.pikaroo.ui.theme.PikarooOrange
import com.example.pikaroo.ui.user.model.SavedShoppingList
import com.example.pikaroo.ui.user.viewmodel.ShoppingListsViewModel

@Composable
fun ShoppingListsSection(
    cartStoreId: String?,
    cartStoreName: String?,
    onCartUpdated: () -> Unit,
    viewModel: ShoppingListsViewModel,
) {
    val state = viewModel.state
    var chooseForList by remember { mutableStateOf<SavedShoppingList?>(null) }
    val activeStores = remember(state.lists) { state.lists.associate { it.id to storeOptions(it) } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = PikarooOrange)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.user_lists_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        Text(stringResource(R.string.user_lists_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (state.isLoading && state.lists.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                CircularProgressIndicator(modifier = Modifier.testTag("shopping_lists_loading"))
                Text(stringResource(R.string.user_lists_loading))
            }
        } else if (state.errorRes == R.string.user_lists_error_load && state.lists.isEmpty()) {
            Text(stringResource(state.errorRes), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("shopping_lists_error"))
            TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.user_lists_retry)) }
        } else if (state.lists.isEmpty()) {
            Text(stringResource(R.string.user_lists_empty), modifier = Modifier.testTag("shopping_lists_empty"))
        } else {
            state.lists.forEach { list ->
                val options = activeStores[list.id].orEmpty().let { values ->
                    if (cartStoreId == null) values else values.filter { it.first == cartStoreId }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("shopping_list_${list.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(list.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(pluralStringResource(R.plurals.user_list_products_count, list.items.size, list.items.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (list.items.isEmpty()) {
                            Text(stringResource(R.string.user_list_empty_items), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            list.items.forEach { item ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.name, modifier = Modifier.weight(1f))
                                    Text("× ${item.quantity}", fontWeight = FontWeight.Medium)
                                }
                                if (item.storeName != null) Text(item.storeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (cartStoreId != null && options.isEmpty()) {
                                Text(stringResource(R.string.user_list_error_cart_store, cartStoreName.orEmpty()), color = MaterialTheme.colorScheme.error)
                            } else if (options.size == 1 && list.items.count { it.storeId != options.single().first } > 0) {
                                Text(stringResource(R.string.user_list_add_store_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = {
                                    if (options.size == 1) viewModel.addToCart(list.id, options.single().first, onCartUpdated)
                                    else chooseForList = list
                                },
                                enabled = state.addingListId == null && options.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("shopping_list_add_all_${list.id}"),
                            ) {
                                if (state.addingListId == list.id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.user_list_add_all))
                                }
                            }
                        }
                    }
                }
            }
        }
        state.noticeRes?.let { Text(stringResource(it), color = PikarooOrange, modifier = Modifier.testTag("shopping_lists_notice")) }
        state.errorRes?.takeUnless { it == R.string.user_lists_error_load }?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("shopping_lists_error"))
        }
    }

    chooseForList?.let { list ->
        val options = activeStores[list.id].orEmpty().let { values ->
            if (cartStoreId == null) values else values.filter { it.first == cartStoreId }
        }
        AlertDialog(
            onDismissRequest = { chooseForList = null },
            title = { Text(stringResource(R.string.user_list_choose_store)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (storeId, storeName) ->
                        TextButton(onClick = {
                            chooseForList = null
                            viewModel.addToCart(list.id, storeId, onCartUpdated)
                        }, modifier = Modifier.fillMaxWidth()) { Text(storeName) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooseForList = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

private fun storeOptions(list: SavedShoppingList): List<Pair<String, String>> = list.items
    .filter { it.storeIsActive && !it.storeId.isNullOrBlank() }
    .distinctBy { it.storeId }
    .map { it.storeId!! to (it.storeName ?: it.storeId) }

