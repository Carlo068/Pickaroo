package com.example.pikaroo.ui.offers.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.view.ProductCard
import com.example.pikaroo.ui.offers.viewmodel.OffersViewModel
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.ui.theme.PikarooOrange

@Composable
fun OffersView(
    productsViewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory),
    offersViewModel: OffersViewModel = viewModel(factory = OffersViewModel.Factory),
    onAddToCart: (Product) -> Unit = {},
    onToggleFavorite: (Product) -> Unit = {},
    onOpenProduct: (String) -> Unit = {},
) {
    val state = productsViewModel.state
    val offersState = offersViewModel.state
    LaunchedEffect(state.selectedStoreId, state.catalogGroups, state.isLoading) {
        offersViewModel.load(state.selectedStoreId, state.catalogGroups, state.isLoading)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp)) {
        Text(
            text = stringResource(R.string.offers_title),
            style = MaterialTheme.typography.headlineMedium
        )

        if (offersState.groups.isNotEmpty()) {
            Text(
                text = stringResource(R.string.offers_groups_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all-offers") {
                    FilterChip(
                        selected = offersState.selectedGroupId == null,
                        onClick = { offersViewModel.selectGroup(null) },
                        label = { Text(stringResource(R.string.offers_all_groups)) },
                    )
                }
                items(offersState.groups, key = { it.id }) { group ->
                    FilterChip(
                        selected = offersState.selectedGroupId == group.id,
                        onClick = { offersViewModel.selectGroup(group.id) },
                        label = { Text(group.name) },
                    )
                }
            }
        }

        when {
            state.isLoading || offersState.isLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PikarooOrange)
            }
            state.error != null || offersState.error != null -> Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.products_error, (offersState.error ?: state.error!!).asString()),
                    color = MaterialTheme.colorScheme.error
                )
                androidx.compose.material3.TextButton(
                    onClick = if (offersState.error == null) productsViewModel::retry else offersViewModel::retry,
                ) {
                    Text(stringResource(R.string.common_retry), color = PikarooOrange)
                }
            }
            offersState.products.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.offers_empty),
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(offersState.products, key = { it.id }) { product ->
                    ProductCard(
                        product = product,
                        isFavorite = product.id in state.favoriteProductIds,
                        onToggleFavorite = { onToggleFavorite(product) },
                        onAdd = { onAddToCart(product) },
                        onOpen = { onOpenProduct(product.id) },
                    )
                }
            }
        }
    }
}
