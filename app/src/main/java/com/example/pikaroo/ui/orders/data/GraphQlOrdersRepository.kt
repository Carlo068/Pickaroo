package com.example.pikaroo.ui.orders.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.example.pikaroo.graphql.generated.CancelOrderMutation
import com.example.pikaroo.graphql.generated.MyOrdersQuery
import com.example.pikaroo.graphql.generated.OrderByIdQuery
import com.example.pikaroo.graphql.generated.OrderDriverLocationQuery
import com.example.pikaroo.graphql.generated.fragment.OrderDetails
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.orders.model.CreateOrderRequest
import com.example.pikaroo.ui.orders.model.DriverLocationDto
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderEventDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.Locale

class GraphQlOrdersRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
) : OrdersRepository {

    override val supportsCancel: Boolean = true

    override suspend fun create(request: CreateOrderRequest): OrderDto =
        throw UnsupportedOperationException("Create orders through the server cart checkout")

    override suspend fun listMine(): List<OrderDto> = authorized.call {
        apollo.query(MyOrdersQuery()).execute().requireData().orders.map { it.orderDetails.toOrderDto() }
    }

    override suspend fun get(id: String): OrderDto = authorized.call {
        val details = apollo.query(OrderByIdQuery(id)).execute().requireData().order?.orderDetails
            ?: throw apiFailure("NOT_FOUND", "Order not found", 404)
        details.toOrderDto()
    }

    override suspend fun events(id: String): List<OrderEventDto> = authorized.call {
        val details = apollo.query(OrderByIdQuery(id)).execute().requireData().order?.orderDetails
            ?: throw apiFailure("NOT_FOUND", "Order not found", 404)
        details.toOrderEvents()
    }

    override suspend fun cancel(id: String): OrderDto = authorized.call {
        apollo.mutation(CancelOrderMutation(id)).execute().requireData().cancelOrder.orderDetails.toOrderDto()
    }

    override suspend fun driverLocation(id: String): DriverLocationDto? = authorized.call {
        apollo.query(OrderDriverLocationQuery(id)).execute().requireData().driverLocation?.let {
            DriverLocationDto(lat = it.lat, lng = it.lng, updatedAt = it.updatedAt.toString())
        }
    }

    private fun <D : Operation.Data> ApolloResponse<D>.requireData(): D {
        val responseErrors = errors
        if (!responseErrors.isNullOrEmpty()) throw responseErrors.first().toHttpException()
        exception?.let { throw it }
        return data ?: throw apiFailure("EMPTY_RESPONSE", "The API returned no order data")
    }

    private fun Error.toHttpException(): HttpException {
        val code = extensions?.get("code")?.toString()?.uppercase(Locale.ROOT) ?: "GRAPHQL_ERROR"
        val reason = extensions?.get("reason")?.toString()?.uppercase(Locale.ROOT)
        val status = when {
            code == "FORBIDDEN" && reason == "ORDER_CANCEL_DENIED" -> 409
            code in setOf("UNAUTHENTICATED", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED") -> 401
            code in setOf("FORBIDDEN", "PERMISSION_REQUIRED") -> 403
            code == "NOT_FOUND" -> 404
            code == "SERVICE_UNAVAILABLE" -> 503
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
