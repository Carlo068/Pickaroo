package com.example.pikaroo.ui.order.view

import kotlinx.coroutines.launch
import com.example.pikaroo.ui.order.model.CheckoutProblem
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.annotation.StringRes
import com.example.pikaroo.common.ui.SkeletonGroup
import com.example.pikaroo.common.ui.SkeletonBox
import com.example.pikaroo.common.ui.SecondaryButton
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooWordmark
import com.example.pikaroo.common.ui.PickarooTextField
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.ConfirmDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalFoundationApi::class)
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
        ConfirmDialog(
            title = stringResource(R.string.checkout_review_title),
            message = stringResource(
                R.string.checkout_review_message,
                if (state.method == DeliveryMethod.PICKUP) pickupReviewSummary(
                    storeName = cart.storeName,
                    slotStart = state.pickupSlotStart,
                    timeZone = viewModel.pickupAvailability.timeZone,
                )
                else stringResource(R.string.checkout_review_delivery, state.address.trim()),
                localizedMxn(updatedQuoteTotal ?: state.total(cart)),
                stringResource(
                    if (state.method == DeliveryMethod.PICKUP) R.string.checkout_pay_in_store
                    else R.string.checkout_pay_on_delivery
                )
            ),
            confirmLabel = stringResource(R.string.checkout_confirm),
            onConfirm = {
                showReview = false
                if (!isSaving) onConfirmOrder?.invoke(state.copy(address = state.address.trim()))
            },
            onDismiss = { showReview = false },
            dismissLabel = stringResource(R.string.checkout_back_to_summary),
            destructive = false,
        )
    }
    val configuration = LocalConfiguration.current
    val wide = configuration.screenWidthDp >= 720
    // Landscape phones: the logo/cart row scrolls away with the content to leave room.
    val compactHeight = configuration.screenHeightDp < 480
    val problem = state.firstProblem(cart)
    val canReview = state.canReview(cart)
    val isWaiting = isSaving || cart.isLoading ||
        state.method == DeliveryMethod.PICKUP && viewModel.isLoadingPickupSlots ||
        state.method == DeliveryMethod.DELIVERY && cart.isServerBacked && viewModel.isLoadingSavedAddresses
    // The message of a blocked review goes away as soon as that problem is solved.
    var blockedBy by remember { mutableStateOf<CheckoutProblem?>(null) }
    val shownProblem = blockedBy?.takeIf { it == problem }
    val scope = rememberCoroutineScope()
    val addressFocus = remember { FocusRequester() }
    val sectionRequesters = remember { CheckoutProblem.entries.associateWith { BringIntoViewRequester() } }
    val reviewButton: @Composable () -> Unit = {
        PrimaryButton(
            text = stringResource(if (isSaving) R.string.checkout_saving else R.string.checkout_review_button),
            onClick = {
                if (problem == null) {
                    showReview = true
                } else {
                    blockedBy = problem
                    if (problem == CheckoutProblem.ADDRESS && !cart.isServerBacked) addressFocus.requestFocus()
                    scope.launch { sectionRequesters.getValue(problem).bringIntoView() }
                }
            },
            enabled = !isWaiting && (problem != null || canReview),
            loading = isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("checkout_review"),
        )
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
                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(sectionRequesters.getValue(CheckoutProblem.METHOD)).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeliveryMethodCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Storefront,
                    title = stringResource(R.string.checkout_method_pickup),
                    subtitle = if (state.method == DeliveryMethod.PICKUP) stringResource(R.string.checkout_method_selected) else stringResource(R.string.checkout_method_pickup_hint),
                    selected = state.method == DeliveryMethod.PICKUP,
                    onClick = { if (!isSaving) { viewModel.selectMethod(DeliveryMethod.PICKUP); onDeliveryMethodSelected(DeliveryMethod.PICKUP) } }
                )
                DeliveryMethodCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.LocalShipping,
                    title = stringResource(R.string.checkout_method_delivery),
                    subtitle = if (state.method == DeliveryMethod.DELIVERY) stringResource(R.string.checkout_method_selected) else stringResource(R.string.checkout_method_delivery_hint),
                    selected = state.method == DeliveryMethod.DELIVERY,
                    onClick = { if (!isSaving) { viewModel.selectMethod(DeliveryMethod.DELIVERY); onDeliveryMethodSelected(DeliveryMethod.DELIVERY) } }
                )
            }
            if (shownProblem == CheckoutProblem.METHOD) ProblemText(R.string.checkout_method_required)
        }
        Spacer(Modifier.height(16.dp))

        if (state.method != null) SectionCard {
            if (state.method == DeliveryMethod.PICKUP) {
                Text(stringResource(R.string.checkout_pickup_info), style = MaterialTheme.typography.bodyLarge)
                if (state.pickupSlotRequired) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.checkout_pickup_slots_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.bringIntoViewRequester(sectionRequesters.getValue(CheckoutProblem.PICKUP_SLOT))
                    )
                    if (shownProblem == CheckoutProblem.PICKUP_SLOT) ProblemText(R.string.checkout_pickup_slot_required)
                    when {
                        viewModel.isLoadingPickupSlots -> RowsSkeleton(stringResource(R.string.checkout_pickup_slots_loading))
                        viewModel.pickupSlotsFailed -> {
                            Text(stringResource(R.string.checkout_pickup_slots_error), color = MaterialTheme.colorScheme.error)
                            LinkButton(stringResource(R.string.common_retry), { viewModel.refreshPickupSlots(clearSelection = true) })
                        }
                        viewModel.pickupAvailability.slots.isEmpty() -> Text(
                            stringResource(R.string.checkout_pickup_slots_empty),
                            modifier = Modifier.testTag("pickup_slots_empty"),
                        )
                        else -> viewModel.pickupAvailability.slots.forEachIndexed { index, slot ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .testTag("pickup_slot_$index")
                                    .selectable(
                                        selected = state.pickupSlotStart == slot.startsAt,
                                        enabled = slot.available,
                                        role = Role.RadioButton,
                                    ) { viewModel.selectPickupSlot(slot) }
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RadioButton(
                                    selected = state.pickupSlotStart == slot.startsAt,
                                    enabled = slot.available,
                                    onClick = null,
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
                    Text(
                        stringResource(R.string.address_checkout_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.bringIntoViewRequester(sectionRequesters.getValue(CheckoutProblem.ADDRESS))
                    )
                    if (shownProblem == CheckoutProblem.ADDRESS) ProblemText(R.string.checkout_address_required)
                    when {
                        viewModel.isLoadingSavedAddresses && viewModel.savedAddresses.isEmpty() -> RowsSkeleton(stringResource(R.string.common_loading), Modifier.testTag("checkout_addresses_loading"))
                        viewModel.savedAddressesFailed -> {
                            Text(stringResource(R.string.address_error_load), color = MaterialTheme.colorScheme.error)
                            LinkButton(stringResource(R.string.common_retry), viewModel::refreshSavedAddresses)
                        }
                        viewModel.savedAddresses.isEmpty() -> {
                            Text(stringResource(R.string.address_checkout_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("checkout_addresses_empty"))
                            SecondaryButton(stringResource(R.string.address_add_title), onManageAddresses)
                        }
                        else -> {
                            viewModel.savedAddresses.forEach { address ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_address_${address.id}").selectable(
                                        selected = state.addressId == address.id,
                                        enabled = !isSaving,
                                        role = Role.RadioButton,
                                    ) { viewModel.selectSavedAddress(address) }.heightIn(min = 56.dp).padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    RadioButton(selected = state.addressId == address.id, enabled = !isSaving, onClick = null)
                                    Column {
                                        Text(address.label, style = MaterialTheme.typography.titleSmall)
                                        Text(address.displayAddress, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            LinkButton(stringResource(R.string.address_book_title), onManageAddresses, enabled = !isSaving)
                        }
                    }
                } else {
                    PickarooTextField(
                        value = state.address,
                        enabled = !isSaving,
                        onValueChange = viewModel::updateAddress,
                        label = stringResource(R.string.checkout_address_label),
                        error = if (shownProblem == CheckoutProblem.ADDRESS) UiText.Res(R.string.checkout_address_required) else null,
                        hint = stringResource(R.string.checkout_address_hint),
                        singleLine = false,
                        minLines = 2,
                        keyboardOptions = KeyboardOptions.Default,
                        modifier = Modifier.focusRequester(addressFocus)
                            .bringIntoViewRequester(sectionRequesters.getValue(CheckoutProblem.ADDRESS))
                            .testTag("checkout_address")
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
                Icon(Icons.Outlined.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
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
            // Empty cart: centred empty state with the primary button.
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
                    PrimaryButton(
                        stringResource(R.string.checkout_browse_products),
                        onBrowseProducts,
                        Modifier.testTag("checkout_browse_products"),
                    )
                }
            }
        } else SectionCard {
            Text(stringResource(R.string.checkout_summary_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            cart.items.forEach { item ->
                Text("${item.quantity} × ${item.name} · ${localizedMxn(item.lineTotal)}", style = MaterialTheme.typography.bodyLarge)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text(stringResource(R.string.checkout_subtotal_line, localizedMxn(cart.subtotal)), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.checkout_delivery_line, localizedMxn(state.deliveryFee(cart))), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.checkout_total_line, localizedMxn(state.total(cart))),
                modifier = Modifier.testTag("checkout_total"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            if (cart.isQuotePending(state.method)) {
                Text(stringResource(R.string.cart_loading_quote), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (cart.quoteError != null) Text(stringResource(R.string.cart_error_quote), color = MaterialTheme.colorScheme.error)
            if (wide) {
                Spacer(Modifier.height(16.dp))
                reviewButton()
            }
        }
    }
    val footer: @Composable ColumnScope.() -> Unit = {
        saveError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("checkout_save_error")) }
        onLookupOrder?.let { open ->
            LinkButton(stringResource(R.string.checkout_lookup_qr), open, enabled = !isSaving)
        }
        onOpenLastOrder?.let { open ->
            LinkButton(stringResource(R.string.checkout_last_order), open, enabled = !isSaving)
        }
    }

    val topRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (compactHeight) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickarooWordmark()
                Spacer(modifier = Modifier.weight(1f))
                CartIconButton(itemCount = cartItemCount, onClick = onOpenCart)
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { if (!compactHeight) topRow() },
        bottomBar = {
            if (!wide && !cart.isEmpty) {
                // Sticky bottom bar with the single primary action.
                Surface(color = MaterialTheme.colorScheme.surface) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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

@Composable
private fun ProblemText(@StringRes message: Int) {
    Text(
        stringResource(message),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("checkout_problem")
    )
}

@Composable
private fun RowsSkeleton(message: String, modifier: Modifier = Modifier) {
    SkeletonGroup(modifier.fillMaxWidth().padding(top = 12.dp), message) {
        repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(40.dp)) }
    }
}

/** 16dp bordered card used for every checkout section. */
@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    PickarooCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

// Review-dialog pickup line: the cart's own store and the chosen slot; a missing part is left out, never invented.
@Composable
private fun pickupReviewSummary(storeName: String?, slotStart: String?, timeZone: String): String {
    val store = storeName?.trim()?.takeIf { it.isNotEmpty() }
    val time = slotStart?.takeIf { it.isNotBlank() }?.let { formatPickupSlot(it, timeZone) }
    return when {
        store != null && time != null -> stringResource(R.string.checkout_review_pickup_store_time, store, time)
        store != null -> stringResource(R.string.checkout_review_pickup_store, store)
        time != null -> stringResource(R.string.checkout_review_pickup_time, time)
        else -> stringResource(R.string.checkout_review_pickup)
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
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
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
