package com.example.pikaroo.ui.user

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.UserDto
import com.example.pikaroo.ui.orders.model.OrderNotificationDto
import com.example.pikaroo.ui.user.model.UserState
import com.example.pikaroo.ui.user.view.UserContent
import com.example.pikaroo.ui.user.view.UserTestTags
import com.example.pikaroo.ui.theme.PikarooTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserOrderNotificationsTest {
    @get:Rule val compose = createComposeRule()

    private val profile = MeResponse(
        UserDto("customer-1", "Test Customer", "customer@pickaroo.test"),
        listOf(RoleAssignment("customer")),
        emptyList()
    )

    @Test fun emptyStateIsVisibleForAnAuthenticatedCustomer() {
        compose.setContent {
            PikarooTheme { UserContent(UserState(profile = profile)) }
        }

        compose.onNodeWithTag(UserTestTags.NOTIFICATIONS_SECTION).assertExists()
        compose.onNodeWithTag(UserTestTags.NOTIFICATIONS_EMPTY).performScrollTo().assertExists()
    }

    @Test fun unreadUpdateOpensItsOrder() {
        var openedOrder: String? = null
        val notification = OrderNotificationDto(
            id = "notice-1",
            orderId = "order-1",
            orderNumber = "1001",
            storeName = "Centro",
            mode = "PICKUP",
            status = "READY",
            occurredAt = "2026-12-06T00:00:00Z"
        )
        compose.setContent {
            PikarooTheme {
                UserContent(
                    state = UserState(profile = profile, orderNotifications = listOf(notification)),
                    onOpenNotification = { _, orderId -> openedOrder = orderId }
                )
            }
        }

        compose.onNodeWithTag(UserTestTags.NOTIFICATIONS_UNREAD).performScrollTo().assertExists().performClick()
        assertEquals("order-1", openedOrder)
    }
}
