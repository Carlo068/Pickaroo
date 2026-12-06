package com.example.pikaroo.ui.orders.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.example.pikaroo.graphql.generated.MyOrderNotificationsQuery
import com.example.pikaroo.graphql.generated.OrdersByNotificationStatusQuery
import com.example.pikaroo.graphql.generated.type.OrderMode
import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderEventDto
import com.example.pikaroo.ui.orders.model.OrderNotificationDto
import com.example.pikaroo.ui.orders.model.OrderNotificationPageDto
import java.util.Base64

interface OrderNotificationRepository {
    suspend fun eligibleOrders(): List<OrderDto>
    suspend fun listNotifications(after: String? = null, since: String? = null, limit: Int = 20): OrderNotificationPageDto
}

class ApiOrderNotificationRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
    private val session: SessionRepository,
) : OrderNotificationRepository {
    override suspend fun listNotifications(after: String?, since: String?, limit: Int): OrderNotificationPageDto = authorized.call {
        val response = apollo.query(
            MyOrderNotificationsQuery(
                after = Optional.presentIfNotNull(after),
                since = Optional.presentIfNotNull(since),
                limit = limit.coerceIn(1, MAX_PAGE_SIZE),
            )
        ).execute()
        response.exception?.let { throw it }
        if (!response.errors.isNullOrEmpty()) throw IllegalStateException("Order notifications could not be loaded")
        val page = response.data?.myOrderNotifications
            ?: throw IllegalStateException("Order notifications response was empty")
        OrderNotificationPageDto(
            items = page.items.map { item ->
                OrderNotificationDto(
                    id = item.id,
                    orderId = item.orderId,
                    orderNumber = item.orderNumber,
                    storeName = item.storeName,
                    mode = item.mode.rawValue,
                    status = item.status.rawValue,
                    occurredAt = item.occurredAt.toString(),
                )
            },
            nextCursor = page.nextCursor,
        )
    }

    override suspend fun eligibleOrders(): List<OrderDto> = authorized.call {
        // The user ID is only used to constrain this worker's pre-existing status query. The new
        // feed query takes its owner exclusively from the authenticated API session.
        val accountId = session.userId().takeIf(String::isNotBlank)
            ?: throw IllegalStateException("No authenticated customer identity")
        val ready = query(accountId, ApiOrderStatus.READY)
        val inDelivery = query(accountId, ApiOrderStatus.IN_DELIVERY)
        (ready + inDelivery).distinctBy { it.id }
    }

    private suspend fun query(userId: String, status: ApiOrderStatus): List<OrderDto> {
        val result = mutableListOf<OrderDto>()
        var offset = 0
        while (true) {
            val response = apollo.query(OrdersByNotificationStatusQuery(userId, status, limit = PAGE_SIZE, offset = offset)).execute()
            response.exception?.let { throw it }
            if (!response.errors.isNullOrEmpty()) throw IllegalStateException("Order notification query failed")
            val page = response.data?.orders ?: throw IllegalStateException("Order notification query returned no data")
            result += page.map { it.orderDetails.toOrderDto() }
            if (page.size < PAGE_SIZE) return result
            offset += page.size
        }
    }

    private companion object {
        const val PAGE_SIZE = 100
        const val MAX_PAGE_SIZE = 100
    }
}

class MockOrderNotificationRepository(private val orders: OrdersRepository) : OrderNotificationRepository {
    override suspend fun listNotifications(after: String?, since: String?, limit: Int): OrderNotificationPageDto {
        val offset = decodeMockOffset(after)
        val items = orders.listMine().take(MOCK_ORDER_LIMIT).flatMap { order ->
            orders.events(order.id).mapIndexedNotNull { index, event -> event.toNotification(order, index) }
        }.asSequence()
            .filter { since == null || it.occurredAt > since }
            .sortedByDescending { it.occurredAt }
            .toList()
        val safeLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
        val page = items.drop(offset).take(safeLimit)
        val nextOffset = offset + page.size
        return OrderNotificationPageDto(
            items = page,
            nextCursor = if (nextOffset < items.size) encodeMockOffset(nextOffset) else null,
        )
    }

    override suspend fun eligibleOrders(): List<OrderDto> = orders.listMine().filter {
        it.status == com.example.pikaroo.ui.orders.model.OrderStatus.READY ||
            (it.status == com.example.pikaroo.ui.orders.model.OrderStatus.OUT_FOR_DELIVERY &&
                it.fulfilment == com.example.pikaroo.ui.orders.model.Fulfilment.DELIVERY)
    }

    private fun OrderEventDto.toNotification(order: OrderDto, index: Int): OrderNotificationDto? {
        val apiStatus = when (status) {
            com.example.pikaroo.ui.orders.model.OrderStatus.PLACED -> null
            com.example.pikaroo.ui.orders.model.OrderStatus.ACCEPTED -> "CONFIRMED"
            com.example.pikaroo.ui.orders.model.OrderStatus.PREPARING -> "PREPARING"
            com.example.pikaroo.ui.orders.model.OrderStatus.READY -> "READY"
            com.example.pikaroo.ui.orders.model.OrderStatus.OUT_FOR_DELIVERY -> "IN_DELIVERY"
            com.example.pikaroo.ui.orders.model.OrderStatus.DELIVERED,
            com.example.pikaroo.ui.orders.model.OrderStatus.PICKED_UP -> "DELIVERED"
            com.example.pikaroo.ui.orders.model.OrderStatus.CANCELLED -> "CANCELLED"
            com.example.pikaroo.ui.orders.model.OrderStatus.DRIVER_ASSIGNED -> null
        } ?: return null
        return OrderNotificationDto(
            id = "${order.id}:$index",
            orderId = order.id,
            orderNumber = order.number,
            storeName = order.shop?.name,
            mode = if (order.fulfilment == com.example.pikaroo.ui.orders.model.Fulfilment.DELIVERY) OrderMode.DELIVERY.rawValue else OrderMode.PICKUP.rawValue,
            status = apiStatus,
            occurredAt = at,
        )
    }

    private fun decodeMockOffset(cursor: String?): Int = runCatching {
        val decoded = String(Base64.getUrlDecoder().decode(cursor), Charsets.UTF_8)
        decoded.takeIf { it.startsWith(MOCK_CURSOR_PREFIX) }
            ?.substringAfter(MOCK_CURSOR_PREFIX)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }.getOrDefault(0)

    private fun encodeMockOffset(offset: Int): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString("$MOCK_CURSOR_PREFIX$offset".toByteArray(Charsets.UTF_8))

    private companion object {
        const val MOCK_CURSOR_PREFIX = "mock-v1:"
        const val MOCK_ORDER_LIMIT = 50
        const val MAX_PAGE_SIZE = 100
    }
}
