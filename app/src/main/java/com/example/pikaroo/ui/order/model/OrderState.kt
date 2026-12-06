package com.example.pikaroo.ui.order.model

import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.common.money.Money

enum class DeliveryMethod { PICKUP, DELIVERY }

data class OrderState(
    val method: DeliveryMethod? = null,
    val address: String = "",
    val addressId: String? = null,
    val pickupSlotStart: String? = null,
    val pickupSlotRequired: Boolean = false,
) {
    fun canReview(cart: CartUiState): Boolean = !cart.isEmpty && method != null &&
        (method == DeliveryMethod.PICKUP && (!pickupSlotRequired || !pickupSlotStart.isNullOrBlank()) ||
            method == DeliveryMethod.DELIVERY && (if (cart.isServerBacked) !addressId.isNullOrBlank() else address.isNotBlank())) && cart.quoteReady &&
        (!cart.isServerBacked || cart.quoteMode == method)

    fun deliveryFee(cart: CartUiState): Money =
        if (cart.isEmpty || method != DeliveryMethod.DELIVERY) Money.ZERO else cart.deliveryFee

    fun total(cart: CartUiState): Money = if (cart.isServerBacked && cart.quoteMode == method) cart.total else cart.subtotal + deliveryFee(cart)
}
