package com.example.pikaroo.ui.driver.data

import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.driver.model.AvailableOrderDto
import com.example.pikaroo.ui.driver.model.DriverLocationRequest
import com.example.pikaroo.ui.driver.network.DriverApi
import com.example.pikaroo.ui.orders.model.DriverLocationDto
import com.example.pikaroo.ui.orders.model.OrderDto
import retrofit2.HttpException

interface DriverRepository {
    suspend fun available(): List<AvailableOrderDto>
    suspend fun history(offset: Int, limit: Int): List<OrderDto> = emptyList()
    suspend fun earnings(): DriverEarningsDto = DriverEarningsDto(0, 0)

    /** La entrega en curso del repartidor; null si no tiene ninguna. */
    suspend fun current(): OrderDto?

    suspend fun accept(orderId: String): OrderDto

    suspend fun pickup(orderId: String): OrderDto

    suspend fun deliver(orderId: String): OrderDto

    suspend fun reportLocation(orderId: String, lat: Double, lng: Double)

    /** Última ubicación reportada para una entrega que está en reparto. */
    suspend fun location(orderId: String): DriverLocationDto? = null
}

data class DriverEarningsDto(val deliveredCount: Int, val totalCents: Int)

class ApiDriverRepository(
    private val api: DriverApi,
    private val authorized: AuthorizedCalls
) : DriverRepository {

    override suspend fun available() = authorized.call { api.available(it) }

    override suspend fun current(): OrderDto? = try {
        authorized.call { api.current(it) }
    } catch (e: HttpException) {
        if (e.code() == 404) null else throw e
    }

    override suspend fun accept(orderId: String) = authorized.call { api.accept(it, orderId) }

    override suspend fun pickup(orderId: String) = authorized.call { api.pickup(it, orderId) }

    override suspend fun deliver(orderId: String) = authorized.call { api.deliver(it, orderId) }

    override suspend fun reportLocation(orderId: String, lat: Double, lng: Double) =
        authorized.call { api.reportLocation(it, DriverLocationRequest(orderId, lat, lng)) }

    override suspend fun location(orderId: String): DriverLocationDto? = null
}
