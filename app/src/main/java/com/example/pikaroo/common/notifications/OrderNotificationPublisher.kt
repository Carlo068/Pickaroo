package com.example.pikaroo.common.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.pikaroo.MainActivity
import com.example.pikaroo.R
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus

class OrderNotificationPublisher(private val context: Context) {
    fun publish(order: OrderDto, status: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createChannel()
        val isReady = status == OrderStatus.READY.name
        val title = context.getString(if (isReady) R.string.order_notification_ready_title else R.string.order_notification_delivery_title)
        val body = context.getString(if (isReady) R.string.order_notification_ready_body else R.string.order_notification_delivery_body, order.number)
        val intent = android.content.Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NOTIFICATION_ORDER_ID, order.id)
            flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            order.id.hashCode(),
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((if (isReady) READY_ID else DELIVERY_ID) + order.id.hashCode(), notification) }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.order_notification_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "customer_order_updates"
        private const val READY_ID = 1000
        private const val DELIVERY_ID = 2000
    }
}
