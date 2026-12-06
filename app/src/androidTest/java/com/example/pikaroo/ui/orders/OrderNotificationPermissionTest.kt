package com.example.pikaroo.ui.orders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.pikaroo.ui.orders.view.OrderNotificationPermissionTestTags
import com.example.pikaroo.ui.orders.view.OrdersContent
import com.example.pikaroo.ui.orders.view.OrdersTestTags
import com.example.pikaroo.ui.orders.viewmodel.OrdersUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OrderNotificationPermissionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun denyingNotificationAccessLeavesOrderScreenUsableAndOffersSettingsAction() {
        var actionCount = 0
        compose.setContent {
            OrdersContent(
                state = OrdersUiState(isLoading = false),
                onBack = {},
                onOpenOrder = {},
                showNotificationPermission = true,
                permissionActionLabel = "Manage notification settings",
                onNotificationPermission = { actionCount++ },
            )
        }

        compose.onNodeWithTag(OrderNotificationPermissionTestTags.CARD).assertIsDisplayed()
        compose.onNodeWithTag(OrdersTestTags.EMPTY).assertIsDisplayed()
        compose.onNodeWithTag(OrderNotificationPermissionTestTags.ACTION).performClick()
        compose.runOnIdle { assertEquals(1, actionCount) }
        compose.onNodeWithTag(OrdersTestTags.EMPTY).assertIsDisplayed()
    }
}
