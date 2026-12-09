package com.example.pikaroo.ui.products.view

import com.example.pikaroo.ui.theme.pikarooTextButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.pikaroo.R
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

object CatalogStoreSelectorTestTags {
    const val HOME_PICKER = "home_shop_picker"
    fun option(id: String) = "home_shop_option_$id"
}

@Composable
fun CatalogStoreSelector(
    stores: List<CatalogStoreDto>,
    selectedStoreId: String?,
    onSelect: (String) -> Unit,
    alwaysVisible: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = stores.firstOrNull { it.id == selectedStoreId }?.name ?: stringResource(R.string.home_store_choose)

    if (stores.size > 1 || (alwaysVisible && stores.isNotEmpty())) {
        Box {
            TextButton(onClick = { expanded = true }, colors = pikarooTextButtonColors(MaterialTheme.colorScheme.onSurface), contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp), modifier = Modifier.heightIn(min = 48.dp).testTag(CatalogStoreSelectorTestTags.HOME_PICKER)) {
                Text("${stringResource(R.string.home_store_label)}: $selectedName")
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                stores.forEach { store ->
                    DropdownMenuItem(
                        modifier = Modifier.testTag(CatalogStoreSelectorTestTags.option(store.id)),
                        text = { Text(store.name) },
                        onClick = { expanded = false; onSelect(store.id) },
                    )
                }
            }
        }
    }
}
