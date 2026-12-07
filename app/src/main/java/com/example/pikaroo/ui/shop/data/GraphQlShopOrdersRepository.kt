package com.example.pikaroo.ui.shop.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.example.pikaroo.graphql.generated.ShopOrdersQuery
import com.example.pikaroo.graphql.generated.UpdateShopOrderStatusMutation
import com.example.pikaroo.graphql.generated.fragment.OrderDetails
import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.orders.data.toOrderDto
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus
import com.example.pikaroo.ui.shop.model.ShopStatusRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.Locale

/** Shop order operations backed by the same scoped GraphQL contract used by PickarooAPI. */
class GraphQlShopOrdersRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
) : ShopOrdersRepository {

    override suspend fun orders(): List<OrderDto> = authorized.call {
        apollo.query(ShopOrdersQuery()).execute().requireData()
            .orders.map { it.orderDetails.toOrderDto() }
    }

    override suspend fun update(id: String, request: ShopStatusRequest): OrderDto = authorized.call {
        // The API validates the current state and transition atomically. The local expected state
        // is intentionally not sent because updateOrderStatus owns concurrency control.
        apollo.mutation(UpdateShopOrderStatusMutation(id, request.status.toApiOrderStatus()))
            .execute().requireData().updateOrderStatus.orderDetails.toOrderDto()
    }

    private fun <D : Operation.Data> ApolloResponse<D>.requireData(): D {
        val responseErrors = errors
        if (!responseErrors.isNullOrEmpty()) throw responseErrors.first().toHttpException()
        exception?.let { throw it }
        return data ?: throw apiFailure("EMPTY_RESPONSE", "The API returned no shop order data")
    }

    private fun Error.toHttpException(): HttpException {
        val code = extensions?.get("code")?.toString()?.uppercase(Locale.ROOT) ?: "GRAPHQL_ERROR"
        val status = when (code) {
            "UNAUTHENTICATED", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED" -> 401
            "FORBIDDEN", "PERMISSION_REQUIRED" -> 403
            "NOT_FOUND" -> 404
            "INVALID_ORDER_STATUS", "INVALID_STATUS_TRANSITION", "ORDER_ALREADY_IN_STATUS", "INVALID_ORDER_STATE" -> 409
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

internal fun OrderStatus.toApiOrderStatus(): ApiOrderStatus = when (this) {
    OrderStatus.PLACED -> ApiOrderStatus.PENDING
    OrderStatus.ACCEPTED -> ApiOrderStatus.CONFIRMED
    OrderStatus.PREPARING -> ApiOrderStatus.PREPARING
    OrderStatus.READY -> ApiOrderStatus.READY
    OrderStatus.PICKED_UP, OrderStatus.DELIVERED -> ApiOrderStatus.DELIVERED
    OrderStatus.OUT_FOR_DELIVERY -> ApiOrderStatus.IN_DELIVERY
    OrderStatus.CANCELLED -> ApiOrderStatus.CANCELLED
    OrderStatus.DRIVER_ASSIGNED -> error("Driver assignment is not a PickarooAPI order status")
}
