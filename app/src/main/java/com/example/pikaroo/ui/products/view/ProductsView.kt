package com.example.pikaroo.ui.products.view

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
import com.example.pikaroo.ui.theme.PikarooBackground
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
            // APLICANDO DRY: Usamos PikarooBackground en lugar de Color(0xFFFBFBFB)
            .background(PikarooBackground)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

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
            shape = RoundedCornerShape(28.dp),
        )
        
        // Header
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = state.products.firstOrNull { it.id == state.selectedProductId }?.name
                    ?: state.catalogGroups.firstOrNull { it.id == state.selectedCollectionId }?.name
                    ?: state.portfolios.firstOrNull { it.collectionId == state.selectedCollectionId }?.name
                    ?: stringResource(R.string.products_title),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Text(
                text = stringResource(R.string.products_subtitle),
                fontSize = 16.sp,
                color = PikarooTextGray
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Category Filters
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(categories) { category ->
                val isSelected = state.selectedCategory == category
                Surface(
                    modifier = Modifier.clickable { viewModel.selectCategory(category) },
                    shape = RoundedCornerShape(24.dp),
                    // APLICANDO DRY: Usamos PikarooOrange en lugar de un Color manual
                    color = if (isSelected) PikarooOrange else Color.White,
                    shadowElevation = if (isSelected) 4.dp else 1.dp
                ) {
                    Text(
                        text = when (category) {
                            ALL_CATEGORIES -> stringResource(R.string.products_category_all)
                            FAVORITES_CATEGORY -> stringResource(R.string.product_favorites)
                            else -> category
                        },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        color = if (isSelected) Color.White else Color.Black,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp
                    )
                }
            }
        }

        if (visiblePackages.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.product_detail_store_bundles),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
            fontSize = 14.sp,
            color = PikarooTextGray,
            fontWeight = FontWeight.Medium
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
                columns = GridCells.Fixed(2),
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
            .height(310.dp)
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column {
                Box(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    ProductImage(
                        imageUrl = product.imageUrl,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    )
                    ProductFavoriteButton(
                        productName = product.name,
                        isFavorite = isFavorite,
                        onClick = onToggleFavorite,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    )
                }
                
                Column(modifier = Modifier.fillMaxWidth().weight(1f).padding(12.dp)) {
                    Text(
                        text = product.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        color = Color.Black
                    )
                    Text(
                        text = product.storeName ?: product.category,
                        fontSize = 12.sp,
                        color = PikarooTextGray
                    )
                    if (product.storeName != null) {
                        Text(
                            text = product.category,
                            fontSize = 11.sp,
                            color = PikarooTextGray
                        )
                    }
                    product.stock?.let { stock ->
                        Text(
                            text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                            else stringResource(R.string.product_stock_count, stock),
                            fontSize = 12.sp,
                            color = when {
                                stock <= 0 -> MaterialTheme.colorScheme.error
                                stock < 10 -> PikarooOrange
                                else -> PikarooTextGray
                            }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = localizedMxn(product.price), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.Black)
                    if (product.activeDiscountPercent > 0.0 && (product.originalPrice ?: product.price) > product.price) {
                        Text(
                            text = localizedMxn(product.originalPrice!!),
                            fontSize = 13.sp,
                            color = PikarooTextGray,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                        )
                    }
                }
                if (product.stock == null) {
                    Text(stringResource(R.string.product_availability_unconfirmed), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }

            if (product.activeDiscountPercent > 0.0) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    color = PikarooOrange,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.offer_discount_badge, product.activeDiscountPercent.toInt()),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            // Add Button (YA USA DRY)
            IconButton(
                onClick = onAdd,
                enabled = !outOfStock,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .background(PikarooOrange, CircleShape)
                    .testTag("product-add-${product.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = when {
                        product.stock == null -> stringResource(R.string.product_availability_unconfirmed_named, product.name)
                        outOfStock -> stringResource(R.string.product_out_of_stock_named, product.name)
                        else -> stringResource(R.string.product_add_description, product.name)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun BundleCatalogCard(bundle: ComboDto, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(230.dp).height(106.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(bundle.imageUrl, bundle.name, Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(bundle.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(localizedMxn(bundle.price), color = PikarooOrange, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isAvailableForPurchase(bundle.availableStock)) {
                        stringResource(R.string.product_stock_count, bundle.availableStock!!)
                    } else if (bundle.availableStock == null) stringResource(R.string.product_availability_unconfirmed)
                    else stringResource(R.string.product_out_of_stock),
                    color = if (isAvailableForPurchase(bundle.availableStock)) PikarooTextGray else MaterialTheme.colorScheme.error,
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
        modifier = modifier.size(38.dp).background(Color.White.copy(alpha = 0.94f), CircleShape)
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(
                if (isFavorite) R.string.product_remove_favorite_description
                else R.string.product_add_favorite_description,
                productName
            ),
            tint = PikarooOrange,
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
                modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = stringResource(R.string.product_no_image),
                    tint = PikarooTextGray,
                    modifier = Modifier.size(42.dp)
                )
            }
        } else {
            SubcomposeAsyncImageContent()
        }
    }
}
