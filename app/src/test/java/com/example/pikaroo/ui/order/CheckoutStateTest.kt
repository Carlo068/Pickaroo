package com.example.pikaroo.ui.order

import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.common.money.Money
import org.junit.Assert.*
import org.junit.Test

class CheckoutStateTest {
    private val cart = CartUiState(listOf(CartItem("1", "Pan", 3.5, "", 2)))

    @Test fun emptyCartAndMissingMethodCannotContinue() {
        assertFalse(OrderState().canReview(cart))
        assertFalse(OrderState(DeliveryMethod.PICKUP).canReview(CartUiState()))
    }

    @Test fun pickupHasNoDeliveryFee() {
        val state = OrderState(DeliveryMethod.PICKUP)
        assertTrue(state.canReview(cart))
        assertEquals(Money.ZERO, state.deliveryFee(cart))
        assertEquals(Money.fromMajorUnits(7.0), state.total(cart))
    }

    @Test fun deliveryRequiresAddressAndIncludesFee() {
        val state = OrderState(DeliveryMethod.DELIVERY)
        assertFalse(state.canReview(cart))
        assertFalse(state.copy(address = "   ").canReview(cart))
        assertTrue(state.copy(address = "Calle 1").canReview(cart))
        assertEquals(Money.fromMajorUnits(9.99), state.total(cart))
    }

    @Test fun changingMethodPreservesAddressAndRecalculatesTotal() {
        val delivery = OrderState(DeliveryMethod.DELIVERY, "Calle 1")
        val pickup = delivery.copy(method = DeliveryMethod.PICKUP)
        assertEquals("Calle 1", pickup.address)
        assertEquals(Money.fromMajorUnits(7.0), pickup.total(cart))
        assertEquals(Money.fromMajorUnits(9.99), pickup.copy(method = DeliveryMethod.DELIVERY).total(cart))
    }
}
