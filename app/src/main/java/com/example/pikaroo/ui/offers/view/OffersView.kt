package com.example.pikaroo.ui.offers.view

import androidx.compose.ui.draw.clipToBounds
import com.example.pikaroo.common.ui.ProductGridSkeleton
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ChoiceChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.view.ProductCard
import com.example.pikaroo.ui.offers.viewmodel.OffersViewModel
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel

@Composable
fun OffersView(
    productsViewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory),
    offersViewModel: OffersViewModel = viewModel(factory = OffersViewModel.Factory),
    onAddToCart: (Product) -> Unit = {},
    onToggleFavorite: (Product) -> Unit = {},
    onOpenProduct: (String) -> Unit = {},
    onBrowseProducts: () -> Unit = {},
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
                    ChoiceChip(
                        label = stringResource(R.string.offers_all_groups),
                        selected = offersState.selectedGroupId == null,
                        onClick = { offersViewModel.selectGroup(null) },
                    )
                }
                items(offersState.groups, key = { it.id }) { group ->
                    ChoiceChip(
                        label = group.name,
                        selected = offersState.selectedGroupId == group.id,
                        onClick = { offersViewModel.selectGroup(group.id) },
                    )
                }
            }
        }

        when {
            state.isLoading || offersState.isLoading -> ProductGridSkeleton(
                modifier = Modifier.weight(1f).padding(top = 20.dp).clipToBounds(),
                message = stringResource(R.string.home_products_loading),
            )
            state.error != null || offersState.error != null -> ErrorState(
                message = offersState.error ?: state.error!!,
                onRetry = if (offersState.error == null) productsViewModel::retry else offersViewModel::retry,
                modifier = Modifier.weight(1f),
            )
            offersState.products.isEmpty() && offersState.selectedGroupId != null -> EmptyState(
                title = stringResource(R.string.offers_empty_group_title),
                message = stringResource(R.string.offers_empty_group_message),
                modifier = Modifier.weight(1f),
                search = true,
                actionLabel = stringResource(R.string.offers_see_all),
                onAction = { offersViewModel.selectGroup(null) },
            )
            offersState.products.isEmpty() -> EmptyState(
                title = stringResource(R.string.offers_empty_title),
                message = stringResource(R.string.offers_empty_message),
                modifier = Modifier.weight(1f),
                actionLabel = stringResource(R.string.cart_browse_products),
                onAction = onBrowseProducts,
            )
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
