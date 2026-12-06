package com.example.pikaroo.ui.orders.data

import com.apollographql.apollo.ApolloClient
import com.example.pikaroo.graphql.generated.OrdersByNotificationStatusQuery
import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.orders.model.OrderDto

interface OrderNotificationRepository {
    suspend fun eligibleOrders(): List<OrderDto>
}

class ApiOrderNotificationRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
    private val session: SessionRepository,
) : OrderNotificationRepository {
    override suspend fun eligibleOrders(): List<OrderDto> = authorized.call {
        // Supplying the active user's ID constrains even multi-role/admin queries. The API verifies
        // that it matches the signed-in identity before applying the customer scope.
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

    private companion object { const val PAGE_SIZE = 100 }
}

class MockOrderNotificationRepository(private val orders: OrdersRepository) : OrderNotificationRepository {
    override suspend fun eligibleOrders(): List<OrderDto> = orders.listMine().filter {
        it.status == com.example.pikaroo.ui.orders.model.OrderStatus.READY ||
            (it.status == com.example.pikaroo.ui.orders.model.OrderStatus.OUT_FOR_DELIVERY &&
                it.fulfilment == com.example.pikaroo.ui.orders.model.Fulfilment.DELIVERY)
    }
}
