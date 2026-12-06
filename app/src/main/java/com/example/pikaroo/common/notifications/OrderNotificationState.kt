package com.example.pikaroo.common.notifications

import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus

data class OrderNotificationSnapshot(val initialized: Boolean, val states: Map<String, String>)
data class OrderNotificationAlert(val orderId: String, val status: String)

object OrderNotificationPolicy {
    fun currentStates(orders: List<OrderDto>, accountId: String): Map<String, String> = orders
        .asSequence()
        .filter { it.customerId == accountId }
        .filter { it.status == OrderStatus.READY || (it.status == OrderStatus.OUT_FOR_DELIVERY && it.tracksDriver) }
        .associate { it.id to it.status.name }

    fun newAlerts(previous: OrderNotificationSnapshot, current: Map<String, String>): List<OrderNotificationAlert> {
        if (!previous.initialized) return emptyList()
        return current.mapNotNull { (id, status) ->
            val oldStatus = previous.states[id]
            when {
                status == OrderStatus.READY.name && oldStatus != OrderStatus.READY.name -> OrderNotificationAlert(id, status)
                status == OrderStatus.OUT_FOR_DELIVERY.name && oldStatus != OrderStatus.OUT_FOR_DELIVERY.name -> OrderNotificationAlert(id, status)
                else -> null
            }
        }
    }
}
