package com.example.pikaroo.ui.driver

import com.example.pikaroo.common.ui.SIGN_OUT_CONFIRM_TAG
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.driver.model.AvailableOrderDto
import com.example.pikaroo.ui.driver.view.DriverHomeContent
import com.example.pikaroo.ui.orders.model.MapPoint
import com.example.pikaroo.ui.orders.view.OSM_MAP_TAG
import com.example.pikaroo.ui.driver.view.DriverTestTags
import com.example.pikaroo.ui.driver.view.DriverTrackingUi
import com.example.pikaroo.ui.driver.viewmodel.DriverHomeState
import com.example.pikaroo.ui.navigation.NavTestTags
import com.example.pikaroo.ui.orders.model.DeliveryDto
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderStatus
import com.example.pikaroo.ui.orders.model.ShopSummaryDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DriverHomeContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val shop = ShopSummaryDto("shop_2", "Panadería La Espiga", "Avenida Muestra 45", 19.4194, -99.1625)

    private fun available(id: String, fee: Double = 1.5) = AvailableOrderDto(
        id = id, shop = shop, delivery = DeliveryDto("Calle Falsa 9, Col. Roma Norte", 19.42, -99.16, null),
        deliveryFee = fee, itemsCount = 3, createdAt = "2026-10-20T15:10:00Z"
    )

    private val carrying = OrderDto(
        id = "order_1009", shopId = "shop_2", customerId = "user_3", fulfilment = Fulfilment.DELIVERY,
        status = OrderStatus.OUT_FOR_DELIVERY, items = emptyList(), subtotal = 0.0, deliveryFee = 1.5, total = 1.5,
        pickup = null, delivery = DeliveryDto("Avenida Demo 310", 19.418, -99.145, "user_5"),
        createdAt = "2026-10-20T14:50:00Z", shop = shop
    )

    private class Calls {
        val accepted = mutableListOf<String>()
        val online = mutableListOf<Boolean>()
        val switched = mutableListOf<RoleMode>()
        var logouts = 0
        var dismissed = 0
        var pickups = 0
        var deliveries = 0
        var permissionRequests = 0
        val simulate = mutableListOf<Boolean>()
    }

    private fun show(
        state: DriverHomeState,
        modes: List<RoleMode> = emptyList(),
        calls: Calls = Calls(),
        tracking: DriverTrackingUi = DriverTrackingUi()
    ): Calls {
        composeRule.setContent {
            DriverHomeContent(
                state = state,
                displayName = "Repartidor Demo",
                otherModes = modes,
                onSwitchMode = { calls.switched += it },
                onLogout = { calls.logouts++ },
                onOnlineChange = { calls.online += it },
                onAccept = { calls.accepted += it },
                onPickup = { calls.pickups++ },
                onDeliver = { calls.deliveries++ },
                onDismissMessage = { calls.dismissed++ },
                tracking = tracking,
                onRequestPermission = { calls.permissionRequests++ },
                onSimulateChange = { calls.simulate += it }
            )
        }
        return calls
    }

    @Test
    fun availableOrdersShowTheRouteTheEarningsAndAnAcceptButton() {
        show(DriverHomeState(available = listOf(available("order_1010", fee = 1.5)), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.available("order_1010")).assertExists()
        composeRule.onNodeWithText("Pedido #1010").assertExists()
        composeRule.onNodeWithText("Ganas \$1.50").assertExists()
        composeRule.onNodeWithText("Panadería La Espiga · Avenida Muestra 45").assertExists()
        composeRule.onNodeWithText("Calle Falsa 9, Col. Roma Norte").assertExists()
        composeRule.onNodeWithText("3 productos").assertExists()
        composeRule.onNodeWithTag(DriverTestTags.accept("order_1010")).assertIsEnabled()
    }

    @Test
    fun tappingAcceptReportsTheRightOrder() {
        val calls = show(DriverHomeState(available = listOf(available("order_1"), available("order_2")), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.accept("order_2")).performScrollTo().performClick()

        assertEquals(listOf("order_2"), calls.accepted)
    }

    @Test
    fun whileAcceptingEveryButtonIsDisabledAndTheChosenOneSaysSo() {
        show(
            DriverHomeState(
                available = listOf(available("order_1"), available("order_2")),
                isLoading = false,
                acceptingId = "order_1"
            )
        )

        composeRule.onNodeWithTag(DriverTestTags.accept("order_1")).assertIsNotEnabled()
        composeRule.onNodeWithTag(DriverTestTags.accept("order_2")).assertIsNotEnabled()
        composeRule.onNodeWithText("Aceptando…").assertExists()
    }

    @Test
    fun anEmptyListSaysThereAreNoOrders() {
        show(DriverHomeState(isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.EMPTY).assertExists()
    }

    @Test
    fun whileLoadingNeitherTheListNorTheEmptyMessageShows() {
        show(DriverHomeState(isLoading = true))

        composeRule.onNodeWithTag(DriverTestTags.EMPTY).assertDoesNotExist()
    }

    @Test
    fun offlineDriversAreToldToTurnAvailabilityOn() {
        show(DriverHomeState(isOnline = false, isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.OFFLINE).assertExists()
        composeRule.onNodeWithTag(DriverTestTags.EMPTY).assertDoesNotExist()
    }

    @Test
    fun theAvailabilitySwitchReportsItsNewValue() {
        val calls = show(DriverHomeState(isOnline = true, isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.ONLINE_SWITCH).performClick()

        assertEquals(listOf(false), calls.online)
    }

    @Test
    fun aDeliveryInProgressHidesTheAvailableOrders() {
        show(DriverHomeState(current = carrying, available = listOf(available("order_1010")), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.current("order_1009")).assertExists()
        composeRule.onNodeWithText("Pedido #1009").assertExists()
        composeRule.onNodeWithText("En camino").assertExists()
        composeRule.onNodeWithText("Avenida Demo 310").assertExists()
        composeRule.onNodeWithTag(DriverTestTags.available("order_1010")).assertDoesNotExist()
    }

    @Test
    fun aMessageIsShownAndCanBeDismissed() {
        val calls = show(DriverHomeState(message = UiText.Res(R.string.driver_error_taken), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.MESSAGE).assertTextContains("Otro repartidor", substring = true)
        composeRule.onNodeWithTag(DriverTestTags.MESSAGE_DISMISS).performClick()

        assertEquals(1, calls.dismissed)
    }

    @Test
    fun aLoadingErrorIsShownWithoutHidingTheList() {
        show(DriverHomeState(available = listOf(available("order_1")), error = UiText.Res(R.string.error_offline_retrying), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.ERROR).assertExists()
        composeRule.onNodeWithTag(DriverTestTags.available("order_1")).assertExists()
    }

    @Test
    fun modeSwitchAndLogoutAreAvailableAtTheBottom() {
        val calls = show(DriverHomeState(isLoading = false), modes = listOf(RoleMode.CUSTOMER))

        composeRule.onNodeWithTag(NavTestTags.switchTo(RoleMode.CUSTOMER)).performScrollTo().performClick()
        composeRule.onNodeWithText("Cerrar sesión").performScrollTo().performClick()
        assertEquals(0, calls.logouts)
        composeRule.onNodeWithTag(SIGN_OUT_CONFIRM_TAG).performClick()

        assertEquals(listOf(RoleMode.CUSTOMER), calls.switched)
        assertEquals(1, calls.logouts)
    }

    private fun carryingAt(status: OrderStatus) = carrying.copy(status = status)

    @Test
    fun anOrderToCollectShowsTheShopAndThePickupButton() {
        val calls = show(DriverHomeState(current = carryingAt(OrderStatus.DRIVER_ASSIGNED), isLoading = false))

        composeRule.onNodeWithText("Ve a recoger el pedido a").assertExists()
        composeRule.onNodeWithText("Panadería La Espiga · Avenida Muestra 45").assertExists()
        composeRule.onNodeWithTag(DriverTestTags.DELIVER_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(DriverTestTags.PICKUP_BUTTON).assertTextContains("Marcar como recogido")

        composeRule.onNodeWithTag(DriverTestTags.PICKUP_BUTTON).performScrollTo().performClick()

        assertEquals(1, calls.pickups)
        assertEquals(0, calls.deliveries)
    }

    @Test
    fun anOrderOnTheWayShowsTheAddressAndTheDeliveredButton() {
        val calls = show(DriverHomeState(current = carryingAt(OrderStatus.OUT_FOR_DELIVERY), isLoading = false))

        composeRule.onNodeWithText("Entrega el pedido en").assertExists()
        composeRule.onNodeWithText("Avenida Demo 310").assertExists()
        composeRule.onNodeWithTag(DriverTestTags.PICKUP_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(DriverTestTags.DELIVER_BUTTON).assertTextContains("Marcar como entregado")

        composeRule.onNodeWithTag(DriverTestTags.DELIVER_BUTTON).performScrollTo().performClick()

        assertEquals(1, calls.deliveries)
        assertEquals(0, calls.pickups)
    }

    @Test
    fun theActiveDeliveryShowsTheRouteOnAMap() {
        show(DriverHomeState(current = carryingAt(OrderStatus.DRIVER_ASSIGNED), isLoading = false))

        composeRule.onNodeWithTag(OSM_MAP_TAG).assertExists()
    }

    @Test
    fun whileTheActionIsRunningTheButtonIsDisabled() {
        show(DriverHomeState(current = carryingAt(OrderStatus.DRIVER_ASSIGNED), acting = true, isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.PICKUP_BUTTON).assertIsNotEnabled().assertTextContains("Guardando…")
    }

    @Test
    fun theCompletionMessageIsShown() {
        show(DriverHomeState(message = UiText.Res(R.string.driver_delivery_completed), isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.MESSAGE).assertTextContains("¡Entrega completada!")
    }

    private val onTheWay = carrying.copy(status = OrderStatus.OUT_FOR_DELIVERY)

    @Test
    fun withoutLocationPermissionTheDriverIsAskedForIt() {
        val calls = show(
            DriverHomeState(current = onTheWay, isLoading = false),
            tracking = DriverTrackingUi(needsPermission = true)
        )

        composeRule.onNodeWithTag(DriverTestTags.LOCATION_PERMISSION).assertExists()
        composeRule.onNodeWithTag(DriverTestTags.TRACKING_ACTIVE).assertDoesNotExist()

        composeRule.onNodeWithTag(DriverTestTags.LOCATION_PERMISSION_BUTTON).performScrollTo().performClick()

        assertEquals(1, calls.permissionRequests)
    }

    @Test
    fun whileSharingTheDriverSeesTheIndicator() {
        show(
            DriverHomeState(current = onTheWay, isLoading = false),
            tracking = DriverTrackingUi(isSharing = true)
        )

        composeRule.onNodeWithTag(DriverTestTags.TRACKING_ACTIVE).assertExists()
        composeRule.onNodeWithText("Compartiendo tu ubicación con el cliente").assertExists()
        composeRule.onNodeWithTag(DriverTestTags.LOCATION_PERMISSION).assertDoesNotExist()
    }

    @Test
    fun neitherPromptNorIndicatorShowWhenThereIsNothingToShare() {
        show(DriverHomeState(current = onTheWay, isLoading = false))

        composeRule.onNodeWithTag(DriverTestTags.LOCATION_PERMISSION).assertDoesNotExist()
        composeRule.onNodeWithTag(DriverTestTags.TRACKING_ACTIVE).assertDoesNotExist()
    }

    @Test
    fun theDriversOwnPositionAppearsOnTheirMap() {
        show(
            DriverHomeState(current = onTheWay, isLoading = false),
            tracking = DriverTrackingUi(isSharing = true, driverPosition = MapPoint(19.4250, -99.1400))
        )

        val description = composeRule.onNodeWithTag(OSM_MAP_TAG).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.StateDescription)
        assertTrue(description!!.endsWith("driver=19.4250,-99.1400"))
    }

    @Test
    fun theDemoRouteSwitchOnlyExistsWhenItIsEnabled() {
        show(DriverHomeState(isLoading = false), tracking = DriverTrackingUi(showSimulateToggle = false))
        composeRule.onNodeWithTag(DriverTestTags.SIMULATE_SWITCH).assertDoesNotExist()
    }

    @Test
    fun theDemoRouteSwitchReportsItsValue() {
        val calls = show(DriverHomeState(isLoading = false), tracking = DriverTrackingUi(showSimulateToggle = true))

        composeRule.onNodeWithTag(DriverTestTags.SIMULATE_SWITCH).performClick()

        assertEquals(listOf(true), calls.simulate)
    }
}
