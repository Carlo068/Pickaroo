package com.example.pikaroo.ui.home.view

import androidx.compose.foundation.BorderStroke
import com.example.pikaroo.ui.products.model.ALL_CATEGORIES
import com.example.pikaroo.ui.products.model.FAVORITES_CATEGORY
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.cart.view.CartIconButton
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.model.PortfolioDto
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import com.example.pikaroo.ui.products.model.HomeBannerDto
import com.example.pikaroo.ui.products.data.CatalogGroupMapper
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.products.view.ProductImage
import com.example.pikaroo.ui.products.view.ProductFavoriteButton
import com.example.pikaroo.ui.products.view.CatalogStoreSelector
import com.example.pikaroo.ui.theme.PikarooOrange
import com.example.pikaroo.ui.theme.PikarooTextGray
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.LoadingState
import com.example.pikaroo.common.ui.PickarooWordmark

@Composable
fun HomeView(
    viewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory),
    onOpenProducts: (String) -> Unit,
    onOpenCollection: (PortfolioDto) -> Unit,
    onOpenCatalogGroup: (CatalogGroupDto) -> Unit = {},
    onOpenBanner: (HomeBannerDto) -> Unit,
    cartItemCount: Int = 0,
    onOpenCart: () -> Unit = {},
    onAddToCart: (Product) -> Unit = {},
    onOpenProduct: (Product) -> Unit = {},
    onToggleFavorite: (Product) -> Unit = {},
    showCartButton: Boolean = true,
    onClearCart: () -> Unit = {},
) {
    val state = viewModel.state
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingStoreId by remember { mutableStateOf<String?>(null) }
    var confirmStoreChange by rememberSaveable { mutableStateOf(false) }

    // Inicio usa el catálogo completo, sin heredar el filtro de Productos.
    val query = searchQuery.trim()
    val storeProducts = state.products.filter { state.selectedStoreId == null || it.storeId == state.selectedStoreId }
    val visibleProducts = if (query.isEmpty()) storeProducts else state.searchResults

    val categories = state.categories.filterNot { it == ALL_CATEGORIES }.distinct()
    val catalogGroups = CatalogGroupMapper.activeForStore(state.catalogGroups, state.selectedStoreId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        CatalogStoreSelector(
            stores = state.stores,
            selectedStoreId = state.selectedStoreId,
            alwaysVisible = true,
            onSelect = { storeId ->
                if (storeId != state.selectedStoreId && cartItemCount > 0) {
                    pendingStoreId = storeId
                    confirmStoreChange = true
                } else {
                    viewModel.selectStore(storeId)
                }
            },
        )

        // Barra superior fija
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("storefront_header"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PickarooWordmark()
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it; viewModel.searchProducts(it) },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = stringResource(R.string.home_search_placeholder),
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = PikarooTextGray
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(32.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFFF8F8F8),
                    unfocusedContainerColor = Color(0xFFF8F8F8),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            Spacer(modifier = Modifier.width(8.dp))

            if (showCartButton) {
                CartIconButton(
                    itemCount = cartItemCount,
                    onClick = onOpenCart,
                    iconSize = 28.dp
                )
            }
        }

        HorizontalDivider(color = Color(0xFFF0F0F0))

        // Todo el contenido inferior se desplaza junto.
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 20.dp,
                bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (state.homeBanners.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(state.homeBanners, key = { it.id }) { banner ->
                            Card(modifier = Modifier.width(340.dp), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Color(0xFFE6E6E6)), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column {
                                    ProductImage(imageUrl = banner.imageUrl, contentDescription = banner.imageAlt, modifier = Modifier.fillMaxWidth().aspectRatio(3.3f))
                                    TextButton(onClick = { onOpenBanner(banner) }, modifier = Modifier.align(Alignment.End).padding(end = 8.dp)) {
                                        Text(banner.actionLabel, color = PikarooOrange, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeCatalogGroupsSection(
                    groups = catalogGroups,
                    isLoading = state.isLoading,
                    error = state.error,
                    onRetry = viewModel::retry,
                    onOpenGroup = onOpenCatalogGroup,
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeSectionHeader(title = stringResource(R.string.home_portfolios))
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                val portfoliosLoading = state.portfoliosLoading || (state.isLoading && state.portfolios.isEmpty())
                val portfoliosError = state.portfoliosError ?: state.error
                when {
                    portfoliosLoading && state.portfolios.isEmpty() -> LoadingState(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                        message = stringResource(R.string.home_portfolios_loading),
                    )
                    portfoliosError != null && state.portfolios.isEmpty() -> ErrorState(
                        message = portfoliosError,
                        onRetry = viewModel::retryPortfolios,
                    )
                    state.portfolios.isEmpty() -> EmptyState(
                        title = stringResource(R.string.home_portfolios_empty_title),
                        message = stringResource(R.string.home_portfolios_empty),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    else -> LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(state.portfolios, key = { it.id }) { portfolio ->
                            HomePortfolioCard(portfolio) { onOpenCollection(portfolio) }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeSectionHeader(
                    title = stringResource(R.string.home_categories),
                    action = stringResource(R.string.home_categories_see_all),
                    onClick = { onOpenProducts(ALL_CATEGORIES) }
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                when {
                    state.isLoading && categories.isEmpty() -> LoadingState(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                        message = stringResource(R.string.home_categories_loading),
                    )
                    state.error != null && categories.isEmpty() -> ErrorState(
                        message = state.error,
                        onRetry = viewModel::retry,
                    )
                    categories.isEmpty() -> EmptyState(
                        title = stringResource(R.string.home_categories_empty_title),
                        message = stringResource(R.string.home_categories_empty_message),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    else -> {
                        // Each row spans the grid so category cards retain readable widths.
                        categories.chunked(3).forEach { categoryRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categoryRow.forEach { category ->
                                    HomeCategoryCard(
                                        category = category,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenProducts(category) }
                                    )
                                }
                                repeat(3 - categoryRow.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeSectionHeader(
                    title = stringResource(R.string.home_products),
                    action = stringResource(R.string.home_products_see_all),
                    onClick = { onOpenProducts(ALL_CATEGORIES) }
                )
            }

            when {
                state.isLoading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LoadingState(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                            message = stringResource(R.string.home_products_loading),
                        )
                    }
                }

                state.error != null -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorState(
                            message = state.error,
                            onRetry = viewModel::retry,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }

                query.isNotEmpty() && state.isSearching -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LoadingState(modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
                    }
                }

                query.isNotEmpty() && state.searchError != null -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorState(message = state.searchError, onRetry = { viewModel.searchProducts(query) })
                    }
                }

                visibleProducts.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = stringResource(if (query.isEmpty()) R.string.home_products_empty else R.string.home_products_no_results),
                            message = stringResource(if (query.isEmpty()) R.string.home_products_empty_hint else R.string.home_products_no_results_hint),
                            search = query.isNotEmpty(),
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }

                else -> {
                    items(visibleProducts, key = { it.id }) { product ->
                        HomeProductCard(
                            product = product,
                            isFavorite = product.id in state.favoriteProductIds,
                            onToggleFavorite = { onToggleFavorite(product) },
                            onAdd = { onAddToCart(product) },
                            onOpen = { onOpenProduct(product) },
                        )
                    }
                }
            }

            val favoriteProducts = storeProducts.filter { it.id in state.favoriteProductIds }
            if (favoriteProducts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeSectionHeader(
                        title = stringResource(R.string.home_favorites),
                        action = stringResource(R.string.home_favorites_see_all),
                        onClick = { onOpenProducts(FAVORITES_CATEGORY) }
                    )
                }
                items(favoriteProducts, key = { "favorite-${it.id}" }) { product ->
                    HomeProductCard(
                        product = product,
                        isFavorite = true,
                        onToggleFavorite = { onToggleFavorite(product) },
                        onAdd = { onAddToCart(product) },
                        onOpen = { onOpenProduct(product) },
                    )
                }
            }
        }

        if (confirmStoreChange) {
            AlertDialog(
                onDismissRequest = { confirmStoreChange = false; pendingStoreId = null },
                title = { Text(stringResource(R.string.shop_picker_change_cart_title)) },
                text = { Text(stringResource(R.string.shop_picker_change_cart_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        onClearCart()
                        pendingStoreId?.let(viewModel::selectStore)
                        pendingStoreId = null
                        confirmStoreChange = false
                    }) { Text(stringResource(R.string.shop_picker_change_cart_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmStoreChange = false; pendingStoreId = null }) {
                        Text(stringResource(R.string.shop_picker_close))
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    action: String? = null,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.Black
        )

        if (action != null) {
            TextButton(onClick = onClick) {
                Text(text = action, color = PikarooOrange)
            }
        }
    }
}

@Composable
internal fun HomeCatalogGroupsSection(
    groups: List<CatalogGroupDto>,
    isLoading: Boolean,
    error: com.example.pikaroo.common.text.UiText?,
    onRetry: () -> Unit,
    onOpenGroup: (CatalogGroupDto) -> Unit,
) {
    Column {
        HomeSectionHeader(title = stringResource(R.string.home_catalog_groups))
        when {
            isLoading && groups.isEmpty() -> LoadingState(
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                message = stringResource(R.string.home_catalog_groups_loading),
            )
            error != null && groups.isEmpty() -> ErrorState(error, onRetry)
            groups.isEmpty() -> EmptyState(
                title = stringResource(R.string.home_catalog_groups_empty_title),
                message = stringResource(R.string.home_catalog_groups_empty_message),
                modifier = Modifier.padding(vertical = 12.dp),
            )
            else -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(groups, key = { it.id }) { group ->
                    HomeCatalogGroupCard(group) { onOpenGroup(group) }
                }
            }
        }
    }
}

@Composable
private fun HomeCategoryCard(
    category: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE6E6E6))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = Color(0xFFFFF1E9),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Category, contentDescription = null, tint = PikarooOrange)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = category,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun HomeCatalogGroupCard(group: CatalogGroupDto, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.width(280.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_catalog_group_${group.id}"),
        border = BorderStroke(1.dp, Color(0xFFE6E6E6)),
        color = Color.White,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            ProductImage(
                imageUrl = group.imageUrl,
                contentDescription = group.imageAlt.ifBlank { group.name },
                modifier = Modifier.fillMaxWidth().height(126.dp),
            )
            Text(
                text = group.name,
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (group.description.isNotBlank()) {
                Text(
                    text = group.description,
                    color = PikarooTextGray,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.home_catalog_group_open),
                color = PikarooOrange,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun HomePortfolioCard(portfolio: PortfolioDto, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.width(280.dp).clickable(onClick = onClick),
        border = BorderStroke(1.dp, Color(0xFFE6E6E6)),
        color = Color.White
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            ProductImage(
                imageUrl = portfolio.imageUrl,
                contentDescription = portfolio.name,
                modifier = Modifier.fillMaxWidth().height(126.dp)
            )
            Text(
                text = portfolio.name,
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = portfolio.description,
                color = PikarooTextGray,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeProductCard(
    product: Product,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
) {
    val outOfStock = !com.example.pikaroo.ui.products.model.isAvailableForPurchase(product.stock)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(1.dp, Color(0xFFEEEEEE))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(128.dp)) {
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
                if (product.activeDiscountPercent > 0.0) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                        color = PikarooOrange,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.offer_discount_badge, product.activeDiscountPercent.toInt()),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(10.dp)
            ) {
                Text(
                    text = product.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = product.storeName ?: product.category,
                    fontSize = 12.sp,
                    color = PikarooTextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (product.storeName != null) {
                    Text(
                        text = product.category,
                        fontSize = 11.sp,
                        color = PikarooTextGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                if (product.stock == null) {
                    Text(stringResource(R.string.product_availability_unconfirmed), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = localizedMxn(product.price),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (product.activeDiscountPercent > 0.0 && (product.originalPrice ?: product.price) > product.price) {
                            Text(
                                text = localizedMxn(product.originalPrice!!),
                                fontSize = 12.sp,
                                color = PikarooTextGray,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                            )
                        }
                    }

                    IconButton(
                        onClick = onAdd,
                        enabled = !outOfStock,
                        modifier = Modifier
                            .size(40.dp)
                            .background(PikarooOrange, CircleShape)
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
    }
}
