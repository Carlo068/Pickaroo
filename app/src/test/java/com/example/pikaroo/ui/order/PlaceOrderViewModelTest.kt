package com.example.pikaroo.ui.order

import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.common.mock.MockErrors
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.cart.FakeCartStorage
import com.example.pikaroo.ui.cart.data.CartCheckoutRepository
import com.example.pikaroo.ui.cart.data.CartPriceChangedException
import com.example.pikaroo.ui.cart.model.*
import com.example.pikaroo.ui.cart.viewmodel.CartViewModel
import com.example.pikaroo.ui.order.model.*
import com.example.pikaroo.ui.order.viewmodel.PlaceOrderViewModel
import com.example.pikaroo.ui.orders.data.OrdersRepository
import com.example.pikaroo.ui.orders.model.*
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.Shop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

private class CreationRepository : OrdersRepository {
    val requests = mutableListOf<CreateOrderRequest>()
    var result = CompletableDeferred<OrderDto>()
    override suspend fun create(request: CreateOrderRequest): OrderDto { requests += request; return result.await() }
    override suspend fun driverLocation(id: String): DriverLocationDto? = null
    override suspend fun get(id: String): OrderDto = error("Unexpected get")
    override suspend fun listMine(): List<OrderDto> = error("Unexpected list")
    override suspend fun events(id: String): List<OrderEventDto> = error("Unexpected events")
}

private class ReconfirmingCheckout(private val order: OrderDto) : CartCheckoutRepository {
    val acceptedQuoteIds = mutableListOf<String?>()
    override suspend fun checkout(
        items: List<CartItem>,
        delivery: OrderState,
        idempotencyKey: String,
        acceptedQuoteId: String?,
        pickupSlotStart: String?,
    ): OrderDto {
        acceptedQuoteIds += acceptedQuoteId
        if (acceptedQuoteId == null) throw CartPriceChangedException("quote-new", com.example.pikaroo.common.money.Money.fromMajorUnits(9.5))
        return order
    }
}

private class SelectedShopRepository(var selectedId: String? = "shop_2") : ShopRepository {
    override suspend fun getActiveShops(): List<Shop> = emptyList()
    override fun selectedShopId() = selectedId
    override fun selectShop(shopId: String) { selectedId = shopId }
    override fun clearSelection() { selectedId = null }
}

class PlaceOrderViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val item = CartItem("1", "Pan", 3.5, "", 2)
    private val cart = CartUiState(listOf(item))
    private val delivery = OrderState(DeliveryMethod.PICKUP)
    private val shops get() = SelectedShopRepository()
    private fun order() = OrderDto("order_new", "shop_1", "user_1", Fulfilment.PICKUP, OrderStatus.PLACED,
        emptyList(), 7.0, 0.0, 7.0, PickupDto("2026-10-20T20:00:00Z", "ABC123"), null, "2026-10-20T19:00:00Z")

    @Test fun `double tap creates once and cart changes only after successful save`() = runTest {
        val repository = CreationRepository()
        val vm = PlaceOrderViewModel(repository, shopRepository = shops)
        val basket = CartViewModel(FakeCartStorage(cart.items))
        val saved: (OrderDto) -> Unit = { basket.removeOrderedItems(cart.items) }
        vm.place(cart, delivery, saved)
        vm.place(cart, delivery, saved)
        assertEquals(1, repository.requests.size)
        assertEquals(2, basket.uiState.value.itemCount)
        assertTrue(vm.state.value.isSaving)
        repository.result.complete(order())
        runCurrent()
        assertEquals(0, basket.uiState.value.itemCount)
        assertFalse(vm.state.value.isSaving)
    }

    @Test fun `failure preserves cart and retry reuses the same request id`() = runTest {
        val repository = CreationRepository()
        val vm = PlaceOrderViewModel(repository, shopRepository = shops)
        var successes = 0
        vm.place(cart, delivery) { successes++ }
        repository.result.completeExceptionally(IllegalStateException("Offline"))
        runCurrent()
        assertNotNull(vm.state.value.error)
        assertEquals(0, successes)
        repository.result = CompletableDeferred()
        vm.place(cart, delivery) { successes++ }
        assertEquals(repository.requests[0].requestId, repository.requests[1].requestId)
        repository.result.complete(order())
        runCurrent()
        assertEquals(1, successes)
    }

    @Test fun `empty basket and missing address never create an order`() = runTest {
        val repository = CreationRepository()
        val vm = PlaceOrderViewModel(repository, shopRepository = shops)
        vm.place(CartUiState(), delivery) { fail("Should not save") }
        vm.place(cart, OrderState(DeliveryMethod.DELIVERY, " ")) { fail("Should not save") }
        assertTrue(repository.requests.isEmpty())
    }

    @Test fun `changed quote requires confirmation and reuses the accepted quote`() = runTest {
        val checkout = ReconfirmingCheckout(order())
        val vm = PlaceOrderViewModel(CreationRepository(), checkout, shops)
        var successes = 0

        vm.place(cart, delivery) { successes++ }
        runCurrent()
        assertEquals(com.example.pikaroo.common.money.Money.fromMajorUnits(9.5), vm.state.value.updatedQuoteTotal!!)
        assertEquals("quote-new", vm.state.value.acceptedQuoteId)
        assertEquals(0, successes)

        vm.place(cart, delivery) { successes++ }
        runCurrent()
        assertEquals(listOf(null, "quote-new"), checkout.acceptedQuoteIds)
        assertEquals(1, successes)
    }

    @Test fun `SLOT_FULL conflict is mapped to a safe pickup message and can be retried with another slot`() = runTest {
        val checkout = object : CartCheckoutRepository {
            val attemptedSlots = mutableListOf<String?>()
            override suspend fun checkout(
                items: List<CartItem>, delivery: OrderState, idempotencyKey: String,
                acceptedQuoteId: String?, pickupSlotStart: String?,
            ): OrderDto {
                attemptedSlots += pickupSlotStart
                if (attemptedSlots.size == 1) throw MockErrors.conflict("SLOT_FULL")
                return order()
            }
        }
        val vm = PlaceOrderViewModel(CreationRepository(), checkout, shops)
        val first = delivery.copy(pickupSlotRequired = true, pickupSlotStart = "2026-12-06T17:00:00Z")
        vm.place(cart, first) { }
        runCurrent()

        assertTrue(vm.state.value.pickupSlotConflict)
        assertEquals(UiText.Res(R.string.checkout_pickup_slot_full), vm.state.value.error)

        vm.place(cart, first.copy(pickupSlotStart = "2026-12-06T18:00:00Z")) { }
        runCurrent()
        assertEquals(listOf("2026-12-06T17:00:00Z", "2026-12-06T18:00:00Z"), checkout.attemptedSlots)
    }

    @Test fun `order uses the currently selected shop`() = runTest {
        val repository = CreationRepository()
        val vm = PlaceOrderViewModel(repository, shopRepository = shops)

        vm.place(cart, delivery) { }

        assertEquals("shop_2", repository.requests.single().shopId)
    }

    @Test fun `order cannot be created until a shop has been selected`() = runTest {
        val repository = CreationRepository()
        val vm = PlaceOrderViewModel(repository, shopRepository = SelectedShopRepository(null))

        vm.place(cart, delivery) { fail("Should not save without a selected shop") }

        assertTrue(repository.requests.isEmpty())
        assertNotNull(vm.state.value.error)
    }

    @Test fun `items added while an order saves are preserved`() {
        val basket = CartViewModel(FakeCartStorage(cart.items))
        basket.add(Product("1", "Pan", "", 3.5, "", "Panadería"))
        basket.add(Product("2", "Leche", "", 2.0, "", "Lácteos"))
        basket.removeOrderedItems(cart.items)
        assertEquals(listOf("1", "2"), basket.uiState.value.items.map { it.productId })
        assertEquals(listOf(1, 1), basket.uiState.value.items.map { it.quantity })
    }
}
