package com.example.pikaroo.ui.products.view

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import com.example.pikaroo.common.ui.SkeletonGroup
import com.example.pikaroo.common.ui.SkeletonBox
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooCard
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.isAvailableForPurchase
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.viewmodel.ProductDetailViewModel
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.onPositive
import com.example.pikaroo.ui.theme.positive

object ProductDetailTestTags {
    const val TITLE = "product_detail_title"
    const val PRICE = "product_detail_price"
    const val DISCOUNT = "product_detail_discount"
    const val STOCK = "product_detail_stock"
    const val SAVINGS = "product_detail_savings"
    const val QUANTITY = "product_detail_quantity"
    const val DECREASE = "product_detail_decrease"
    const val INCREASE = "product_detail_increase"
    const val ADD = "product_detail_add"
    const val BUNDLE_ITEMS = "product_detail_bundle_items"
    const val NOT_FOUND = "product_detail_not_found"
    fun bundleItem(productId: String) = "product_detail_bundle_item_$productId"
}

@Composable
fun ProductDetailView(
    productId: String? = null,
    bundleId: String? = null,
    viewModel: ProductDetailViewModel = viewModel(factory = ProductDetailViewModel.Factory),
    onBack: () -> Unit,
    onAddProduct: (Product, Int) -> Unit,
    onAddBundle: (ComboDto, Int) -> Unit,
) {
    LaunchedEffect(productId, bundleId) { viewModel.retry(productId, bundleId) }
    ProductDetailScreen(
        product = viewModel.state.product,
        bundle = viewModel.state.bundle,
        quantity = viewModel.state.quantity,
        isLoading = viewModel.state.isLoading,
        error = viewModel.state.error,
        onBack = onBack,
        onRetry = { viewModel.retry(productId, bundleId) },
        onQuantityChange = { quantity ->
            val max = viewModel.state.product?.stock ?: viewModel.state.bundle?.availableStock
            viewModel.setQuantity(quantity, max)
        },
        onAddProduct = onAddProduct,
        onAddBundle = onAddBundle,
    )
}

@Composable
fun ProductDetailScreen(
    product: Product?,
    bundle: ComboDto?,
    quantity: Int,
    isLoading: Boolean,
    error: com.example.pikaroo.common.text.UiText?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onAddProduct: (Product, Int) -> Unit,
    onAddBundle: (ComboDto, Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 8.dp).background(MaterialTheme.colorScheme.secondaryContainer, PillShape)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(
                text = stringResource(R.string.product_detail_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        when {
            isLoading -> ProductDetailSkeleton()
            error != null -> ErrorState(error, onRetry, Modifier.fillMaxSize())
            product == null && bundle == null -> EmptyState(
                title = stringResource(R.string.product_detail_not_found_title),
                message = stringResource(R.string.product_detail_not_found_message),
                modifier = Modifier.fillMaxSize().testTag(ProductDetailTestTags.NOT_FOUND),
                actionLabel = stringResource(R.string.product_detail_not_found_action),
                onAction = onBack,
            )
            product != null -> ProductDetailContent(
                product = product,
                quantity = quantity,
                onQuantityChange = onQuantityChange,
                onAdd = { onAddProduct(product, quantity) },
            )
            else -> BundleDetailContent(
                bundle = requireNotNull(bundle),
                quantity = quantity,
                onQuantityChange = onQuantityChange,
                onAdd = { onAddBundle(requireNotNull(bundle), quantity) },
            )
        }
    }
}

@Composable
private fun ProductDetailSkeleton() {
    SkeletonGroup(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        SkeletonBox(Modifier.widthIn(max = 600.dp).fillMaxWidth().aspectRatio(4f / 3f), MaterialTheme.shapes.medium)
        SkeletonBox(Modifier.fillMaxWidth(0.7f).height(32.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.4f).height(20.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.3f).height(28.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(16.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.9f).height(16.dp))
    }
}

@Composable
fun ProductDetailContent(
    product: Product,
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val outOfStock = !isAvailableForPurchase(product.stock)
    Column(Modifier.fillMaxSize()) {
        DetailScroll(
            modifier = Modifier.weight(1f),
            image = {
                ProductImage(
                    imageUrl = product.imageUrl,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
                )
            },
        ) {
            Text(product.name, style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag(ProductDetailTestTags.TITLE))
            Spacer(Modifier.height(4.dp))
            Text(product.storeName.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(product.category, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(localizedMxn(product.price), style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag(ProductDetailTestTags.PRICE))
                if (product.activeDiscountPercent > 0.0 && (product.originalPrice ?: product.price) > product.price) {
                    Text(localizedMxn(requireNotNull(product.originalPrice)), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough, style = MaterialTheme.typography.bodyMedium)
                    Surface(color = MaterialTheme.colorScheme.positive, contentColor = MaterialTheme.colorScheme.onPositive, shape = PillShape) {
                        Text(stringResource(R.string.product_detail_discount, product.activeDiscountPercent.toInt()),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).testTag(ProductDetailTestTags.DISCOUNT))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            product.stock?.let { stock ->
                Text(
                    text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                    else stringResource(R.string.product_stock_count, stock),
                    color = if (stock <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(ProductDetailTestTags.STOCK),
                )
            }
            if (product.stock == null) {
                Text(stringResource(R.string.product_availability_unconfirmed), color = MaterialTheme.colorScheme.error)
            }
            if (product.description.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.product_detail_description), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(product.description, style = MaterialTheme.typography.bodyLarge)
            }
        }
        DetailPurchaseControls(
            quantity = quantity,
            maxQuantity = product.stock,
            enabled = !outOfStock,
            onQuantityChange = onQuantityChange,
            onAdd = onAdd,
        )
    }
}

/**
 * Scrolling detail body: image and text stack on phones and sit side by side from 600dp, inside a
 * centred container so wide screens do not leave everything on the left.
 */
@Composable
private fun DetailScroll(
    modifier: Modifier = Modifier,
    image: @Composable () -> Unit,
    info: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 600.dp
        Column(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Box(Modifier.weight(1f)) { image() }
                    Column(Modifier.weight(1f), content = info)
                }
            } else {
                image()
                Spacer(Modifier.height(20.dp))
                info()
            }
        }
    }
}

@Composable
private fun BundleDetailContent(
    bundle: ComboDto,
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val outOfStock = !isAvailableForPurchase(bundle.availableStock)
    Column(Modifier.fillMaxSize()) {
        DetailScroll(
            modifier = Modifier.weight(1f),
            image = {
                ProductImage(
                    imageUrl = bundle.imageUrl,
                    contentDescription = bundle.name,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
                )
            },
        ) {
            Text(bundle.name, style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag(ProductDetailTestTags.TITLE))
            Text(bundle.shopName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(localizedMxn(bundle.price), style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag(ProductDetailTestTags.PRICE))
                bundle.savings?.takeIf { it.cents > 0 }?.let { saved ->
                    Surface(color = MaterialTheme.colorScheme.positive, contentColor = MaterialTheme.colorScheme.onPositive, shape = PillShape) {
                        Text(stringResource(R.string.product_detail_bundle_savings, localizedMxn(saved)),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).testTag(ProductDetailTestTags.SAVINGS))
                    }
                }
            }
            bundle.availableStock?.let { stock ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                    else stringResource(R.string.product_stock_count, stock),
                    color = if (stock <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (bundle.availableStock == null) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.product_availability_unconfirmed), color = MaterialTheme.colorScheme.error)
            }
            if (bundle.description.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(bundle.description, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.product_detail_bundle_items), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag(ProductDetailTestTags.BUNDLE_ITEMS))
            Spacer(Modifier.height(8.dp))
            bundle.items.forEach { item ->
                PickarooCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag(ProductDetailTestTags.bundleItem(item.productId))) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(item.imageUrl, item.productName, Modifier.size(52.dp).clip(MaterialTheme.shapes.small))
                        Text(item.productName, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.product_detail_bundle_item_quantity, item.quantity), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        DetailPurchaseControls(
            quantity = quantity,
            maxQuantity = bundle.availableStock,
            enabled = !outOfStock,
            onQuantityChange = onQuantityChange,
            onAdd = onAdd,
        )
    }
}

@Composable
private fun DetailPurchaseControls(
    quantity: Int,
    maxQuantity: Int?,
    enabled: Boolean,
    onQuantityChange: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    // Sticky bottom bar: soft quantity pill and the primary button.
    Surface(color = MaterialTheme.colorScheme.surface) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 1000.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.product_detail_quantity), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, PillShape),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onQuantityChange(quantity - 1) },
                        enabled = enabled && quantity > 1,
                        modifier = Modifier.testTag(ProductDetailTestTags.DECREASE),
                    ) { Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.product_detail_decrease)) }
                    Text(quantity.toString(), modifier = Modifier.testTag(ProductDetailTestTags.QUANTITY),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(
                        onClick = { onQuantityChange(quantity + 1) },
                        enabled = enabled && (maxQuantity == null || quantity < maxQuantity),
                        modifier = Modifier.testTag(ProductDetailTestTags.INCREASE),
                    ) { Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.product_detail_increase)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                stringResource(if (enabled) R.string.product_detail_add else R.string.product_out_of_stock),
                onAdd,
                Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(ProductDetailTestTags.ADD),
                enabled = enabled,
            )
        }
    }
    }
}
