package com.example.pikaroo.ui.driver.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.example.pikaroo.graphql.generated.AcceptDeliveryMutation
import com.example.pikaroo.graphql.generated.AvailableDeliveriesQuery
import com.example.pikaroo.graphql.generated.CurrentDeliveryQuery
import com.example.pikaroo.graphql.generated.MyDeliveryEarningsQuery
import com.example.pikaroo.graphql.generated.MyDeliveryHistoryQuery
import com.example.pikaroo.graphql.generated.OrderDriverLocationQuery
import com.example.pikaroo.graphql.generated.ReportDriverLocationMutation
import com.example.pikaroo.graphql.generated.UpdateDeliveryStatusMutation
import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.driver.model.AvailableOrderDto
import com.example.pikaroo.ui.orders.data.toOrderDto
import com.example.pikaroo.ui.orders.model.DeliveryDto
import com.example.pikaroo.ui.orders.model.DriverLocationDto
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.ShopSummaryDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.Locale

/** Driver operations backed by the Pickaroo GraphQL API. */
class GraphQlDriverRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
) : DriverRepository {

    override suspend fun available(): List<AvailableOrderDto> = authorized.call {
        apollo.query(AvailableDeliveriesQuery()).execute().requireData().availableDeliveries.mapNotNull { order ->
            val details = order.orderDetails
            val address = details.deliveryAddress ?: return@mapNotNull null
            AvailableOrderDto(
                id = details.id,
                shop = ShopSummaryDto(
                    id = details.store.id,
                    name = details.store.name,
                    address = listOf(details.store.address.street, details.store.address.city)
                        .filter(String::isNotBlank).joinToString(", "),
                    lat = details.store.address.lat ?: 0.0,
                    lng = details.store.address.lng ?: 0.0,
                ),
                delivery = DeliveryDto(
                    address = listOf(address.street, address.city).filter(String::isNotBlank).joinToString(", "),
                    lat = address.lat,
                    lng = address.lng,
                    driverId = details.driver?.id,
                ),
                deliveryFee = details.deliveryFee,
                itemsCount = details.items.sumOf { it.quantity },
                createdAt = details.createdAt.toString(),
            )
        }
    }

    override suspend fun current(): OrderDto? = authorized.call {
        apollo.query(CurrentDeliveryQuery()).execute().requireData().currentDelivery?.orderDetails?.toOrderDto()
    }

    override suspend fun history(offset: Int, limit: Int): List<OrderDto> = authorized.call {
        apollo.query(MyDeliveryHistoryQuery(limit, offset)).execute().requireData()
            .myDeliveries.map { it.orderDetails.toOrderDto() }
    }

    override suspend fun earnings(): DriverEarningsDto = authorized.call {
        apollo.query(MyDeliveryEarningsQuery()).execute().requireData().myDeliveryEarnings.let {
            DriverEarningsDto(it.deliveredCount, it.totalCents)
        }
    }

    override suspend fun accept(orderId: String): OrderDto = authorized.call {
        apollo.mutation(AcceptDeliveryMutation(orderId)).execute().requireData()
            .acceptDelivery.orderDetails.toOrderDto()
    }

    override suspend fun pickup(orderId: String): OrderDto = updateStatus(orderId, ApiOrderStatus.IN_DELIVERY)

    override suspend fun deliver(orderId: String): OrderDto = updateStatus(orderId, ApiOrderStatus.DELIVERED)

    override suspend fun reportLocation(orderId: String, lat: Double, lng: Double) = authorized.call {
        apollo.mutation(ReportDriverLocationMutation(orderId, lat, lng)).execute().requireData()
        Unit
    }

    override suspend fun location(orderId: String): DriverLocationDto? = authorized.call {
        apollo.query(OrderDriverLocationQuery(orderId)).execute().requireData().driverLocation?.let {
            DriverLocationDto(lat = it.lat, lng = it.lng, updatedAt = it.updatedAt.toString())
        }
    }

    private suspend fun updateStatus(orderId: String, status: ApiOrderStatus): OrderDto = authorized.call {
        apollo.mutation(UpdateDeliveryStatusMutation(orderId, status)).execute().requireData()
            .updateOrderStatus.orderDetails.toOrderDto()
    }

    private fun <D : Operation.Data> ApolloResponse<D>.requireData(): D {
        val responseErrors = errors
        if (!responseErrors.isNullOrEmpty()) throw responseErrors.first().toHttpException()
        exception?.let { throw it }
        return data ?: throw apiFailure("EMPTY_RESPONSE", "The API returned no delivery data")
    }

    private fun Error.toHttpException(): HttpException {
        val code = extensions?.get("code")?.toString()?.uppercase(Locale.ROOT) ?: "GRAPHQL_ERROR"
        val status = when (code) {
            "UNAUTHENTICATED", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED" -> 401
            "FORBIDDEN", "PERMISSION_REQUIRED" -> 403
            "NOT_FOUND" -> 404
            "SERVICE_UNAVAILABLE" -> 503
            else -> 400
        }
        return apiFailure(code, message, status)
    }

    private fun apiFailure(code: String, message: String, status: Int = 400): HttpException {
        val body = com.google.gson.JsonObject().apply {
            add("error", com.google.gson.JsonObject().apply {
                addProperty("code", code)
                addProperty("message", message)
            })
        }.toString().toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(status, body))
    }
}
