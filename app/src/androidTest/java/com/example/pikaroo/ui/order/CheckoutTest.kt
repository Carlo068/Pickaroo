package com.example.pikaroo.ui.order

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.ui.order.view.OrderView
import com.example.pikaroo.ui.order.viewmodel.OrderViewModel
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.PickupAvailability
import com.example.pikaroo.ui.shop.model.PickupSlot
import com.example.pikaroo.ui.shop.model.Shop
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.R
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CheckoutTest {
    @get:Rule val compose = createComposeRule()
    private val cart = CartUiState(listOf(CartItem("1", "Pan", 3.5, "", 2)))
    private class PickupRepository : ShopRepository {
        override suspend fun getActiveShops(): List<Shop> = emptyList()
        override fun selectedShopId() = "shop-1"
        override fun selectShop(shopId: String) = Unit
        override fun clearSelection() = Unit
        override suspend fun pickupAvailability(storeId: String) = PickupAvailability(
            configured = true,
            slots = listOf(
                PickupSlot("2026-12-06T17:00:00Z", "2026-12-06T18:00:00Z", 2, 0, false),
                PickupSlot("2026-12-06T18:00:00Z", "2026-12-06T19:00:00Z", 2, 1, true),
            ),
        )
    }

    @Test fun pickupReviewsAndPassesDraftWithoutPlacingOrderItself() {
        var confirmed: OrderState? = null
        val viewModel = OrderViewModel()
        compose.setContent {
            MaterialTheme {
                OrderView(cart = cart, viewModel = viewModel,
                    onConfirmOrder = { confirmed = it })
            }
        }
        // Without a method the button says what is missing instead of opening the review.
        compose.onNodeWithTag("checkout_review").performClick()
        compose.onNodeWithTag("checkout_problem").assertTextEquals("Elige pickup o domicilio para continuar.")
        compose.onNodeWithText("Pickup").performScrollTo().performClick()
        compose.onNodeWithTag("checkout_problem").assertDoesNotExist()
        compose.onNodeWithTag("checkout_total").performScrollTo().assertTextEquals("Total: $7.00")
        compose.onNodeWithTag("checkout_review").performClick()
        compose.onNodeWithText("Revisa tu pedido").assertIsDisplayed()
        compose.onNodeWithText("Confirmar pedido").performClick()
        compose.runOnIdle { assertEquals(DeliveryMethod.PICKUP, confirmed?.method) }
    }

    @Test fun deliveryCannotContinueWithoutAddress() {
        val viewModel = OrderViewModel()
        compose.setContent { MaterialTheme { OrderView(cart = cart, viewModel = viewModel) } }
        compose.onNodeWithText("Domicilio").performClick()
        compose.onNodeWithTag("checkout_review").performClick()
        compose.onNodeWithText("Revisa tu pedido").assertDoesNotExist()
        compose.onNodeWithTag("checkout_address").assertTextContains("Agrega una dirección para continuar.")
        compose.onNodeWithTag("checkout_total").assertTextEquals("Total: $9.99")
    }

    @Test fun pickupPickerDisablesFullTimesAndRequiresAnAvailableChoice() {
        val viewModel = OrderViewModel(PickupRepository())
        compose.setContent { MaterialTheme { OrderView(cart = cart, viewModel = viewModel) } }
        compose.onNodeWithText("Pickup").performClick()
        compose.waitUntil(5_000) { viewModel.pickupAvailability.slots.size == 2 }

        compose.onNodeWithTag("pickup_slot_0").assertIsNotEnabled()
        compose.onNodeWithTag("checkout_review").performClick()
        compose.onNodeWithText("Revisa tu pedido").assertDoesNotExist()
        compose.onNodeWithTag("checkout_problem").assertExists()
        compose.onNodeWithTag("pickup_slot_1").performScrollTo().performClick()
        compose.onNodeWithTag("checkout_problem").assertDoesNotExist()
        compose.onNodeWithTag("checkout_review").assertIsEnabled()
        compose.runOnIdle { assertEquals("2026-12-06T18:00:00Z", viewModel.state.pickupSlotStart) }
    }

    @Test fun pickupReviewStaysBlockedUntilSlotConfigurationLoads() {
        val availability = CompletableDeferred<PickupAvailability>()
        val repository = object : ShopRepository {
            override suspend fun getActiveShops(): List<Shop> = emptyList()
            override fun selectedShopId() = "shop-1"
            override fun selectShop(shopId: String) = Unit
            override fun clearSelection() = Unit
            override suspend fun pickupAvailability(storeId: String) = availability.await()
        }
        val viewModel = OrderViewModel(repository)
        compose.setContent { MaterialTheme { OrderView(cart = cart, viewModel = viewModel) } }
        compose.onNodeWithText("Pickup").performClick()
        compose.onNodeWithTag("checkout_review").assertIsNotEnabled()
        compose.runOnIdle { availability.complete(PickupAvailability(configured = false)) }
        compose.waitUntil(5_000) { !viewModel.isLoadingPickupSlots }
        compose.onNodeWithTag("checkout_review").assertIsEnabled()
    }

    @Test fun pickupSlotConflictIsVisibleAndRefreshesAvailability() {
        val viewModel = OrderViewModel(PickupRepository())
        compose.setContent {
            MaterialTheme {
                OrderView(
                    cart = cart,
                    viewModel = viewModel,
                    saveError = UiText.Res(R.string.checkout_pickup_slot_full),
                    pickupSlotConflict = true,
                )
            }
        }
        compose.onNodeWithTag("checkout_save_error").assertIsDisplayed()
        compose.waitUntil(5_000) { viewModel.pickupAvailability.slots.size == 2 }
    }
}
