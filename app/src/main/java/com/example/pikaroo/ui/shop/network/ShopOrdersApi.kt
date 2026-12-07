package com.example.pikaroo.ui.shop.network

import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.shop.model.ShopStatusRequest

/** Local fixture boundary. Production shop orders use the shared Pickaroo GraphQL API. */
interface ShopOrdersApi {
    suspend fun orders(bearer: String): List<OrderDto>
    suspend fun update(bearer: String, id: String, request: ShopStatusRequest): OrderDto
}
