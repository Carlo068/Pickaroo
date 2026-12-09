package com.example.pikaroo.common.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.pikaroo.R
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.pikarooTextFieldColors

/** Product search. Once there is text, the magnifier makes room for a button that clears it. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val icon: @Composable () -> Unit = { Icon(Icons.Outlined.Search, contentDescription = null) }
    val clear: @Composable () -> Unit = {
        IconButton(onClick = { onValueChange("") }) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.common_clear_search))
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(stringResource(R.string.home_search_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = icon.takeIf { value.isEmpty() },
        trailingIcon = clear.takeIf { value.isNotEmpty() },
        singleLine = true,
        shape = PillShape,
        colors = pikarooTextFieldColors(),
    )
}
