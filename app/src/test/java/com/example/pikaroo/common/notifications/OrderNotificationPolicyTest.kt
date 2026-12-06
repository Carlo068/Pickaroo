package com.example.pikaroo.common.notifications

import com.example.pikaroo.common.mock.InMemoryStringStore
import com.example.pikaroo.ui.orders.data.OrderNotificationRepository
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderNotificationPageDto
import com.example.pikaroo.ui.orders.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderNotificationPolicyTest {
    @Test fun `first snapshot is baseline and does not alert`() {
        val previous = OrderNotificationSnapshot(initialized = false, states = emptyMap())
        assertTrue(OrderNotificationPolicy.newAlerts(previous, mapOf("o1" to OrderStatus.READY.name)).isEmpty())
    }

    @Test fun `new ready state alerts once and repeated snapshot is suppressed`() {
        val baseline = OrderNotificationSnapshot(true, mapOf("o1" to OrderStatus.PREPARING.name))
        val current = mapOf("o1" to OrderStatus.READY.name)
        assertEquals(listOf(OrderNotificationAlert("o1", OrderStatus.READY.name)), OrderNotificationPolicy.newAlerts(baseline, current))
        assertTrue(OrderNotificationPolicy.newAlerts(OrderNotificationSnapshot(true, current), current).isEmpty())
    }

    @Test fun `new delivery state alerts without requiring ready to have been observed`() {
        val current = mapOf("o1" to OrderStatus.OUT_FOR_DELIVERY.name)
        assertEquals(1, OrderNotificationPolicy.newAlerts(OrderNotificationSnapshot(true, mapOf("o1" to OrderStatus.READY.name)), current).size)
        assertEquals(1, OrderNotificationPolicy.newAlerts(OrderNotificationSnapshot(true, emptyMap()), current).size)
        assertTrue(OrderNotificationPolicy.newAlerts(OrderNotificationSnapshot(true, current), current).isEmpty())
    }

    @Test fun `eligible states are scoped to account and delivery fulfillment`() {
        val orders = listOf(
            order("ready", "account-a", Fulfilment.PICKUP, OrderStatus.READY),
            order("delivery", "account-a", Fulfilment.DELIVERY, OrderStatus.OUT_FOR_DELIVERY),
            order("other-user", "account-b", Fulfilment.PICKUP, OrderStatus.READY),
            order("pickup-in-delivery", "account-a", Fulfilment.PICKUP, OrderStatus.OUT_FOR_DELIVERY),
        )
        assertEquals(mapOf("ready" to "READY", "delivery" to "OUT_FOR_DELIVERY"), OrderNotificationPolicy.currentStates(orders, "account-a"))
    }

    @Test fun `checkpoint is isolated by account`() {
        val store = InMemoryStringStore()
        val checkpoint = OrderNotificationCheckpointStore(store)
        checkpoint.write("account-a", OrderNotificationSnapshot(true, mapOf("o1" to "READY")))
        assertEquals("READY", checkpoint.read("account-a")?.states?.get("o1"))
        assertEquals(null, checkpoint.read("account-b"))
    }

    @Test fun `failed API read preserves last successful checkpoint`() {
        val checkpoint = OrderNotificationCheckpointStore(InMemoryStringStore())
        val saved = OrderNotificationSnapshot(true, mapOf("o1" to OrderStatus.READY.name))
        checkpoint.write("account-a", saved)
        val repository = object : OrderNotificationRepository {
            override suspend fun eligibleOrders(): List<OrderDto> = error("API unavailable")
            override suspend fun listNotifications(after: String?, since: String?, limit: Int) = OrderNotificationPageDto(emptyList(), null)
        }

        runCatching {
            kotlinx.coroutines.runBlocking {
                OrderNotificationSyncEngine(repository, checkpoint) { _, _ -> }.sync("account-a")
            }
        }
        assertEquals(saved, checkpoint.read("account-a"))
    }

    @Test fun `read markers persist independently for each account`() {
        val store = OrderNotificationReadStore(InMemoryStringStore())
        assertTrue(store.read("account-a").isEmpty())
        assertEquals(setOf("notice-1"), store.markRead("account-a", "notice-1"))
        assertEquals(setOf("notice-1"), store.read("account-a"))
        assertTrue(store.read("account-b").isEmpty())
    }

    private fun order(id: String, customerId: String, fulfilment: Fulfilment, status: OrderStatus) = OrderDto(
        id = id,
        shopId = "store-1",
        customerId = customerId,
        fulfilment = fulfilment,
        status = status,
        items = emptyList(),
        subtotal = 0.0,
        deliveryFee = 0.0,
        total = 0.0,
        pickup = null,
        delivery = null,
        createdAt = "2026-12-06T00:00:00Z",
    )
}
