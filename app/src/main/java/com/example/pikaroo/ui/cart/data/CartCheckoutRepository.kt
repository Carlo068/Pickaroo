package com.example.pikaroo.ui.cart.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional
import com.example.pikaroo.graphql.generated.AddToCartMutation
import com.example.pikaroo.graphql.generated.CartQuoteQuery
import com.example.pikaroo.graphql.generated.CheckoutCartMutation
import com.example.pikaroo.graphql.generated.ClearCartMutation
import com.example.pikaroo.graphql.generated.type.CheckoutCartInput
import com.example.pikaroo.graphql.generated.type.LocationInput
import com.example.pikaroo.graphql.generated.type.OrderMode
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.google.gson.JsonObject
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.ui.orders.data.toOrderStatus
import com.example.pikaroo.ui.orders.model.DeliveryDto
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderLineDto
import com.example.pikaroo.ui.orders.model.ShopSummaryDto
import com.example.pikaroo.graphql.generated.type.OrderMode as ApiOrderMode
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.UUID

interface CartCheckoutRepository {
    suspend fun checkout(
        items: List<CartItem>,
        delivery: OrderState,
        idempotencyKey: String,
        acceptedQuoteId: String? = null,
    ): OrderDto
}

class GraphQlCartCheckoutRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
) : CartCheckoutRepository {

    override suspend fun checkout(
        items: List<CartItem>,
        delivery: OrderState,
        idempotencyKey: String,
        acceptedQuoteId: String?,
    ): OrderDto =
        authorized.call {
            require(items.isNotEmpty()) { "The cart is empty" }
            val mode = if (delivery.method == DeliveryMethod.DELIVERY) OrderMode.DELIVERY else OrderMode.PICKUP
            val quoteId = acceptedQuoteId ?: run {
                syncCart(items)
                val quote = apollo.query(CartQuoteQuery(mode)).execute().requireData().cart
                if (quote.unavailable.isNotEmpty()) {
                    throw IllegalStateException("Some cart items are no longer available")
                }
                if (quote.quoteError != null) throw IllegalStateException(quote.quoteError)
                val freshQuote = quote.quote ?: throw IllegalStateException("The API could not create a checkout quote")
                val freshQuoteId = freshQuote.quoteId
                    ?: throw IllegalStateException("The API could not issue a checkout quote ID")
                val localCart = CartUiState(items)
                val displayedTotal = if (delivery.method == DeliveryMethod.DELIVERY) localCart.total else localCart.subtotal
                if (kotlin.math.abs(freshQuote.total - displayedTotal) >= 0.01) {
                    throw CartPriceChangedException(freshQuoteId, freshQuote.total)
                }
                freshQuoteId
            }
            val input = checkoutInput(items, delivery, mode, idempotencyKey, quoteId)
            val order = try {
                apollo.mutation(CheckoutCartMutation(input)).execute().requireData().checkoutCart
            } catch (reconfirm: CartQuoteReconfirmationException) {
                val latest = if (reconfirm.quoteId != null && reconfirm.total != null) {
                    reconfirm.quoteId to reconfirm.total
                } else {
                    val freshQuote = apollo.query(CartQuoteQuery(mode)).execute().requireData().cart.quote
                        ?: throw reconfirm
                    freshQuote.quoteId to freshQuote.total
                }
                throw CartPriceChangedException(latest.first, latest.second)
            }
            order.toOrderDto()
        }

    private suspend fun syncCart(items: List<CartItem>) {
        apollo.mutation(ClearCartMutation()).execute().requireData()
        items.forEach { item ->
            apollo.mutation(
                AddToCartMutation(
                    productId = Optional.present(item.productId.takeUnless { item.packageId != null }),
                    packageId = Optional.present(item.packageId),
                    quantity = item.quantity,
                )
            ).execute().requireData()
        }
    }

    private fun checkoutInput(
        items: List<CartItem>,
        delivery: OrderState,
        mode: OrderMode,
        idempotencyKey: String,
        quoteId: String,
    ): CheckoutCartInput {
        val storeId = items.mapNotNull { it.storeId }.distinct().singleOrNull()
        val address = if (mode == OrderMode.DELIVERY) delivery.address.toLocationInput() else null
        return CheckoutCartInput(
            mode = mode,
            storeId = Optional.present(storeId),
            address = Optional.present(address),
            idempotencyKey = Optional.present(idempotencyKey.ifBlank { UUID.randomUUID().toString() }),
            quoteId = Optional.present(quoteId),
        )
    }

    private fun String.toLocationInput(): LocationInput {
        val parts = split(',', limit = 2).map(String::trim)
        return LocationInput(street = parts.first(), city = parts.getOrNull(1)?.takeIf(String::isNotBlank) ?: "Chihuahua")
    }

    private fun CheckoutCartMutation.CheckoutCart.toOrderDto(): OrderDto {
        val fulfilment = if (mode == ApiOrderMode.PICKUP) Fulfilment.PICKUP else Fulfilment.DELIVERY
        val address = deliveryAddress
        return OrderDto(
            id = id,
            orderNumber = number,
            shopId = store.id,
            customerId = user.id,
            fulfilment = fulfilment,
            status = status.toOrderStatus(fulfilment),
            items = items.map { line ->
                OrderLineDto(
                    productId = line.product?.id ?: line.`package`?.id.orEmpty(),
                    name = line.name,
                    quantity = line.quantity,
                    unitPrice = line.unitPrice,
                    discountPercentage = line.discountPercent.toInt(),
                    lineTotal = line.lineTotal,
                )
            },
            subtotal = subtotal,
            deliveryFee = deliveryFee,
            total = total,
            pickup = null,
            delivery = address?.let {
                DeliveryDto(
                    address = listOf(it.street, it.city).filter(String::isNotBlank).joinToString(", "),
                    lat = it.lat,
                    lng = it.lng,
                    driverId = null,
                )
            },
            createdAt = createdAt.toString(),
            shop = ShopSummaryDto(
                id = store.id,
                name = store.name,
                address = listOf(store.address.street, store.address.city).joinToString(", "),
                lat = store.address.lat ?: 0.0,
                lng = store.address.lng ?: 0.0,
            ),
        )
    }

    private fun <D : Operation.Data> ApolloResponse<D>.requireData(): D {
        val responseErrors = errors
        if (!responseErrors.isNullOrEmpty()) {
            val error = responseErrors.first()
            val code = error.extensions?.get("code")?.toString().orEmpty()
            if (code in setOf("PRICE_CHANGED", "QUOTE_EXPIRED", "QUOTE_MISMATCH")) {
                val newQuote = error.extensions?.get("newQuote") as? Map<*, *>
                val quoteId = newQuote?.get("quoteId")?.toString()
                val total = (newQuote?.get("total") as? Number)?.toDouble()
                throw CartQuoteReconfirmationException(code, quoteId, total)
            }
            throw error.toHttpException()
        }
        exception?.let { throw it }
        return data ?: throw IllegalStateException("The API returned no cart data")
    }

    private fun Error.toHttpException(): HttpException {
        val code = extensions?.get("code")?.toString() ?: "GRAPHQL_ERROR"
        val status = when (code) {
            "UNAUTHENTICATED", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED" -> 401
            "FORBIDDEN", "PERMISSION_REQUIRED" -> 403
            "NOT_FOUND" -> 404
            "SERVICE_UNAVAILABLE" -> 503
            else -> 400
        }
        val body = JsonObject().apply {
            add("error", JsonObject().apply {
                addProperty("code", code)
                addProperty("message", message)
            })
        }.toString().toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(status, body))
    }
}

class CartQuoteReconfirmationException(val code: String, val quoteId: String?, val total: Double?) :
    RuntimeException("The customer must review a current cart quote")

class CartPriceChangedException(val quoteId: String?, val total: Double?) :
    RuntimeException("Cart prices changed; customer confirmation is required")
