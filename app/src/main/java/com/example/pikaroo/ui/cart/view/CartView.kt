package com.example.pikaroo.ui.cart.view

import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.text.asString
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.pikaroo.ui.theme.positive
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.common_back))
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
                Text(state.error?.asString() ?: stringResource(R.string.cart_error_quote), color = MaterialTheme.colorScheme.error)
                LinkButton(stringResource(R.string.cart_refresh), onRetry)
            }
        }

        if (state.isEmpty && state.isLoading) {
            ListSkeleton(Modifier.weight(1f).padding(16.dp), message = stringResource(R.string.cart_loading_quote))
        } else if (state.isEmpty) {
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
            PickarooCard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (item.availableQuantity > 0) stringResource(R.string.cart_unavailable_quantity, item.availableQuantity)
                        else stringResource(R.string.cart_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    LinkButton(stringResource(R.string.cart_remove_unavailable), { onRemove(item.cartKey) })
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
        PrimaryButton(stringResource(R.string.cart_browse_products), onBrowse)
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
    PickarooCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = localizedMxn(item.price),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.hasDiscount) MaterialTheme.colorScheme.positive else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                color = MaterialTheme.colorScheme.positive,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag(CartTestTags.remove(item.cartKey))
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cart_remove_description, item.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuantityStepper(
                    item = item,
                    allowUnknownStock = allowUnknownStock,
                    onIncrement = onIncrement,
                    onDecrement = onDecrement
                )
                Text(
                    text = localizedMxn(item.lineTotal),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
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
        modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, PillShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onDecrement,
            modifier = Modifier.testTag(CartTestTags.decrement(item.cartKey))
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.cart_decrease_description), modifier = Modifier.size(20.dp))
        }
        Text(
            text = item.quantity.toString(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .testTag(CartTestTags.quantity(item.cartKey))
        )
        IconButton(
            onClick = onIncrement,
            enabled = item.availableQuantity?.let { item.quantity < it } ?: allowUnknownStock,
            modifier = Modifier.testTag(CartTestTags.increment(item.cartKey))
        ) {
            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cart_increase_description), modifier = Modifier.size(20.dp))
        }
    }
}

/** Order summary with the primary button. [floating] pins it to the bottom of the phone layout. */
@Composable
private fun CartSummary(state: CartUiState, onCheckout: () -> Unit, floating: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = if (floating) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SummaryRow(stringResource(R.string.cart_total), localizedMxn(state.total), CartTestTags.TOTAL, emphasized = true)
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCheckout,
                enabled = !state.isLoading && state.quoteReady && state.unavailable.isEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(CartTestTags.CHECKOUT),
                shape = PillShape,
                colors = pikarooButtonColors()
            ) {
                Text(
                    text = stringResource(R.string.cart_checkout),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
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
