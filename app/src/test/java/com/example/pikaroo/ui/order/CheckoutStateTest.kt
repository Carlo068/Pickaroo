package com.example.pikaroo.ui.order

import com.example.pikaroo.ui.order.model.CheckoutProblem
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

    @Test fun firstProblemNamesWhatIsMissing() {
        assertEquals(CheckoutProblem.METHOD, OrderState().firstProblem(cart))
        val pickup = OrderState(DeliveryMethod.PICKUP, pickupSlotRequired = true)
        assertEquals(CheckoutProblem.PICKUP_SLOT, pickup.firstProblem(cart))
        assertNull(pickup.copy(pickupSlotStart = "2026-12-06T18:00:00Z").firstProblem(cart))
        assertNull(OrderState(DeliveryMethod.PICKUP).firstProblem(cart))
        val delivery = OrderState(DeliveryMethod.DELIVERY)
        assertEquals(CheckoutProblem.ADDRESS, delivery.copy(address = "  ").firstProblem(cart))
        assertNull(delivery.copy(address = "Calle 1").firstProblem(cart))
        // A signed-in customer chooses a saved address: text alone is not enough.
        val server = cart.copy(isServerBacked = true)
        assertEquals(CheckoutProblem.ADDRESS, delivery.copy(address = "Calle 1").firstProblem(server))
        assertNull(delivery.copy(addressId = "a1").firstProblem(server))
    }

    @Test fun changingMethodPreservesAddressAndRecalculatesTotal() {
        val delivery = OrderState(DeliveryMethod.DELIVERY, "Calle 1")
        val pickup = delivery.copy(method = DeliveryMethod.PICKUP)
        assertEquals("Calle 1", pickup.address)
        assertEquals(Money.fromMajorUnits(7.0), pickup.total(cart))
        assertEquals(Money.fromMajorUnits(9.99), pickup.copy(method = DeliveryMethod.DELIVERY).total(cart))
    }

    @Test fun emptyServerCartNeverShowsPendingQuote() {
        val empty = CartUiState(isServerBacked = true)
        assertFalse(empty.isQuotePending(DeliveryMethod.PICKUP))
        assertFalse(empty.needsQuote(DeliveryMethod.DELIVERY))
        assertTrue(empty.copy(isLoading = true).isQuotePending(DeliveryMethod.PICKUP))
    }

    @Test fun serverCartWithItemsIsPendingUntilQuoteMatchesMethod() {
        val server = cart.copy(isServerBacked = true, serverItemCount = 2, quoteMode = DeliveryMethod.PICKUP)
        assertFalse(server.isQuotePending(DeliveryMethod.PICKUP))
        assertTrue(server.isQuotePending(DeliveryMethod.DELIVERY))
        assertTrue(server.needsQuote(DeliveryMethod.DELIVERY))
        assertFalse(server.needsQuote(DeliveryMethod.PICKUP))
        assertFalse(cart.isQuotePending(DeliveryMethod.DELIVERY))
    }
}
