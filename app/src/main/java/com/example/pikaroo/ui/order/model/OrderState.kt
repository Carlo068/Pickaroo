package com.example.pikaroo.ui.order.model

import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.common.money.Money

enum class DeliveryMethod { PICKUP, DELIVERY }

/** What the customer still has to fill in before reviewing the order. */
enum class CheckoutProblem { METHOD, PICKUP_SLOT, ADDRESS }

data class OrderState(
    val method: DeliveryMethod? = null,
    val address: String = "",
    val addressId: String? = null,
    val pickupSlotStart: String? = null,
    val pickupSlotRequired: Boolean = false,
) {
    /** The first missing choice, in screen order, or null when the form is complete. */
    fun firstProblem(cart: CartUiState): CheckoutProblem? = when {
        method == null -> CheckoutProblem.METHOD
        method == DeliveryMethod.PICKUP && pickupSlotRequired && pickupSlotStart.isNullOrBlank() -> CheckoutProblem.PICKUP_SLOT
        method == DeliveryMethod.DELIVERY && (if (cart.isServerBacked) addressId else address).isNullOrBlank() -> CheckoutProblem.ADDRESS
        else -> null
    }

    fun canReview(cart: CartUiState): Boolean = !cart.isEmpty && firstProblem(cart) == null && cart.quoteReady &&
        (!cart.isServerBacked || cart.quoteMode == method)

    fun deliveryFee(cart: CartUiState): Money =
        if (cart.isEmpty || method != DeliveryMethod.DELIVERY) Money.ZERO else cart.deliveryFee

    fun total(cart: CartUiState): Money = if (cart.isServerBacked && cart.quoteMode == method) cart.total else cart.subtotal + deliveryFee(cart)
}
