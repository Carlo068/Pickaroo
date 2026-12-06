package com.example.pikaroo.common.notifications

import com.example.pikaroo.ui.orders.data.OrderNotificationRepository
import com.example.pikaroo.ui.orders.model.OrderDto

class OrderNotificationSyncEngine(
    private val repository: OrderNotificationRepository,
    private val checkpoints: OrderNotificationCheckpointStore,
    private val publish: (OrderDto, String) -> Unit,
) {
    suspend fun sync(accountId: String) {
        require(accountId.isNotBlank()) { "An authenticated account is required" }
        // Fetch both states completely before touching the last-successful checkpoint.
        val eligibleOrders = repository.eligibleOrders()
        val current = checkpoints.currentStates(eligibleOrders, accountId)
        val previous = checkpoints.read(accountId)
        val alerts = previous?.takeIf { it.initialized }?.let { OrderNotificationPolicy.newAlerts(it, current) }.orEmpty()

        checkpoints.write(accountId, OrderNotificationSnapshot(initialized = true, states = current))
        alerts.forEach { alert -> eligibleOrders.firstOrNull { it.id == alert.orderId }?.let { publish(it, alert.status) } }
    }
}
