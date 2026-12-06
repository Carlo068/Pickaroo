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
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.cart.model.formatPrice
import com.example.pikaroo.ui.cart.viewmodel.CartViewModel
import com.example.pikaroo.ui.theme.PikarooBackground
import com.example.pikaroo.ui.theme.PikarooLightOrange
import com.example.pikaroo.ui.theme.PikarooOrange
import com.example.pikaroo.ui.theme.PikarooTextGray
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import androidx.compose.ui.res.pluralStringResource
import kotlin.math.roundToInt

object CartTestTags {
    const val EMPTY = "cart_empty"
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
    onCheckout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PikarooBackground)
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
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.weight(1f)
            )
            if (!state.isEmpty) {
                Text(
                    text = pluralStringResource(R.plurals.cart_items_count, state.itemCount, state.itemCount),
                    fontSize = 14.sp,
                    color = PikarooTextGray,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
        }

        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.error != null || state.quoteError != null) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(state.error ?: state.quoteError.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.cart_refresh)) }
            }
        }

        if (state.isEmpty) {
            EmptyCart(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold)
                            Text("Unavailable: ${item.reason.replace('_', ' ').lowercase()}", color = PikarooTextGray)
                            Text("Available quantity: ${item.availableQuantity}", color = PikarooTextGray)
                            TextButton(onClick = { onRemove(item.cartKey) }) { Text(stringResource(R.string.cart_remove_unavailable)) }
                        }
                    }
                }
            }
            CartSummary(state = state, onCheckout = onCheckout)
        }
    }
}

@Composable
private fun EmptyCart(modifier: Modifier = Modifier) {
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
                .background(PikarooLightOrange, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ShoppingBag,
                contentDescription = null,
                tint = PikarooOrange,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.cart_empty_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.cart_empty_subtitle),
            fontSize = 14.sp,
            color = PikarooTextGray
        )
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFEEEEEE))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF5F5F5))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatPrice(item.price),
                    fontSize = 13.sp,
                    color = if (item.hasDiscount) PikarooOrange else PikarooTextGray,
                )
                if (item.hasDiscount) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.originalPrice?.let { originalPrice ->
                            Text(
                                text = formatPrice(originalPrice),
                                fontSize = 12.sp,
                                color = PikarooTextGray,
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                        Text(
                            text = stringResource(R.string.product_detail_discount, item.discountPercent.roundToInt()),
                            fontSize = 12.sp,
                            color = PikarooOrange,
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
                        tint = Color(0xFFE57373)
                    )
                }
                Text(
                    text = formatPrice(item.lineTotal),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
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
            .background(Color(0xFFF5F5F5), RoundedCornerShape(20.dp))
            .padding(horizontal = 4.dp),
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
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .testTag(CartTestTags.quantity(item.cartKey))
        )
        StepperButton(
            onClick = onIncrement,
            background = PikarooOrange,
            enabled = item.availableQuantity?.let { item.quantity < it } ?: allowUnknownStock,
            modifier = Modifier.testTag(CartTestTags.increment(item.cartKey))
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.cart_increase_description),
                tint = Color.White,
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
            .size(32.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun CartSummary(state: CartUiState, onCheckout: () -> Unit) {
    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SummaryRow(stringResource(R.string.cart_subtotal), formatPrice(state.subtotal), CartTestTags.SUBTOTAL)
            if (state.discountTotal > com.example.pikaroo.common.money.Money.ZERO) {
                Spacer(modifier = Modifier.height(8.dp))
                SummaryRow(
                    stringResource(R.string.cart_discount_total),
                    "−${formatPrice(state.discountTotal)}",
                    CartTestTags.DISCOUNT_TOTAL,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            SummaryRow(stringResource(R.string.cart_delivery_fee), formatPrice(state.deliveryFee), CartTestTags.DELIVERY_FEE)
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF0F0F0))
            SummaryRow(stringResource(R.string.cart_total), formatPrice(state.total), CartTestTags.TOTAL, emphasized = true)
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCheckout,
                enabled = !state.isLoading && state.quoteReady && state.unavailable.isEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag(CartTestTags.CHECKOUT),
                colors = ButtonDefaults.buttonColors(containerColor = PikarooOrange),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.cart_checkout),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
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
            fontSize = if (emphasized) 18.sp else 15.sp,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) Color.Black else PikarooTextGray
        )
        Text(
            text = value,
            modifier = Modifier.testTag(tag),
            fontSize = if (emphasized) 18.sp else 15.sp,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
            color = Color.Black
        )
    }
}
