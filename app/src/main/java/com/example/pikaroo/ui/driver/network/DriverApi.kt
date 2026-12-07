package com.example.pikaroo.ui.driver.network

import com.example.pikaroo.ui.driver.model.AvailableOrderDto
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.driver.model.DriverLocationRequest

/** Local fixture boundary. Production delivery uses the shared Pickaroo GraphQL API. */
interface DriverApi {
    suspend fun available(bearer: String): List<AvailableOrderDto>
    suspend fun current(bearer: String): OrderDto
    suspend fun accept(bearer: String, id: String): OrderDto
    suspend fun pickup(bearer: String, id: String): OrderDto
    suspend fun deliver(bearer: String, id: String): OrderDto
    suspend fun reportLocation(bearer: String, body: DriverLocationRequest)
}
