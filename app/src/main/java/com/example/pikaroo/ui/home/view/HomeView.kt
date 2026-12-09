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
import com.example.pikaroo.ui.products.view.CatalogGridMinCellWidth
import com.example.pikaroo.ui.products.view.DiscountBadge
import androidx.compose.ui.draw.clip
import com.example.pikaroo.ui.products.view.ProductFavoriteButton
import com.example.pikaroo.ui.products.view.CatalogStoreSelector
import com.example.pikaroo.ui.theme.PillShape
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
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
        }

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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                shape = PillShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Todo el contenido inferior se desplaza junto.
        LazyVerticalGrid(
            columns = GridCells.Adaptive(CatalogGridMinCellWidth),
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
                            Card(modifier = Modifier.width(340.dp), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column {
                                    ProductImage(imageUrl = banner.imageUrl, contentDescription = banner.imageAlt, modifier = Modifier.fillMaxWidth().aspectRatio(3.3f))
                                    TextButton(onClick = { onOpenBanner(banner) }, modifier = Modifier.align(Alignment.End).padding(end = 8.dp)) {
                                        Text(banner.actionLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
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
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (action != null) {
            TextButton(onClick = onClick) {
                Text(text = action, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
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
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surface,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Category, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = category,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.width(280.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_catalog_group_${group.id}"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            ProductImage(
                imageUrl = group.imageUrl,
                contentDescription = group.imageAlt.ifBlank { group.name },
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
            )
            Text(
                text = group.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (group.description.isNotBlank()) {
                Text(
                    text = group.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.home_catalog_group_open),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun HomePortfolioCard(portfolio: PortfolioDto, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.width(280.dp).clickable(onClick = onClick),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            ProductImage(
                imageUrl = portfolio.imageUrl,
                contentDescription = portfolio.name,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium)
            )
            Text(
                text = portfolio.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = portfolio.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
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
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                if (product.activeDiscountPercent > 0.0) {
                    DiscountBadge(
                        percent = product.activeDiscountPercent.toInt(),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = product.storeName ?: product.category,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = localizedMxn(product.price),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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

                    IconButton(
                        onClick = onAdd,
                        enabled = !outOfStock,
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (outOfStock) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                                PillShape
                            )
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
    }
}
