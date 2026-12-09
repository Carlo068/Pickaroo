package com.example.pikaroo.ui.shop.view

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import com.example.pikaroo.common.ui.TonalButton
import com.example.pikaroo.common.ui.SignOutDialog
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.EmptyState
import com.example.pikaroo.common.ui.ConfirmDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.view.ModeSwitchButtons
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.orders.model.*
import com.example.pikaroo.ui.shop.model.nextShopStatus
import com.example.pikaroo.ui.shop.viewmodel.ShopOrdersState
import com.example.pikaroo.ui.shop.viewmodel.ShopOrdersViewModel
import com.example.pikaroo.common.ui.PickarooWordmark

object ShopTestTags {
    const val EMPTY = "shop_orders_empty"
    const val ERROR = "shop_orders_error"
    fun order(id: String, status: OrderStatus) = "shop_order_${id}_${status.name}"
    fun advance(id: String) = "shop_advance_$id"
}

@Composable
fun ShopHomeView(displayName: String, otherModes: List<RoleMode>, onSwitchMode: (RoleMode) -> Unit, onLogout: () -> Unit) {
    val vm: ShopOrdersViewModel = viewModel(factory = ShopOrdersViewModel.Factory)
    val state by vm.state.collectAsState()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(vm, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.poll() }
    }
    ShopOrdersContent(state, displayName, otherModes, onSwitchMode, onLogout, vm::advance, vm::retry)
}

@Composable
fun ShopOrdersContent(
    state: ShopOrdersState,
    displayName: String,
    otherModes: List<RoleMode>,
    onSwitchMode: (RoleMode) -> Unit,
    onLogout: () -> Unit,
    onAdvance: (OrderDto) -> Unit,
    onRetry: () -> Unit
) {
    var confirmPickup by remember { mutableStateOf<OrderDto?>(null) }
    confirmPickup?.let { order ->
        ConfirmDialog(
            title = stringResource(R.string.shop_confirm_pickup),
            message = stringResource(R.string.shop_confirm_pickup_message, order.number),
            confirmLabel = stringResource(R.string.shop_confirm),
            onConfirm = { confirmPickup = null; onAdvance(order) },
            onDismiss = { confirmPickup = null },
            dismissLabel = stringResource(R.string.common_return),
            destructive = false,
        )
    }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    if (confirmSignOut) {
        SignOutDialog(onConfirm = { confirmSignOut = false; onLogout() }, onDismiss = { confirmSignOut = false })
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(16.dp)) {
        PickarooWordmark()
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.shop_home_title), style = MaterialTheme.typography.headlineMedium)
        Text(displayName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        ModeSwitchButtons(otherModes, onSwitchMode)
        LinkButton(stringResource(R.string.common_logout), { confirmSignOut = true }, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(R.string.shop_orders_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        if (state.loading && state.orders.isEmpty()) ListSkeleton()
        state.error?.let {
            Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag(ShopTestTags.ERROR))
            LinkButton(stringResource(R.string.shop_refresh), onRetry)
        }
        if (!state.loading && state.error == null && state.orders.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.shop_orders_empty),
                message = stringResource(R.string.shop_orders_empty_hint),
                modifier = Modifier.testTag(ShopTestTags.EMPTY),
                actionLabel = stringResource(R.string.shop_refresh),
                onAction = onRetry,
            )
        }
        LazyColumn(Modifier.weight(1f).testTag("shop_orders_list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OrderStatus.entries.forEach { status ->
                val orders = state.orders.filter { it.status == status }
                if (orders.isNotEmpty()) {
                    item(key = status.name) {
                        val group = stringResource(if (status == OrderStatus.READY) R.string.shop_group_ready else status.labelRes(Fulfilment.PICKUP))
                        Text(stringResource(R.string.shop_group_header, group, orders.size), style = MaterialTheme.typography.titleMedium)
                    }
                    items(orders, key = { it.id }) { order ->
                        PickarooCard(Modifier.fillMaxWidth().testTag(ShopTestTags.order(order.id, order.status))) {
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.order_number, order.number), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(if (order.fulfilment == Fulfilment.PICKUP) R.string.order_fulfilment_pickup else R.string.order_fulfilment_delivery), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(order.status.labelRes(order.fulfilment)), style = MaterialTheme.typography.labelMedium)
                                order.items.forEach { Text("${it.quantity} × ${it.name}", style = MaterialTheme.typography.bodyMedium) }
                                order.delivery?.let { Text(it.address, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                                Text(stringResource(R.string.shop_order_total, localizedMxn(order.total)), style = MaterialTheme.typography.titleSmall)
                                nextShopStatus(order.status, order.fulfilment)?.let { next ->
                                    Spacer(Modifier.height(12.dp))
                                    TonalButton(
                                        stringResource(if (state.updatingId == order.id) R.string.shop_saving else when (next) {
                                            OrderStatus.ACCEPTED -> R.string.shop_action_accept
                                            OrderStatus.PREPARING -> R.string.shop_action_prepare
                                            OrderStatus.READY -> R.string.shop_action_ready
                                            else -> R.string.shop_confirm_pickup
                                        }),
                                        { if (next == OrderStatus.PICKED_UP) confirmPickup = order else onAdvance(order) },
                                        Modifier.fillMaxWidth().testTag(ShopTestTags.advance(order.id)),
                                        enabled = state.updatingId == null,
                                        loading = state.updatingId == order.id,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
