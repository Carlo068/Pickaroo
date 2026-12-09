package com.example.pikaroo.ui.order.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import com.example.pikaroo.ui.theme.PillShape
import com.example.pikaroo.ui.theme.pikarooButtonColors
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.common.formatting.localizedDateTime
import com.example.pikaroo.ui.cart.view.CartIconButton
import com.example.pikaroo.ui.theme.PikarooTheme
import com.example.pikaroo.ui.order.viewmodel.OrderViewModel
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.text.asString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderView(
    cartItemCount: Int = 0,
    cart: CartUiState = CartUiState(),
    isSaving: Boolean = false,
    saveError: UiText? = null,
    pickupSlotConflict: Boolean = false,
    updatedQuoteTotal: Money? = null,
    onLookupOrder: (() -> Unit)? = null,
    onOpenLastOrder: (() -> Unit)? = null,
    onConfirmOrder: ((OrderState) -> Unit)? = null,
    onDeliveryMethodSelected: (DeliveryMethod) -> Unit = {},
    onOpenCart: () -> Unit = {},
    onBrowseProducts: () -> Unit = {},
    onManageAddresses: () -> Unit = {},
    viewModel: OrderViewModel = viewModel(factory = OrderViewModel.Factory)
) {
    val state = viewModel.state
    LaunchedEffect(pickupSlotConflict) {
        if (pickupSlotConflict) viewModel.refreshPickupSlots(clearSelection = true)
    }
    // Items added after the method was chosen are quoted for PICKUP by default; re-quote for the selected method.
    LaunchedEffect(state.method, cart.isEmpty, cart.quoteMode) {
        val method = state.method
        if (method != null && cart.needsQuote(method) && !cart.isLoading) onDeliveryMethodSelected(method)
    }
    var showReview by rememberSaveable { mutableStateOf(false) }
    if (showReview && state.canReview(cart)) {
        AlertDialog(
            onDismissRequest = { showReview = false },
            title = { Text(stringResource(R.string.checkout_review_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.checkout_review_message,
                        if (state.method == DeliveryMethod.PICKUP) stringResource(R.string.checkout_review_pickup)
                        else stringResource(R.string.checkout_review_delivery, state.address.trim()),
                        localizedMxn(updatedQuoteTotal ?: state.total(cart)),
                        stringResource(
                            if (state.method == DeliveryMethod.PICKUP) R.string.checkout_pay_in_store
                            else R.string.checkout_pay_on_delivery
                        )
                    )
                )
            },
            confirmButton = {
                if (onConfirmOrder != null) {
                    TextButton(onClick = {
                        showReview = false
                        if (!isSaving) onConfirmOrder(state.copy(address = state.address.trim()))
                    }) { Text(stringResource(R.string.checkout_confirm)) }
                } else {
                    TextButton(onClick = { showReview = false }) { Text(stringResource(R.string.checkout_back_to_summary)) }
                }
            }
        )
    }
    val configuration = LocalConfiguration.current
    val wide = configuration.screenWidthDp >= 720
    // Landscape phones: the search/cart row scrolls away with the content to leave room.
    val compactHeight = configuration.screenHeightDp < 480
    val canReview = !isSaving && state.canReview(cart) && cart.quoteReady && (!cart.isServerBacked || cart.quoteMode == state.method)
    val reviewButton: @Composable () -> Unit = {
        Button(
            onClick = { showReview = true },
            enabled = canReview,
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("checkout_review"),
            shape = PillShape,
            colors = pikarooButtonColors()
        ) {
            Text(
                if (isSaving) stringResource(R.string.checkout_saving) else stringResource(R.string.checkout_review_button),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
    val sections: @Composable ColumnScope.() -> Unit = {
        Text(
            text = stringResource(R.string.checkout_method_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.checkout_method_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(20.dp))

        SectionCard {
            Text(
                text = stringResource(R.string.checkout_method_select),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeliveryMethodCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Storefront,
                    title = stringResource(R.string.checkout_method_pickup),
                    subtitle = if (state.method == DeliveryMethod.PICKUP) stringResource(R.string.checkout_method_selected) else stringResource(R.string.checkout_method_pickup_hint),
                    selected = state.method == DeliveryMethod.PICKUP,
                    onClick = { if (!isSaving) { viewModel.selectMethod(DeliveryMethod.PICKUP); onDeliveryMethodSelected(DeliveryMethod.PICKUP) } }
                )
                DeliveryMethodCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.LocalShipping,
                    title = stringResource(R.string.checkout_method_delivery),
                    subtitle = if (state.method == DeliveryMethod.DELIVERY) stringResource(R.string.checkout_method_selected) else stringResource(R.string.checkout_method_delivery_hint),
                    selected = state.method == DeliveryMethod.DELIVERY,
                    onClick = { if (!isSaving) { viewModel.selectMethod(DeliveryMethod.DELIVERY); onDeliveryMethodSelected(DeliveryMethod.DELIVERY) } }
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        if (state.method != null) SectionCard {
            if (state.method == DeliveryMethod.PICKUP) {
                Text(stringResource(R.string.checkout_pickup_info), style = MaterialTheme.typography.bodyLarge)
                if (state.pickupSlotRequired) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.checkout_pickup_slots_title), style = MaterialTheme.typography.titleLarge)
                    when {
                        viewModel.isLoadingPickupSlots -> Text(stringResource(R.string.checkout_pickup_slots_loading))
                        viewModel.pickupSlotsFailed -> {
                            Text(stringResource(R.string.checkout_pickup_slots_error), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { viewModel.refreshPickupSlots(clearSelection = true) }) {
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                        viewModel.pickupAvailability.slots.isEmpty() -> Text(
                            stringResource(R.string.checkout_pickup_slots_empty),
                            modifier = Modifier.testTag("pickup_slots_empty"),
                        )
                        else -> viewModel.pickupAvailability.slots.forEachIndexed { index, slot ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .testTag("pickup_slot_$index")
                                    .clickable(enabled = slot.available) { viewModel.selectPickupSlot(slot) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = state.pickupSlotStart == slot.startsAt,
                                    enabled = slot.available,
                                    onClick = { viewModel.selectPickupSlot(slot) },
                                )
                                Column {
                                    Text(formatPickupSlot(slot.startsAt, viewModel.pickupAvailability.timeZone), color = if (slot.available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        stringResource(R.string.checkout_pickup_slot_remaining, slot.remaining),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (slot.available) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.method == DeliveryMethod.DELIVERY) {
                if (cart.isServerBacked) {
                    Text(stringResource(R.string.address_checkout_title), style = MaterialTheme.typography.titleLarge)
                    when {
                        viewModel.isLoadingSavedAddresses && viewModel.savedAddresses.isEmpty() -> LinearProgressIndicator(Modifier.fillMaxWidth().testTag("checkout_addresses_loading"), color = MaterialTheme.colorScheme.primary)
                        viewModel.savedAddressesFailed -> {
                            Text(stringResource(R.string.address_error_load), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = viewModel::refreshSavedAddresses) { Text(stringResource(R.string.common_retry)) }
                        }
                        viewModel.savedAddresses.isEmpty() -> {
                            Text(stringResource(R.string.address_checkout_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("checkout_addresses_empty"))
                            TextButton(onClick = onManageAddresses) { Text(stringResource(R.string.address_add_title)) }
                        }
                        else -> {
                            viewModel.savedAddresses.forEach { address ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_address_${address.id}").clickable(enabled = !isSaving) { viewModel.selectSavedAddress(address) }.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = state.addressId == address.id, enabled = !isSaving, onClick = { viewModel.selectSavedAddress(address) })
                                    Column {
                                        Text(address.label, style = MaterialTheme.typography.titleSmall)
                                        Text(address.displayAddress, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            TextButton(onClick = onManageAddresses, enabled = !isSaving) { Text(stringResource(R.string.address_book_title)) }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = state.address,
                        enabled = !isSaving,
                        onValueChange = viewModel::updateAddress,
                        label = { Text(stringResource(R.string.checkout_address_label)) },
                        placeholder = { Text(stringResource(R.string.checkout_address_placeholder)) },
                        supportingText = {
                            Text(if (state.address.isBlank()) stringResource(R.string.checkout_address_required) else stringResource(R.string.checkout_address_hint))
                        },
                        isError = state.address.isNotEmpty() && state.address.isBlank(),
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_address")
                    )
                }
            }
        }
        if (state.method != null) Spacer(Modifier.height(16.dp))

        // Payment method slot: cash only for now, card arrives with PIC-168.
        SectionCard {
            Text(stringResource(R.string.checkout_payment_method_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                Text(
                    stringResource(
                        when (state.method) {
                            DeliveryMethod.PICKUP -> R.string.checkout_pickup_payment
                            DeliveryMethod.DELIVERY -> R.string.checkout_delivery_payment
                            null -> R.string.checkout_payment_choose_method
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    val summary: @Composable () -> Unit = {
        if (cart.isEmpty) {
            // Empty cart: centred empty state with the black "Browse products" pill.
            SectionCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.checkout_cart_empty),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("checkout_empty")
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.cart_empty_subtitle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onBrowseProducts,
                        shape = PillShape,
                        modifier = Modifier.height(48.dp).testTag("checkout_browse_products")
                    ) { Text(stringResource(R.string.checkout_browse_products), style = MaterialTheme.typography.labelLarge) }
                }
            }
        } else SectionCard(highlight = true) {
            Text(stringResource(R.string.checkout_summary_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            cart.items.forEach { item ->
                Text("${item.quantity} × ${item.name} · ${localizedMxn(item.lineTotal)}", style = MaterialTheme.typography.bodyLarge)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
            Text(stringResource(R.string.checkout_subtotal_line, localizedMxn(cart.subtotal)), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.checkout_delivery_line, localizedMxn(state.deliveryFee(cart))), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.checkout_total_line, localizedMxn(state.total(cart))),
                modifier = Modifier.testTag("checkout_total"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            if (cart.isQuotePending(state.method)) {
                Text(stringResource(R.string.cart_loading_quote), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (cart.quoteError != null) Text(cart.quoteError, color = MaterialTheme.colorScheme.error)
            if (wide) {
                Spacer(Modifier.height(16.dp))
                reviewButton()
            }
        }
    }
    val footer: @Composable ColumnScope.() -> Unit = {
        saveError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("checkout_save_error")) }
        onLookupOrder?.let { open ->
            TextButton(onClick = open, enabled = !isSaving) { Text(stringResource(R.string.checkout_lookup_qr)) }
        }
        onOpenLastOrder?.let { open ->
            TextButton(onClick = open, enabled = !isSaving) { Text(stringResource(R.string.checkout_last_order)) }
        }
    }

    val topRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (compactHeight) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = "",
                    onValueChange = {},
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    placeholder = { Text(stringResource(R.string.checkout_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = PillShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                CartIconButton(itemCount = cartItemCount, onClick = onOpenCart)
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { if (!compactHeight) topRow() },
        bottomBar = {
            if (!wide && !cart.isEmpty) {
                // Sticky bottom bar with the single black primary action.
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                    Box(Modifier.fillMaxWidth().padding(16.dp)) { reviewButton() }
                }
            }
        }
    ) { paddingValues ->
        if (wide) {
            Column(
                modifier = Modifier.fillMaxSize().padding(paddingValues).imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Row(
                modifier = Modifier
                    .widthIn(max = 1000.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
              ) {
                Column(Modifier.weight(1.4f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    if (compactHeight) topRow()
                    sections()
                    footer()
                    Spacer(Modifier.height(24.dp))
                }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Spacer(Modifier.height(4.dp))
                    summary()
                    Spacer(Modifier.height(24.dp))
                }
              }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                if (compactHeight) topRow()
                Column(Modifier.padding(horizontal = 16.dp)) {
                    sections()
                    summary()
                    footer()
                    // Clear the sticky CTA bar so the last link is fully reachable.
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

/** 16dp bordered card used for every checkout section; [highlight] tints the order summary. */
@Composable
private fun SectionCard(highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (highlight) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun formatPickupSlot(value: String, timeZone: String): String =
    localizedDateTime(value, timeZone) ?: value

@Composable
fun DeliveryMethodCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.padding(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Preview(name = "Checkout phone", widthDp = 360, heightDp = 740, showBackground = true)
@Composable
fun OrderViewPreview() {
    PikarooTheme {
        OrderView()
    }
}

@Preview(name = "Checkout tablet", widthDp = 840, heightDp = 600, showBackground = true)
@Composable
fun OrderViewTabletPreview() {
    PikarooTheme {
        OrderView()
    }
}
