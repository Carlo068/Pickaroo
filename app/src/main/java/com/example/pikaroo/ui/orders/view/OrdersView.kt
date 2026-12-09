package com.example.pikaroo.ui.orders.view

import androidx.compose.material3.MaterialTheme
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.common.formatting.localizedMxn
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.labelRes
import com.example.pikaroo.ui.orders.viewmodel.OrdersUiState
import com.example.pikaroo.ui.orders.viewmodel.OrdersViewModel
import com.example.pikaroo.common.notifications.CustomerOrderNotificationScheduler
import com.example.pikaroo.ui.theme.InkText
import com.example.pikaroo.ui.theme.PikarooBackground
import com.example.pikaroo.ui.theme.PikarooTextGray
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.common.text.asString

object OrdersTestTags {
    const val EMPTY = "orders_empty"
    const val ERROR = "orders_error"
    fun row(orderId: String) = "orders_row_$orderId"
}

object OrderNotificationPermissionTestTags {
    const val CARD = "order_notification_permission_card"
    const val ACTION = "order_notification_permission_action"
}

@Composable
fun OrdersView(onBack: () -> Unit, onOpenOrder: (String) -> Unit) {
    val viewModel: OrdersViewModel = viewModel(factory = OrdersViewModel.Factory)
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val permissionPrefs = remember { context.getSharedPreferences("order_notification_permission", android.content.Context.MODE_PRIVATE) }
    var alreadyAsked by remember { mutableStateOf(permissionPrefs.getBoolean("asked", false)) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) CustomerOrderNotificationScheduler.syncNow(context)
    }
    fun hasNotificationAccess(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    var permissionGranted by remember { mutableStateOf(hasNotificationAccess()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionGranted = hasNotificationAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val openPermissionSettings = {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }

    OrdersContent(
        state = state,
        onBack = onBack,
        onOpenOrder = onOpenOrder,
        showNotificationPermission = !permissionGranted,
        permissionActionLabel = stringResource(if (alreadyAsked) R.string.order_notifications_manage_action else R.string.order_notifications_permission_action),
        onNotificationPermission = {
            if (Build.VERSION.SDK_INT >= 33 && !alreadyAsked) {
                permissionPrefs.edit().putBoolean("asked", true).apply()
                alreadyAsked = true
                requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else openPermissionSettings()
        },
    )
}

@Composable
fun OrdersContent(
    state: OrdersUiState,
    onBack: () -> Unit,
    onOpenOrder: (String) -> Unit,
    showNotificationPermission: Boolean = false,
    permissionActionLabel: String = "",
    onNotificationPermission: () -> Unit = {},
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
            Text(stringResource(R.string.orders_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = InkText)
        }

        if (showNotificationPermission) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag(OrderNotificationPermissionTestTags.CARD)) {
                Text(stringResource(R.string.order_notifications_permission_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.order_notifications_permission_body), color = PikarooTextGray)
                TextButton(onClick = onNotificationPermission, modifier = Modifier.testTag(OrderNotificationPermissionTestTags.ACTION)) {
                    Text(permissionActionLabel, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        when {
            state.isLoading && state.orders.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }

            state.error != null && state.orders.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(state.error.asString(), color = Color.Red, modifier = Modifier.testTag(OrdersTestTags.ERROR))
            }

            state.orders.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(stringResource(R.string.orders_empty), color = PikarooTextGray, modifier = Modifier.testTag(OrdersTestTags.EMPTY))
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.orders, key = { it.id }) { order ->
                    OrderRow(order, onClick = { onOpenOrder(order.id) })
                }
            }
        }
    }
}

@Composable
private fun OrderRow(order: OrderDto, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(OrdersTestTags.row(order.id)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.order_number, order.number), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(if (order.fulfilment == Fulfilment.PICKUP) R.string.order_fulfilment_pickup else R.string.order_fulfilment_delivery),
                    fontSize = 12.sp,
                    color = PikarooTextGray
                )
                Text(
                    text = stringResource(order.status.labelRes(order.fulfilment)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(localizedMxn(order.total), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
