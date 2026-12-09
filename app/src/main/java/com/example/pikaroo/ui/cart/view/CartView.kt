package com.example.pikaroo.ui.cart.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.cart.viewmodel.CartViewModel
import com.example.pikaroo.ui.products.view.ProductImage
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.pikarooButtonColors
import com.example.pikaroo.ui.theme.Positive
import com.example.pikaroo.ui.theme.PikarooTheme
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import androidx.compose.ui.res.pluralStringResource
import kotlin.math.roundToInt

object CartTestTags {
    const val EMPTY = "cart_empty"
    const val EMPTY_ICON = "cart_empty_icon"
    const val SUBTOTAL = "cart_subtotal"
    const val DISCOUNT_TOTAL = "cart_discount_total"
    const val DELIVERY_FEE = "cart_delivery_fee"
    const val TOTAL = "cart_total"
    const val CHECKOUT = "cart_checkout"
    fun quantity(productId: String) = "cart_qty_$productId"
    fun increment(productId: String) = "cart_inc_$productId"
    fun decrement(productId: String) = "cart_dec_$productId"
    fun remove(productId: String) = "cart_remove_$productId"
}

@Composable
fun CartView(
    cartViewModel: CartViewModel,
    onBack: () -> Unit,
    onCheckout: () -> Unit
) {
    val state by cartViewModel.uiState.collectAsState()
    CartContent(
        state = state,
        onBack = onBack,
        onIncrement = cartViewModel::increment,
        onDecrement = cartViewModel::decrement,
        onRemove = cartViewModel::remove,
        onRetry = { cartViewModel.refresh(state.quoteMode ?: com.example.pikaroo.ui.order.model.DeliveryMethod.PICKUP) },
        onCheckout = onCheckout
    )
}

@Composable
fun CartContent(
    state: CartUiState,
    onBack: () -> Unit,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRetry: () -> Unit = {},
    onCheckout: () -> Unit,
    onBrowse: () -> Unit = onBack
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(
                text = stringResource(R.string.cart_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (!state.isEmpty) {
                Text(
                    text = pluralStringResource(R.plurals.cart_items_count, state.itemCount, state.itemCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
        }

        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        if (state.error != null || state.quoteError != null) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(state.error ?: state.quoteError.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.cart_refresh)) }
            }
        }

        if (state.isEmpty) {
            EmptyCart(onBrowse = onBrowse, modifier = Modifier.weight(1f))
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth >= TWO_COLUMN_MIN_WIDTH) {
                    // Tablets: items on the left, order summary in a card on the right.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Row(
                        modifier = Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        CartItemsList(
                            state = state,
                            onIncrement = onIncrement,
                            onDecrement = onDecrement,
                            onRemove = onRemove,
                            modifier = Modifier.weight(1.4f)
                        )
                        Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            CartSummary(state = state, onCheckout = onCheckout, floating = false)
                        }
                    }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        CartItemsList(
                            state = state,
                            onIncrement = onIncrement,
                            onDecrement = onDecrement,
                            onRemove = onRemove,
                            modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                        )
                        CartSummary(state = state, onCheckout = onCheckout, floating = true)
                    }
                }
            }
        }
    }
}

private val TWO_COLUMN_MIN_WIDTH = 720.dp

@Composable
private fun CartItemsList(
    state: CartUiState,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(state.items, key = { it.cartKey }) { item ->
            CartItemRow(
                item = item,
                allowUnknownStock = !state.isServerBacked,
                onIncrement = { onIncrement(item.cartKey) },
                onDecrement = { onDecrement(item.cartKey) },
                onRemove = { onRemove(item.cartKey) }
            )
        }
        items(state.unavailable, key = { "unavailable:${it.cartKey}" }) { item ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text("Unavailable: ${item.reason.replace('_', ' ').lowercase()}", color = MaterialTheme.colorScheme.error)
                    Text("Available quantity: ${item.availableQuantity}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { onRemove(item.cartKey) }) { Text(stringResource(R.string.cart_remove_unavailable)) }
                }
            }
        }
    }
}

@Composable
private fun EmptyCart(onBrowse: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag(CartTestTags.EMPTY),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(44.dp).testTag(CartTestTags.EMPTY_ICON)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.cart_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.cart_empty_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onBrowse,
            shape = PillShape,
            modifier = Modifier.height(48.dp)
        ) {
            Text(stringResource(R.string.cart_browse_products), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    allowUnknownStock: Boolean,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductImage(
                imageUrl = item.imageUrl,
                contentDescription = item.name,
                modifier = Modifier.size(80.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.secondaryContainer)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = localizedMxn(item.price),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.hasDiscount) Positive else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.hasDiscount) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.originalPrice?.let { originalPrice ->
                            Text(
                                text = localizedMxn(originalPrice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                        Text(
                            text = stringResource(R.string.product_detail_discount, item.discountPercent.roundToInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = Positive,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                QuantityStepper(
                    item = item,
                    allowUnknownStock = allowUnknownStock,
                    onIncrement = onIncrement,
                    onDecrement = onDecrement
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag(CartTestTags.remove(item.cartKey))
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cart_remove_description, item.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = localizedMxn(item.lineTotal),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun QuantityStepper(
    item: CartItem,
    allowUnknownStock: Boolean,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, PillShape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(
            onClick = onDecrement,
            background = Color.Transparent,
            modifier = Modifier.testTag(CartTestTags.decrement(item.cartKey))
        ) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cart_decrease_description), modifier = Modifier.size(16.dp))
        }
        Text(
            text = item.quantity.toString(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .testTag(CartTestTags.quantity(item.cartKey))
        )
        StepperButton(
            onClick = onIncrement,
            background = MaterialTheme.colorScheme.primary,
            enabled = item.availableQuantity?.let { item.quantity < it } ?: allowUnknownStock,
            modifier = Modifier.testTag(CartTestTags.increment(item.cartKey))
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.cart_increase_description),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StepperButton(
    onClick: () -> Unit,
    background: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Order summary with the black CTA. [floating] pins it to the bottom of the phone layout. */
@Composable
private fun CartSummary(state: CartUiState, onCheckout: () -> Unit, floating: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (floating) 8.dp else 0.dp,
        shape = if (floating) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else MaterialTheme.shapes.medium,
        border = if (floating) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(if (floating) 16.dp else 24.dp)) {
            SummaryRow(stringResource(R.string.cart_subtotal), localizedMxn(state.subtotal), CartTestTags.SUBTOTAL)
            if (state.discountTotal > com.example.pikaroo.common.money.Money.ZERO) {
                Spacer(modifier = Modifier.height(8.dp))
                SummaryRow(
                    stringResource(R.string.cart_discount_total),
                    "−${localizedMxn(state.discountTotal)}",
                    CartTestTags.DISCOUNT_TOTAL,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            SummaryRow(stringResource(R.string.cart_delivery_fee), localizedMxn(state.deliveryFee), CartTestTags.DELIVERY_FEE)
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
            SummaryRow(stringResource(R.string.cart_total), localizedMxn(state.total), CartTestTags.TOTAL, emphasized = true)
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCheckout,
                enabled = !state.isLoading && state.quoteReady && state.unavailable.isEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag(CartTestTags.CHECKOUT),
                shape = PillShape,
                colors = pikarooButtonColors()
            ) {
                Text(
                    text = stringResource(R.string.cart_checkout),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, tag: String, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            modifier = Modifier.testTag(tag),
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private val PreviewCart = CartUiState(
    items = listOf(
        CartItem("p1", "Fresh bread", 45.0, "", 2, storeId = "s1", availableQuantity = 10),
        CartItem("p2", "Whole milk 1L", 32.5, "", 1, storeId = "s1", availableQuantity = 5, originalPrice = 40.0, discountPercent = 18.75),
    ),
    quoteSubtotal = com.example.pikaroo.common.money.Money.fromMajorUnits(130.0),
    quoteDiscountTotal = com.example.pikaroo.common.money.Money.fromMajorUnits(7.5),
    quoteDeliveryFee = com.example.pikaroo.common.money.Money.fromMajorUnits(25.0),
    quoteTotal = com.example.pikaroo.common.money.Money.fromMajorUnits(147.5),
    quoteMode = com.example.pikaroo.ui.order.model.DeliveryMethod.PICKUP,
    quoteId = "q1",
)

@Preview(name = "Cart phone", widthDp = 360, heightDp = 740, showBackground = true)
@Composable
private fun CartPhonePreview() {
    PikarooTheme { CartContent(PreviewCart, {}, {}, {}, {}, onCheckout = {}) }
}

@Preview(name = "Cart tablet", widthDp = 840, heightDp = 600, showBackground = true)
@Composable
private fun CartTabletPreview() {
    PikarooTheme { CartContent(PreviewCart, {}, {}, {}, {}, onCheckout = {}) }
}

@Preview(name = "Cart empty", widthDp = 360, heightDp = 740, showBackground = true)
@Composable
private fun CartEmptyPreview() {
    PikarooTheme { CartContent(CartUiState(), {}, {}, {}, {}, onCheckout = {}) }
}
