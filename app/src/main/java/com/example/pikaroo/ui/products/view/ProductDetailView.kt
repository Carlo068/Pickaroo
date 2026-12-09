package com.example.pikaroo.ui.products.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.LoadingState
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.isAvailableForPurchase
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.viewmodel.ProductDetailViewModel
import com.example.pikaroo.ui.theme.PikarooOrange
import com.example.pikaroo.ui.theme.PikarooTextGray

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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(
                text = stringResource(R.string.product_detail_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        when {
            isLoading -> LoadingState(Modifier.fillMaxSize())
            error != null -> ErrorState(error, onRetry, Modifier.fillMaxSize())
            product == null && bundle == null -> EmptyState(
                title = stringResource(R.string.product_detail_not_found_title),
                message = stringResource(R.string.product_detail_not_found_message),
                modifier = Modifier.fillMaxSize().testTag(ProductDetailTestTags.NOT_FOUND),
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
fun ProductDetailContent(
    product: Product,
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val outOfStock = !isAvailableForPurchase(product.stock)
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
        ) {
            ProductImage(
                imageUrl = product.imageUrl,
                contentDescription = product.name,
                modifier = Modifier.fillMaxWidth().height(270.dp).padding(top = 8.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(product.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(ProductDetailTestTags.TITLE))
            Text(product.storeName.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = PikarooTextGray)
            Text(product.category, style = MaterialTheme.typography.bodySmall, color = PikarooTextGray)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(localizedMxn(product.price), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = PikarooOrange, modifier = Modifier.testTag(ProductDetailTestTags.PRICE))
                if (product.activeDiscountPercent > 0.0 && (product.originalPrice ?: product.price) > product.price) {
                    Text(localizedMxn(requireNotNull(product.originalPrice)), color = PikarooTextGray,
                        textDecoration = TextDecoration.LineThrough, style = MaterialTheme.typography.bodyMedium)
                    Surface(color = PikarooOrange, shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.product_detail_discount, product.activeDiscountPercent.toInt()),
                            color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp).testTag(ProductDetailTestTags.DISCOUNT))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            product.stock?.let { stock ->
                Text(
                    text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                    else stringResource(R.string.product_stock_count, stock),
                    color = if (stock <= 0) MaterialTheme.colorScheme.error else PikarooTextGray,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(ProductDetailTestTags.STOCK),
                )
            }
            if (product.stock == null) {
                Text(stringResource(R.string.product_availability_unconfirmed), color = MaterialTheme.colorScheme.error)
            }
            if (product.description.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.product_detail_description), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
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

@Composable
private fun BundleDetailContent(
    bundle: ComboDto,
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val outOfStock = !isAvailableForPurchase(bundle.availableStock)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ProductImage(
                imageUrl = bundle.imageUrl,
                contentDescription = bundle.name,
                modifier = Modifier.fillMaxWidth().height(250.dp).padding(top = 8.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(bundle.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(ProductDetailTestTags.TITLE))
            Text(bundle.shopName, style = MaterialTheme.typography.bodyMedium, color = PikarooTextGray)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(localizedMxn(bundle.price), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = PikarooOrange, modifier = Modifier.testTag(ProductDetailTestTags.PRICE))
                bundle.savings?.takeIf { it.cents > 0 }?.let { saved ->
                    Surface(color = PikarooOrange, shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.product_detail_bundle_savings, localizedMxn(saved)),
                            color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp).testTag(ProductDetailTestTags.SAVINGS))
                    }
                }
            }
            bundle.availableStock?.let { stock ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (stock <= 0) stringResource(R.string.product_out_of_stock)
                    else stringResource(R.string.product_stock_count, stock),
                    color = if (stock <= 0) MaterialTheme.colorScheme.error else PikarooTextGray,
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
            Text(stringResource(R.string.product_detail_bundle_items), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag(ProductDetailTestTags.BUNDLE_ITEMS))
            Spacer(Modifier.height(8.dp))
            bundle.items.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag(ProductDetailTestTags.bundleItem(item.productId)),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(item.imageUrl, item.productName, Modifier.size(52.dp))
                        Text(item.productName, Modifier.weight(1f).padding(horizontal = 12.dp), fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.product_detail_bundle_item_quantity, item.quantity), color = PikarooTextGray)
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
    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.product_detail_quantity), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                IconButton(
                    onClick = { onQuantityChange(quantity - 1) },
                    enabled = enabled && quantity > 1,
                    modifier = Modifier.testTag(ProductDetailTestTags.DECREASE),
                ) { Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.product_detail_decrease)) }
                Text(quantity.toString(), modifier = Modifier.testTag(ProductDetailTestTags.QUANTITY),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { onQuantityChange(quantity + 1) },
                    enabled = enabled && (maxQuantity == null || quantity < maxQuantity),
                    modifier = Modifier.testTag(ProductDetailTestTags.INCREASE),
                ) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.product_detail_increase)) }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onAdd,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag(ProductDetailTestTags.ADD),
                colors = ButtonDefaults.buttonColors(containerColor = PikarooOrange),
            ) {
                Text(stringResource(if (enabled) R.string.product_detail_add else R.string.product_out_of_stock),
                    fontWeight = FontWeight.Bold)
            }
        }
    }
}
