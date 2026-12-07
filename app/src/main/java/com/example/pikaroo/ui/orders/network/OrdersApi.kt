package com.example.pikaroo.ui.orders.network

import com.example.pikaroo.ui.orders.model.DriverLocationDto
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderEventDto
import com.example.pikaroo.ui.orders.model.CreateOrderRequest

/** Local fixture boundary. Production orders use the shared Pickaroo GraphQL API. */
interface OrdersApi {
    suspend fun create(bearer: String, request: CreateOrderRequest): OrderDto
    suspend fun listMine(bearer: String): List<OrderDto>
    suspend fun get(bearer: String, id: String): OrderDto
    suspend fun driverLocation(bearer: String, id: String): DriverLocationDto
    suspend fun events(bearer: String, id: String): List<OrderEventDto>
}
