package com.example.pikaroo.ui.cart.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional
import com.example.pikaroo.graphql.generated.AddToCartMutation
import com.example.pikaroo.graphql.generated.CartQuoteQuery
import com.example.pikaroo.graphql.generated.CheckoutCartMutation
import com.example.pikaroo.graphql.generated.SetCartItemQuantityMutation
import com.example.pikaroo.graphql.generated.RemoveFromCartMutation
import com.example.pikaroo.graphql.generated.type.CheckoutCartInput
import com.example.pikaroo.graphql.generated.type.LocationInput
import com.example.pikaroo.graphql.generated.type.OrderMode
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.cart.model.UnavailableCartItem
import com.google.gson.JsonObject
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.ui.orders.data.toOrderStatus
import com.example.pikaroo.ui.orders.model.DeliveryDto
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderLineDto
import com.example.pikaroo.ui.orders.model.PickupDto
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
        pickupSlotStart: String? = null,
    ): OrderDto
}

interface ShopperCartRepository {
    suspend fun refresh(mode: DeliveryMethod): CartUiState
    suspend fun add(item: CartItem, quantity: Int): CartUiState
    suspend fun setQuantity(item: CartItem, quantity: Int, mode: DeliveryMethod): CartUiState
    suspend fun remove(item: CartItem, mode: DeliveryMethod): CartUiState
}

class GraphQlCartCheckoutRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
) : CartCheckoutRepository, ShopperCartRepository {

    override suspend fun refresh(mode: DeliveryMethod): CartUiState = authorized.call { fetchCart(mode) }

    override suspend fun add(item: CartItem, quantity: Int): CartUiState = authorized.call {
        apollo.mutation(AddToCartMutation(
            productId = Optional.present(item.productId.takeUnless { item.packageId != null }),
            packageId = Optional.present(item.packageId), quantity = quantity,
        )).execute().requireData()
        fetchCart(DeliveryMethod.PICKUP)
    }

    override suspend fun setQuantity(item: CartItem, quantity: Int, mode: DeliveryMethod): CartUiState = authorized.call {
        apollo.mutation(SetCartItemQuantityMutation(
            productId = Optional.present(item.productId.takeUnless { item.packageId != null }),
            packageId = Optional.present(item.packageId), quantity = quantity,
        )).execute().requireData()
        fetchCart(mode)
    }

    override suspend fun remove(item: CartItem, mode: DeliveryMethod): CartUiState = authorized.call {
        apollo.mutation(RemoveFromCartMutation(
            productId = Optional.present(item.productId.takeUnless { item.packageId != null }),
            packageId = Optional.present(item.packageId),
        )).execute().requireData()
        fetchCart(mode)
    }

    private suspend fun fetchCart(mode: DeliveryMethod): CartUiState {
        val apiMode = if (mode == DeliveryMethod.DELIVERY) OrderMode.DELIVERY else OrderMode.PICKUP
        val cart = apollo.query(CartQuoteQuery(apiMode)).execute().requireData().cart
        val quoteItems = cart.quote?.items.orEmpty().associateBy { item ->
            item.product?.id ?: item.`package`?.id.orEmpty()
        }
        return CartUiState(
            items = cart.items.mapNotNull { line ->
                val product = line.product
                val pkg = line.`package`
                when {
                    product != null -> {
                        val quoteItem = quoteItems[product.id]
                        CartItem(
                            productId = product.id,
                            name = product.name,
                            price = Money.fromMajorUnits(product.effectivePrice),
                            imageUrl = product.imageUrl.orEmpty(),
                            quantity = line.quantity,
                            storeId = product.store.id,
                            availableQuantity = product.stock,
                            originalPrice = Money.fromMajorUnits(quoteItem?.unitPrice ?: product.price),
                            discountPercent = quoteItem?.discountPercent ?: product.activeDiscountPercent,
                            quotedLineDiscount = quoteItem?.lineDiscount?.let(Money::fromMajorUnits),
                            quotedLineTotal = quoteItem?.lineTotal?.let(Money::fromMajorUnits),
                        )
                    }
                    pkg != null -> {
                        val quoteItem = quoteItems[pkg.id]
                        CartItem(
                            productId = pkg.id,
                            name = pkg.name,
                            price = Money.fromMajorUnits(pkg.price),
                            imageUrl = pkg.imageUrl.orEmpty(),
                            quantity = line.quantity,
                            packageId = pkg.id,
                            storeId = pkg.store.id,
                            availableQuantity = pkg.availableStock,
                            originalPrice = quoteItem?.unitPrice?.let(Money::fromMajorUnits),
                            discountPercent = quoteItem?.discountPercent ?: 0.0,
                            quotedLineDiscount = quoteItem?.lineDiscount?.let(Money::fromMajorUnits),
                            quotedLineTotal = quoteItem?.lineTotal?.let(Money::fromMajorUnits),
                        )
                    }
                    else -> null
                }
            },
            unavailable = cart.unavailable.map { UnavailableCartItem(it.productId, it.packageId, it.name, it.quantity, it.reason.name, it.availableQuantity) },
            serverItemCount = cart.itemCount, storeId = cart.store?.id, storeName = cart.store?.name,
            quoteId = cart.quote?.quoteId,
            quoteSubtotal = cart.quote?.subtotal?.let(Money::fromMajorUnits),
            quoteDiscountTotal = cart.quote?.discountTotal?.let(Money::fromMajorUnits),
            quoteDeliveryFee = cart.quote?.deliveryFee?.let(Money::fromMajorUnits),
            quoteTotal = cart.quote?.total?.let(Money::fromMajorUnits),
            quoteMode = mode, quoteError = cart.quoteError, isServerBacked = true,
        )
    }

    override suspend fun checkout(
        items: List<CartItem>,
        delivery: OrderState,
        idempotencyKey: String,
        acceptedQuoteId: String?,
        pickupSlotStart: String?,
    ): OrderDto =
        authorized.call {
            require(items.isNotEmpty()) { "The cart is empty" }
            val mode = if (delivery.method == DeliveryMethod.DELIVERY) OrderMode.DELIVERY else OrderMode.PICKUP
            val quoteId = acceptedQuoteId ?: run {
                val quote = apollo.query(CartQuoteQuery(mode)).execute().requireData().cart
                if (quote.unavailable.isNotEmpty()) {
                    throw IllegalStateException("Some cart items are no longer available")
                }
                if (quote.quoteError != null) throw IllegalStateException(quote.quoteError)
                val freshQuote = quote.quote ?: throw IllegalStateException("The API could not create a checkout quote")
                val freshQuoteId = freshQuote.quoteId
                    ?: throw IllegalStateException("The API could not issue a checkout quote ID")
                freshQuoteId
            }
            val input = checkoutInput(items, delivery, mode, idempotencyKey, quoteId, pickupSlotStart)
            val order = try {
                apollo.mutation(CheckoutCartMutation(input)).execute().requireData().checkoutCart
            } catch (reconfirm: CartQuoteReconfirmationException) {
                val latest = if (reconfirm.quoteId != null && reconfirm.total != null) {
                    reconfirm.quoteId to reconfirm.total
                } else {
                    val freshQuote = apollo.query(CartQuoteQuery(mode)).execute().requireData().cart.quote
                        ?: throw reconfirm
                    freshQuote.quoteId to Money.fromMajorUnits(freshQuote.total)
                }
                throw CartPriceChangedException(latest.first, latest.second)
            }
            order.toOrderDto()
        }

    private fun checkoutInput(
        items: List<CartItem>,
        delivery: OrderState,
        mode: OrderMode,
        idempotencyKey: String,
        quoteId: String,
        pickupSlotStart: String?,
    ): CheckoutCartInput {
        val storeId = items.mapNotNull { it.storeId }.distinct().singleOrNull()
        val address = if (mode == OrderMode.DELIVERY && delivery.addressId.isNullOrBlank()) delivery.address.toLocationInput() else null
        return CheckoutCartInput(
            mode = mode,
            storeId = Optional.present(storeId),
            address = Optional.present(address),
            addressId = Optional.present(delivery.addressId.takeIf { mode == OrderMode.DELIVERY }),
            idempotencyKey = Optional.present(idempotencyKey.ifBlank { UUID.randomUUID().toString() }),
            quoteId = Optional.present(quoteId),
            pickupSlotStart = Optional.present(pickupSlotStart),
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
            pickup = pickupSlotStart?.toString()?.let(::PickupDto),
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
                val total = (newQuote?.get("total") as? Number)?.let(Money::fromMajorUnits)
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
            "SLOT_FULL" -> 409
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

class CartQuoteReconfirmationException(val code: String, val quoteId: String?, val total: Money?) :
    RuntimeException("The customer must review a current cart quote")

class CartPriceChangedException(val quoteId: String?, val total: Money?) :
    RuntimeException("Cart prices changed; customer confirmation is required")
