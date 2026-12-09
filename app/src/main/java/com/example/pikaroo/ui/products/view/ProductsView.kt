package com.example.pikaroo.ui.products.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.pikaroo.ui.theme.PikarooTheme
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.ALL_CATEGORIES
import com.example.pikaroo.ui.products.model.FAVORITES_CATEGORY
import com.example.pikaroo.ui.products.model.isAvailableForPurchase
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.Positive
import com.example.pikaroo.ui.theme.PikarooOrange
import com.example.pikaroo.ui.theme.PikarooTextGray
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import androidx.compose.ui.res.pluralStringResource
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.LoadingState
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.formatting.localizedMxn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collect

@Composable
fun ProductsView(
    viewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory),
    onAddToCart: (Product) -> Unit = {},
    onToggleFavorite: (Product) -> Unit = {},
    onOpenProduct: (String) -> Unit = {},
    onOpenBundle: (String) -> Unit = {},
) {
    val state = viewModel.state
    val searchActive = state.searchQuery.isNotBlank()
    val filtersApplied = searchActive || state.selectedCategory != ALL_CATEGORIES || state.selectedCollectionId != null
    val catalogIsEmpty = !filtersApplied && state.products.isEmpty()
    val searchCandidates = if (searchActive) state.searchResults else state.filteredProducts
    val visibleProducts = searchCandidates.filter { product ->
        when (state.selectedCategory) {
            ALL_CATEGORIES -> true
            FAVORITES_CATEGORY -> product.id in state.favoriteProductIds
            else -> product.category == state.selectedCategory
        }
    }
    val visiblePackages = state.packages.filter { bundle ->
        !searchActive || bundle.name.contains(state.searchQuery, ignoreCase = true) ||
            bundle.description.contains(state.searchQuery, ignoreCase = true) ||
            bundle.items.any { it.productName.contains(state.searchQuery, ignoreCase = true) }
    }
    val categories = if (state.favoriteProductIds.isEmpty()) state.categories else {
        listOf(ALL_CATEGORIES, FAVORITES_CATEGORY) + state.categories.drop(1)
    }
    val productGridState = rememberLazyGridState()
    // Landscape phones: drop the big title block so the grid gets most of the screen.
    val compactHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480

    LaunchedEffect(productGridState, visibleProducts.size, state.products.size, state.hasMoreProducts, state.hasMoreSearchResults, state.selectedCategory, state.searchQuery) {
        snapshotFlow { productGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { lastVisibleIndex ->
                val remainingItems = visibleProducts.size - (lastVisibleIndex ?: -1) - 1
                val hasMore = if (searchActive) state.hasMoreSearchResults else state.hasMoreProducts
                if (hasMore && (visibleProducts.isEmpty() || remainingItems <= 4)) {
                    viewModel.loadMoreProducts()
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(if (compactHeight) 0.dp else 16.dp))

        CatalogStoreSelector(
            stores = state.stores,
            selectedStoreId = state.selectedStoreId,
            onSelect = viewModel::selectStore
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { viewModel.searchProducts(it) },
            modifier = Modifier.fillMaxWidth().testTag("catalog-search"),
            placeholder = { Text(stringResource(R.string.home_search_placeholder)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = PillShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
            ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Header
        if (!compactHeight) Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = state.products.firstOrNull { it.id == state.selectedProductId }?.name
                    ?: state.catalogGroups.firstOrNull { it.id == state.selectedCollectionId }?.name
                    ?: state.portfolios.firstOrNull { it.collectionId == state.selectedCollectionId }?.name
                    ?: stringResource(R.string.products_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.products_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Category Filters
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(categories) { category ->
                val isSelected = state.selectedCategory == category
                Surface(
                    modifier = Modifier.clickable { viewModel.selectCategory(category) },
                    shape = PillShape,
                    color = if (isSelected) PikarooOrange else MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = when (category) {
                            ALL_CATEGORIES -> stringResource(R.string.products_category_all)
                            FAVORITES_CATEGORY -> stringResource(R.string.product_favorites)
                            else -> category
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (visiblePackages.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.product_detail_store_bundles),
                style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visiblePackages, key = { "bundle-${it.id}" }) { bundle ->
                    BundleCatalogCard(bundle = bundle, onClick = { onOpenBundle(bundle.id) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Product Counter
        Text(
            text = pluralStringResource(R.plurals.products_count, visibleProducts.size, visibleProducts.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Grid
        if (state.isLoading || state.isSearching) {
            LoadingState(modifier = Modifier.weight(1f).fillMaxWidth())
        } else if (searchActive && state.searchError != null) {
            ErrorState(
                message = state.searchError,
                onRetry = { viewModel.searchProducts(state.searchQuery, force = true) },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else if (state.error != null) {
            ErrorState(
                message = state.error,
                onRetry = viewModel::retry,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else if (visibleProducts.isEmpty() && !(searchActive && visiblePackages.isNotEmpty())) {
            EmptyState(
                title = stringResource(if (catalogIsEmpty) R.string.home_products_empty else R.string.home_products_no_results),
                message = stringResource(if (catalogIsEmpty) R.string.home_products_empty_hint else R.string.home_products_no_results_hint),
                search = filtersApplied,
                actionLabel = stringResource(if (catalogIsEmpty) R.string.home_products_retry else R.string.home_products_clear_filters),
                onAction = if (catalogIsEmpty) viewModel::retry else viewModel::clearSearchAndFilters,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else if (visibleProducts.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
        } else {
            LazyVerticalGrid(
                state = productGridState,
                columns = GridCells.Adaptive(CatalogGridMinCellWidth),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(visibleProducts) { product ->
                    ProductCard(
                        product = product,
                        isFavorite = product.id in state.favoriteProductIds,
                        onToggleFavorite = { onToggleFavorite(product) },
                        onAdd = { onAddToCart(product) },
                        onOpen = { onOpenProduct(product.id) },
                    )
                }
                if (state.isLoadingMoreProducts) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        CircularProgressIndicator(modifier = Modifier.padding(12.dp).size(24.dp))
                    }
                }
                state.paginationError?.let { error ->
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(error.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::loadMoreProducts) {
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductCard(
    product: Product,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onAdd: () -> Unit = {},
    onOpen: () -> Unit = {},
) {
    val outOfStock = !isAvailableForPurchase(product.stock)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                    ProductImage(
                        imageUrl = product.imageUrl,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    ProductFavoriteButton(
                        productName = product.name,
                        isFavorite = isFavorite,
                        onClick = onToggleFavorite,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = product.storeName ?: product.category,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    product.stock?.let { stock ->
                        Text(
                            text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                            else stringResource(R.string.product_stock_count, stock),
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                stock <= 0 || stock < 10 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (product.stock == null) {
                        Text(stringResource(R.string.product_availability_unconfirmed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    // Price keeps clear of the add button, which sits at the bottom end.
                    Column(modifier = Modifier.padding(end = 44.dp)) {
                        Text(
                            text = localizedMxn(product.price),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (product.activeDiscountPercent > 0.0 && (product.originalPrice ?: product.price) > product.price) {
                            Text(
                                text = localizedMxn(product.originalPrice!!),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                            )
                        }
                    }
                }
            }

            if (product.activeDiscountPercent > 0.0) {
                DiscountBadge(
                    percent = product.activeDiscountPercent.toInt(),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                )
            }

            IconButton(
                onClick = onAdd,
                enabled = !outOfStock,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .background(
                        if (outOfStock) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                        PillShape
                    )
                    .testTag("product-add-${product.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = when {
                        product.stock == null -> stringResource(R.string.product_availability_unconfirmed_named, product.name)
                        outOfStock -> stringResource(R.string.product_out_of_stock_named, product.name)
                        else -> stringResource(R.string.product_add_description, product.name)
                    },
                    tint = if (outOfStock) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Minimum grid cell width: 2 columns on phones, 3 to 4 on tablets. */
val CatalogGridMinCellWidth = 150.dp

@Composable
fun DiscountBadge(percent: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Positive,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = PillShape
    ) {
        Text(
            text = stringResource(R.string.offer_discount_badge, percent),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun BundleCatalogCard(bundle: ComboDto, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(230.dp).height(106.dp).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(bundle.imageUrl, bundle.name, Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(bundle.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(localizedMxn(bundle.price), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isAvailableForPurchase(bundle.availableStock)) {
                        stringResource(R.string.product_stock_count, bundle.availableStock!!)
                    } else if (bundle.availableStock == null) stringResource(R.string.product_availability_unconfirmed)
                    else stringResource(R.string.product_out_of_stock),
                    color = if (isAvailableForPurchase(bundle.availableStock)) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun ProductFavoriteButton(
    productName: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(38.dp).background(MaterialTheme.colorScheme.surface, PillShape)
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(
                if (isFavorite) R.string.product_remove_favorite_description
                else R.string.product_add_favorite_description,
                productName
            ),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
fun ProductImage(imageUrl: String, contentDescription: String, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = imageUrl.takeIf(String::isNotBlank),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop
    ) {
        if (imageUrl.isBlank() || painter.state is AsyncImagePainter.State.Error || painter.state is AsyncImagePainter.State.Loading) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = stringResource(R.string.product_no_image),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(42.dp)
                )
            }
        } else {
            SubcomposeAsyncImageContent()
        }
    }
}

@Composable
private fun CatalogGridPreviewContent() {
    val products = (1..8).map {
        Product(
            id = "p$it", name = "Product $it", description = "", price = com.example.pikaroo.common.money.Money.fromMajorUnits(20.0 + it),
            imageUrl = "", category = "Bakery", stock = if (it == 3) 0 else 20
        )
    }
    PikarooTheme {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(CatalogGridMinCellWidth),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(products) { ProductCard(product = it) }
        }
    }
}

@Preview(name = "Catalog phone", widthDp = 360, heightDp = 740, showBackground = true)
@Composable
private fun CatalogPhonePreview() = CatalogGridPreviewContent()

@Preview(name = "Catalog tablet", widthDp = 840, heightDp = 600, showBackground = true)
@Composable
private fun CatalogTabletPreview() = CatalogGridPreviewContent()
