package com.example.pikaroo.ui.driver.view

import com.example.pikaroo.ui.theme.positive
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.Icons
import com.example.pikaroo.common.ui.TonalButton
import com.example.pikaroo.common.ui.SignOutDialog
import com.example.pikaroo.common.ui.SecondaryButton
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.LinkButton
import com.example.pikaroo.common.ui.EmptyState
import androidx.compose.material3.MaterialTheme
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.BuildConfig
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.view.ModeSwitchButtons
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.driver.location.DeliveryTrackingService
import com.example.pikaroo.ui.driver.location.LocationMode
import com.example.pikaroo.ui.driver.location.toMapPoint
import com.example.pikaroo.ui.driver.model.AvailableOrderDto
import com.example.pikaroo.ui.driver.viewmodel.DriverHomeState
import com.example.pikaroo.ui.driver.viewmodel.DriverHomeViewModel
import com.example.pikaroo.ui.orders.model.MapPoint
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus
import com.example.pikaroo.ui.orders.model.labelRes
import com.example.pikaroo.ui.orders.view.OsmMapView
import com.example.pikaroo.ui.orders.view.formatTime
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.text.asString
import com.example.pikaroo.common.ui.PickarooWordmark

object DriverTestTags {
    const val ONLINE_SWITCH = "driver_online_switch"
    const val EMPTY = "driver_empty"
    const val OFFLINE = "driver_offline"
    const val MESSAGE = "driver_message"
    const val MESSAGE_DISMISS = "driver_message_dismiss"
    const val EARNINGS = "driver_earnings_summary"
    const val HISTORY = "driver_history"
    const val ERROR = "driver_error"
    const val PICKUP_BUTTON = "driver_pickup_button"
    const val DELIVER_BUTTON = "driver_deliver_button"
    const val TRACKING_ACTIVE = "driver_tracking_active"
    const val LOCATION_PERMISSION = "driver_location_permission"
    const val LOCATION_PERMISSION_BUTTON = "driver_location_permission_button"
    const val SIMULATE_SWITCH = "driver_simulate_switch"
    fun available(orderId: String) = "driver_available_$orderId"
    fun accept(orderId: String) = "driver_accept_$orderId"
    fun current(orderId: String) = "driver_current_$orderId"
}

/** Lo relativo a compartir la ubicación, ya resuelto para dibujar. */
data class DriverTrackingUi(
    val isSharing: Boolean = false,
    val needsPermission: Boolean = false,
    val simulate: Boolean = false,
    val showSimulateToggle: Boolean = false,
    val driverPosition: MapPoint? = null
)

private fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private fun requestedPermissions(): Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

@Composable
fun DriverHomeView(
    displayName: String,
    otherModes: List<RoleMode>,
    onSwitchMode: (RoleMode) -> Unit,
    onLogout: () -> Unit
) {
    val viewModel: DriverHomeViewModel = viewModel(factory = DriverHomeViewModel.Factory)
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val container = context.appContainer()
    val trackingState by container.driverTracking.state.collectAsState()
    val mode by container.driverLocationPreferences.mode.collectAsState()

    var hasPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = hasLocationPermission(context)
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.poll() }
    }

    val activeOrderId = state.current
        ?.takeIf { it.status == OrderStatus.DRIVER_ASSIGNED || it.status == OrderStatus.OUT_FOR_DELIVERY }
        ?.id

    // El servicio comparte la ubicación mientras haya una entrega en curso, también con la app en segundo plano.
    LaunchedEffect(activeOrderId, hasPermission, mode, state.isLoading) {
        when {
            activeOrderId != null && hasPermission -> DeliveryTrackingService.start(context, activeOrderId)
            activeOrderId == null && !state.isLoading -> DeliveryTrackingService.stop(context)
        }
    }

    val tracking = DriverTrackingUi(
        isSharing = trackingState.isActive && trackingState.orderId == activeOrderId,
        needsPermission = activeOrderId != null && !hasPermission,
        simulate = mode == LocationMode.SIMULATED,
        showSimulateToggle = BuildConfig.DEBUG,
        driverPosition = trackingState.lastFix
            ?.takeIf { activeOrderId != null && trackingState.orderId == activeOrderId }
            ?.toMapPoint()
    )

    DriverHomeContent(
        state = state,
        displayName = displayName,
        otherModes = otherModes,
        onSwitchMode = onSwitchMode,
        onLogout = onLogout,
        onOnlineChange = viewModel::setOnline,
        onAccept = viewModel::accept,
        onPickup = viewModel::pickUp,
        onDeliver = viewModel::deliver,
        onDismissMessage = viewModel::dismissMessage,
        onLoadMoreHistory = viewModel::loadMoreHistory,
        tracking = tracking,
        onRequestPermission = { permissionLauncher.launch(requestedPermissions()) },
        onSimulateChange = { container.driverLocationPreferences.setMode(if (it) LocationMode.SIMULATED else LocationMode.GPS) }
    )
}

@Composable
fun DriverHomeContent(
    state: DriverHomeState,
    displayName: String,
    otherModes: List<RoleMode>,
    onSwitchMode: (RoleMode) -> Unit,
    onLogout: () -> Unit,
    onOnlineChange: (Boolean) -> Unit,
    onAccept: (String) -> Unit,
    onPickup: () -> Unit,
    onDeliver: () -> Unit,
    onDismissMessage: () -> Unit,
    onLoadMoreHistory: () -> Unit = {},
    tracking: DriverTrackingUi = DriverTrackingUi(),
    onRequestPermission: () -> Unit = {},
    onSimulateChange: (Boolean) -> Unit = {}
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    if (confirmSignOut) {
        SignOutDialog(onConfirm = { confirmSignOut = false; onLogout() }, onDismiss = { confirmSignOut = false })
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Header(displayName, state.isOnline, onOnlineChange, tracking, onSimulateChange) }

        state.message?.let { message ->
            item { MessageCard(message, onDismissMessage) }
        }
        state.error?.let { error ->
            item { Text(error.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag(DriverTestTags.ERROR)) }
        }

        when {
            state.current != null -> item {
                CurrentDeliveryCard(state.current, state.acting, onPickup, onDeliver, tracking, onRequestPermission)
            }

            !state.isOnline -> item {
                EmptyState(
                    title = stringResource(R.string.driver_offline_title),
                    message = stringResource(R.string.driver_offline_hint),
                    modifier = Modifier.testTag(DriverTestTags.OFFLINE),
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = stringResource(R.string.driver_go_online),
                    onAction = { onOnlineChange(true) },
                )
            }

            state.isLoading -> item { ListSkeleton(rows = 2) }

            state.available.isEmpty() -> item {
                EmptyState(
                    title = stringResource(R.string.driver_no_orders),
                    message = stringResource(R.string.driver_no_orders_hint),
                    modifier = Modifier.testTag(DriverTestTags.EMPTY),
                )
            }

            else -> items(state.available, key = { it.id }) { order ->
                AvailableOrderCard(
                    order = order,
                    busy = state.acceptingId != null,
                    accepting = state.acceptingId == order.id,
                    onAccept = { onAccept(order.id) }
                )
            }
        }

        item {
            PickarooCard(Modifier.fillMaxWidth().testTag(DriverTestTags.EARNINGS)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.driver_history_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.driver_history_total, localizedMxn(state.earningsCents / 100.0)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.driver_history_count, state.deliveredCount), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.history.isEmpty() && !state.historyLoading) {
            item {
                EmptyState(
                    title = stringResource(R.string.driver_history_empty_title),
                    message = stringResource(R.string.driver_history_empty),
                    modifier = Modifier.testTag(DriverTestTags.HISTORY),
                    icon = Icons.Outlined.History,
                )
            }
        } else {
            items(state.history, key = { "history_${it.id}" }) { order ->
                PickarooCard(Modifier.fillMaxWidth().testTag(DriverTestTags.HISTORY)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("#${order.number}", fontWeight = FontWeight.Bold)
                            Text(stringResource(order.status.labelRes(order.fulfilment)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            Text(formatTime(order.createdAt).orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(localizedMxn(if (order.status == OrderStatus.DELIVERED) order.deliveryFee else 0.0), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (state.historyLoading) item {
            ListSkeleton(rows = 2)
        }
        state.historyError?.let { error ->
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(error.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    LinkButton(stringResource(R.string.driver_history_retry), onLoadMoreHistory)
                }
            }
        }
        if (state.historyHasMore && state.history.isNotEmpty() && !state.historyLoading) item {
            LinkButton(stringResource(R.string.driver_history_load_more), onLoadMoreHistory, Modifier.fillMaxWidth())
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            ModeSwitchButtons(modes = otherModes, onSwitch = onSwitchMode)
            Spacer(modifier = Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.common_logout), { confirmSignOut = true }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Header(
    displayName: String,
    isOnline: Boolean,
    onOnlineChange: (Boolean) -> Unit,
    tracking: DriverTrackingUi,
    onSimulateChange: (Boolean) -> Unit
) {
    Column {
        PickarooWordmark()
        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.driver_mode_title), style = MaterialTheme.typography.headlineSmall)
        Text(displayName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.driver_available), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(
                checked = isOnline,
                onCheckedChange = onOnlineChange,
                modifier = Modifier.testTag(DriverTestTags.ONLINE_SWITCH)
            )
        }
        if (tracking.showSimulateToggle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.driver_simulate_route), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(
                    checked = tracking.simulate,
                    onCheckedChange = onSimulateChange,
                    modifier = Modifier.testTag(DriverTestTags.SIMULATE_SWITCH)
                )
            }
        }
    }
}

@Composable
private fun MessageCard(message: UiText, onDismiss: () -> Unit) {
    PickarooCard(Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message.asString(), modifier = Modifier.weight(1f).padding(vertical = 12.dp).testTag(DriverTestTags.MESSAGE), style = MaterialTheme.typography.bodyMedium)
            LinkButton(stringResource(R.string.driver_message_dismiss), onDismiss, Modifier.testTag(DriverTestTags.MESSAGE_DISMISS))
        }
    }
}

@Composable
private fun AvailableOrderCard(order: AvailableOrderDto, busy: Boolean, accepting: Boolean, onAccept: () -> Unit) {
    PickarooCard(Modifier.fillMaxWidth().testTag(DriverTestTags.available(order.id))) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.order_number, order.number), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.driver_earnings, localizedMxn(order.deliveryFee)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.driver_pickup_at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${order.shop.name} · ${order.shop.address}", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.driver_deliver_to), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(order.delivery.address, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(pluralStringResource(R.plurals.driver_items_count, order.itemsCount, order.itemsCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            TonalButton(
                stringResource(if (accepting) R.string.driver_accepting else R.string.driver_accept),
                onAccept,
                Modifier.fillMaxWidth().testTag(DriverTestTags.accept(order.id)),
                enabled = !busy,
                loading = accepting,
            )
        }
    }
}

@Composable
private fun CurrentDeliveryCard(
    order: OrderDto,
    acting: Boolean,
    onPickup: () -> Unit,
    onDeliver: () -> Unit,
    tracking: DriverTrackingUi,
    onRequestPermission: () -> Unit
) {
    val goingToShop = order.status == OrderStatus.DRIVER_ASSIGNED
    val shop = order.shop
    val destination = order.delivery

    PickarooCard(Modifier.fillMaxWidth().testTag(DriverTestTags.current(order.id))) {
        Column {
            if (shop != null && destination?.lat != null && destination.lng != null) {
                OsmMapView(
                    shop = MapPoint(shop.lat, shop.lng),
                    destination = MapPoint(destination.lat, destination.lng),
                    driver = tracking.driverPosition,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )
            }
            Column(modifier = Modifier.padding(16.dp)) {
                if (tracking.needsPermission) {
                    LocationPermissionPrompt(onRequestPermission)
                    Spacer(modifier = Modifier.height(12.dp))
                } else if (tracking.isSharing) {
                    SharingIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(stringResource(R.string.driver_current_delivery), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.order_number, order.number), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(order.status.labelRes(order.fulfilment)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(if (goingToShop) R.string.driver_go_to_shop else R.string.driver_deliver_at),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (goingToShop) shop?.let { "${it.name} · ${it.address}" }.orEmpty() else destination?.address.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = stringResource(
                        when {
                            acting -> R.string.driver_saving
                            goingToShop -> R.string.driver_picked_up_button
                            else -> R.string.driver_delivered_button
                        }
                    ),
                    onClick = if (goingToShop) onPickup else onDeliver,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (goingToShop) DriverTestTags.PICKUP_BUTTON else DriverTestTags.DELIVER_BUTTON),
                    loading = acting,
                )
            }
        }
    }
}

@Composable
private fun SharingIndicator() {
    Row(
        modifier = Modifier.testTag(DriverTestTags.TRACKING_ACTIVE),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.positive, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.driver_sharing_location), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.positive)
    }
}

@Composable
private fun LocationPermissionPrompt(onRequestPermission: () -> Unit) {
    Column {
        Text(
            stringResource(R.string.driver_location_prompt),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag(DriverTestTags.LOCATION_PERMISSION)
        )
        Spacer(modifier = Modifier.height(8.dp))
        SecondaryButton(
            stringResource(R.string.driver_allow_location),
            onRequestPermission,
            Modifier.fillMaxWidth().testTag(DriverTestTags.LOCATION_PERMISSION_BUTTON),
        )
    }
}
