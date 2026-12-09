package com.example.pikaroo.ui.orders.view

import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import com.example.pikaroo.common.ui.PickarooCard
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.ErrorState
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.MapPoint
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus
import com.example.pikaroo.ui.orders.model.StepState
import com.example.pikaroo.ui.orders.model.TimelineStep
import com.example.pikaroo.ui.orders.viewmodel.TrackingUiState
import com.example.pikaroo.ui.orders.viewmodel.TrackingViewModel
import com.example.pikaroo.ui.theme.PikarooOrange
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString

object TrackingTestTags {
    const val ERROR = "tracking_error"
    const val PICKUP_CODE = "tracking_pickup_code"
    const val TITLE = "tracking_title"
    fun step(status: OrderStatus, state: StepState) = "tracking_step_${status.name}_${state.name}"
}

@Composable
fun TrackingView(orderId: String, onBack: () -> Unit) {
    val viewModel: TrackingViewModel = viewModel(
        key = "tracking_$orderId",
        factory = TrackingViewModel.factory(orderId)
    )
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Retrying starts the polling again: it stops by itself when the order cannot be opened.
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(viewModel, lifecycleOwner, attempt) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.poll() }
    }

    TrackingContent(state = state, onBack = onBack, onRetry = { attempt++ })
}

@Composable
fun TrackingContent(state: TrackingUiState, onBack: () -> Unit, onRetry: () -> Unit = {}) {
    val order = state.order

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
                text = if (order != null) stringResource(R.string.order_number, order.number) else stringResource(R.string.tracking_title_loading),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.testTag(TrackingTestTags.TITLE)
            )
        }

        if (order == null) {
            if (state.error != null) {
                ErrorState(
                    message = state.error,
                    onRetry = onRetry,
                    modifier = Modifier.weight(1f),
                    messageModifier = Modifier.testTag(TrackingTestTags.ERROR),
                )
            } else {
                ListSkeleton(Modifier.padding(horizontal = 16.dp))
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.error != null) {
                Text(
                    text = state.error.asString(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(TrackingTestTags.ERROR)
                )
            }

            val shop = order.shop
            val destination = order.delivery
            if (order.tracksDriver && shop != null && destination?.lat != null && destination.lng != null) {
                LiveMapCard(
                    shop = MapPoint(shop.lat, shop.lng),
                    destination = MapPoint(destination.lat, destination.lng),
                    driver = state.driverLocation?.let { MapPoint(it.lat, it.lng) },
                    updatedAt = state.driverLocation?.updatedAt
                )
            }

            if (order.tracksDriver && !order.driverName.isNullOrBlank()) {
                DriverCard(order.driverName)
            }

            TimelineCard(order, state.timeline)

            if (order.fulfilment == Fulfilment.PICKUP && order.pickup != null && !order.status.isFinal) {
                PickupCodeCard(order)
            }

            SummaryCard(order)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DriverCard(name: String) {
    PickarooCard(Modifier.fillMaxWidth().testTag("tracking_driver_card")) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.tracking_driver_label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun LiveMapCard(shop: MapPoint, destination: MapPoint, driver: MapPoint?, updatedAt: String?) {
    PickarooCard(Modifier.fillMaxWidth()) {
        Column {
            OsmMapView(
                shop = shop,
                destination = destination,
                driver = driver,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            Column(modifier = Modifier.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(Color(0xFF1E88E5), stringResource(R.string.map_shop))
                    LegendDot(Color(0xFF43A047), stringResource(R.string.map_destination))
                    LegendDot(PikarooOrange, stringResource(R.string.map_driver))
                }
                val time = formatTime(updatedAt)
                Text(
                    text = if (driver != null && time != null) stringResource(R.string.tracking_location_updated, time) else stringResource(R.string.tracking_waiting_driver),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TimelineCard(order: OrderDto, steps: List<TimelineStep>) {
    PickarooCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(if (order.fulfilment == Fulfilment.PICKUP) R.string.order_fulfilment_pickup else R.string.order_fulfilment_delivery),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            steps.forEachIndexed { index, step ->
                TimelineRow(step, isLast = index == steps.lastIndex)
            }
        }
    }
}

@Composable
private fun TimelineRow(step: TimelineStep, isLast: Boolean) {
    val colors = MaterialTheme.colorScheme

    Row(modifier = Modifier.height(IntrinsicSize.Min).testTag(TrackingTestTags.step(step.status, step.state))) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(
                        when (step.state) {
                            StepState.DONE -> colors.primary
                            StepState.CANCELLED -> colors.error
                            StepState.CURRENT, StepState.PENDING -> colors.surface
                        },
                        CircleShape
                    )
                    .border(
                        2.dp,
                        when (step.state) {
                            StepState.DONE, StepState.CURRENT -> colors.primary
                            StepState.CANCELLED -> colors.error
                            StepState.PENDING -> colors.outline
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (step.state) {
                    StepState.DONE -> Icon(Icons.Outlined.Check, null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                    StepState.CANCELLED -> Icon(Icons.Outlined.Close, null, tint = colors.onError, modifier = Modifier.size(16.dp))
                    StepState.CURRENT -> Box(Modifier.size(10.dp).background(colors.primary, CircleShape))
                    StepState.PENDING -> Unit
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .heightIn(min = 28.dp)
                        .weight(1f)
                        .background(if (step.state == StepState.DONE) colors.primary else colors.outlineVariant)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.padding(bottom = if (isLast) 0.dp else 12.dp)) {
            Text(
                text = stringResource(step.labelRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (step.state == StepState.CURRENT) FontWeight.Bold else FontWeight.Medium,
                color = if (step.state == StepState.PENDING) colors.onSurfaceVariant else colors.onSurface
            )
            val time = formatTime(step.at)
            if (time != null) {
                Text(text = time, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PickupCodeCard(order: OrderDto) {
    val pickup = order.pickup ?: return
    PickarooCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            pickup.code?.takeIf(String::isNotBlank)?.let { code ->
                Text(stringResource(R.string.tracking_pickup_code), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = code,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(TrackingTestTags.PICKUP_CODE)
                )
            }
            val slot = formatTime(pickup.slotStart)
            if (slot != null) {
                Text(stringResource(R.string.order_time_slot, slot), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SummaryCard(order: OrderDto) {
    PickarooCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.tracking_summary), style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            order.items.forEach { line ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("${line.quantity} × ${line.name}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(localizedMxn(line.lineTotal), style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SummaryLine(stringResource(R.string.cart_subtotal), localizedMxn(order.subtotal))
            if (order.fulfilment == Fulfilment.DELIVERY) {
                SummaryLine(stringResource(R.string.cart_delivery_fee), localizedMxn(order.deliveryFee))
                order.delivery?.let { Text(it.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(modifier = Modifier.height(4.dp))
            SummaryLine(stringResource(R.string.cart_total), localizedMxn(order.total), bold = true)
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}
