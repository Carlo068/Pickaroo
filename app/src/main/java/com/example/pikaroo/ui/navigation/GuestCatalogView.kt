package com.example.pikaroo.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.ui.home.view.HomeView
import com.example.pikaroo.ui.offers.view.OffersView
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.ui.products.view.ProductsView
import com.example.pikaroo.ui.products.view.ProductDetailView

@Composable
fun GuestCatalogView(onRequireLogin: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var productDetailId by remember { mutableStateOf<String?>(null) }
    var bundleDetailId by remember { mutableStateOf<String?>(null) }
    val productsViewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory)
    BackHandler(enabled = productDetailId != null || bundleDetailId != null) {
        productDetailId = null
        bundleDetailId = null
    }

    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.guest_catalog_title),
                    modifier = Modifier.weight(1f).testTag("guest_catalog_title"),
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge
                )
                Button(
                    onClick = onRequireLogin,
                    modifier = Modifier.testTag("login_entry"),
                    colors = ButtonDefaults.buttonColors(contentColor = androidx.compose.ui.graphics.Color.White)
                ) { Text(stringResource(R.string.login_submit)) }
            }
        },
        bottomBar = {
            PickarooBottomNavigationBar(
                selectedRoute = when (selectedTab) {
                    0 -> AppRoute.Home.route
                    1 -> AppRoute.Offers.route
                    else -> AppRoute.Products.route
                },
                onItemSelected = { item ->
                    when (item.route) {
                        AppRoute.Home -> selectedTab = 0
                        AppRoute.Offers -> selectedTab = 1
                        AppRoute.Products -> selectedTab = 2
                        AppRoute.Order, AppRoute.User -> onRequireLogin()
                        else -> onRequireLogin()
                    }
                }
            )
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            if (productDetailId != null || bundleDetailId != null) {
                ProductDetailView(
                    productId = productDetailId,
                    bundleId = bundleDetailId,
                    onBack = { productDetailId = null; bundleDetailId = null },
                    onAddProduct = { _, _ -> onRequireLogin() },
                    onAddBundle = { _, _ -> onRequireLogin() },
                )
            } else when (selectedTab) {
                0 -> HomeView(
                    viewModel = productsViewModel,
                    onOpenProducts = { category ->
                        productsViewModel.selectCategory(category)
                        selectedTab = 2
                    },
                    onOpenCollection = { portfolio ->
                        productsViewModel.openCollection(portfolio.collectionId, portfolio.storeId ?: productsViewModel.state.selectedStoreId)
                        selectedTab = 2
                    },
                    onOpenCatalogGroup = { group ->
                        productsViewModel.openCollection(group.id, group.storeId ?: productsViewModel.state.selectedStoreId)
                        selectedTab = 2
                    },
                    onOpenBanner = { banner ->
                        banner.collectionId?.let { productsViewModel.openCollection(it) }
                            ?.also { selectedTab = 2 }
                            ?: banner.productId?.let { productDetailId = it }
                    },
                    onOpenProduct = { productDetailId = it.id },
                    onOpenCart = onRequireLogin,
                    onAddToCart = { onRequireLogin() },
                    onToggleFavorite = { product ->
                        if (!productsViewModel.toggleFavorite(product.id)) onRequireLogin()
                    },
                    showCartButton = false
                )
                1 -> OffersView(
                    productsViewModel = productsViewModel,
                    onAddToCart = { onRequireLogin() },
                    onToggleFavorite = { product ->
                        if (!productsViewModel.toggleFavorite(product.id)) onRequireLogin()
                    },
                    onOpenProduct = { productDetailId = it }
                )
                else -> ProductsView(
                    viewModel = productsViewModel,
                    onAddToCart = { onRequireLogin() },
                    onToggleFavorite = { product ->
                        if (!productsViewModel.toggleFavorite(product.id)) onRequireLogin()
                    },
                    onOpenProduct = { productDetailId = it },
                    onOpenBundle = { bundleDetailId = it }
                )
            }
        }
    }
}
