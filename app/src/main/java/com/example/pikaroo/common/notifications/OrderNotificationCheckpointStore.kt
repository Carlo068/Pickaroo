package com.example.pikaroo.common.notifications

import com.example.pikaroo.common.preferences.DurableStringStore
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.orders.model.OrderDto
import com.google.gson.Gson
import java.security.MessageDigest

class OrderNotificationCheckpointStore(private val store: StringStore) {
    private val gson = Gson()

    fun read(accountId: String): OrderNotificationSnapshot? = store.get(key(accountId))?.let {
        runCatching { gson.fromJson(it, OrderNotificationSnapshot::class.java) }.getOrNull()
    }

    fun write(accountId: String, snapshot: OrderNotificationSnapshot) {
        val value = gson.toJson(snapshot)
        if (store is DurableStringStore) store.putDurably(key(accountId), value) else store.put(key(accountId), value)
    }

    fun currentStates(orders: List<OrderDto>, accountId: String): Map<String, String> =
        OrderNotificationPolicy.currentStates(orders, accountId)

    private fun key(accountId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(accountId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "order_notification_snapshot_$digest"
    }
}
