package com.example.pikaroo.ui.products.view

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.pikaroo.R
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import androidx.compose.ui.res.stringResource

@Composable
fun CatalogStoreSelector(stores: List<CatalogStoreDto>, selectedStoreId: String?, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = stores.firstOrNull { it.id == selectedStoreId }?.name ?: stringResource(R.string.home_store_choose)

    if (stores.size > 1) {
        Box {
            TextButton(onClick = { expanded = true }) {
                Text("${stringResource(R.string.home_store_label)}: $selectedName")
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                stores.forEach { store ->
                    DropdownMenuItem(text = { Text(store.name) }, onClick = { expanded = false; onSelect(store.id) })
                }
            }
        }
    }
}
