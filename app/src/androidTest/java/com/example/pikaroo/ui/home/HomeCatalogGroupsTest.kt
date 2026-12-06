package com.example.pikaroo.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.pikaroo.ui.home.view.HomeCatalogGroupsSection
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeCatalogGroupsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun activeCollectionIsShownAndOpensItsCatalogGroup() {
        val group = CatalogGroupDto(
            id = "weekly-offers",
            name = "Ofertas de la semana",
            slug = "ofertas-semana",
            description = "Productos seleccionados para esta semana",
            storeId = "store-a",
            rule = "CURATED",
            categoryId = null,
            productIds = listOf("product-a"),
            imageUrl = "",
            imageAlt = "",
            priority = 10,
            position = 0,
            startsAt = null,
            endsAt = null,
        )
        var openedGroupId: String? = null

        composeRule.setContent {
            MaterialTheme {
                HomeCatalogGroupsSection(
                    groups = listOf(group),
                    isLoading = false,
                    error = null,
                    onRetry = {},
                    onOpenGroup = { openedGroupId = it.id },
                )
            }
        }

        composeRule.onNodeWithText("Ofertas de la semana").assertIsDisplayed()
        composeRule.onNodeWithTag("home_catalog_group_weekly-offers").performClick()
        composeRule.runOnIdle { assertEquals("weekly-offers", openedGroupId) }
    }
}
