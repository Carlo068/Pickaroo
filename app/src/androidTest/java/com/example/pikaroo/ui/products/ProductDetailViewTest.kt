package com.example.pikaroo.ui.products

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.cart.model.ComboItemDto
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.view.ProductDetailScreen
import com.example.pikaroo.ui.products.view.ProductDetailTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ProductDetailViewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun productDetailShowsPriceStockDiscountAndAddsChosenQuantity() {
        val product = Product(
            id = "apple",
            name = "Pink Lady Apples",
            description = "Crisp apples from the local orchard.",
            price = 32.50,
            imageUrl = "",
            category = "Fruit",
            storeId = "store-1",
            activeDiscountPercent = 35.0,
            originalPrice = 50.0,
            stock = 8,
            storeName = "Pickaroo Centro",
        )
        var addedQuantity = 0

        compose.setContent {
            var quantity by remember { mutableIntStateOf(1) }
            MaterialTheme {
                ProductDetailScreen(
                    product = product,
                    bundle = null,
                    quantity = quantity,
                    isLoading = false,
                    error = null,
                    onBack = {},
                    onRetry = {},
                    onQuantityChange = { quantity = it.coerceIn(1, product.stock!!) },
                    onAddProduct = { _, count -> addedQuantity = count },
                    onAddBundle = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag(ProductDetailTestTags.TITLE).assertTextEquals("Pink Lady Apples")
        compose.onNodeWithTag(ProductDetailTestTags.DISCOUNT).assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.STOCK).assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.INCREASE).performClick()
        compose.onNodeWithTag(ProductDetailTestTags.QUANTITY).assertTextEquals("2")
        compose.onNodeWithTag(ProductDetailTestTags.ADD).performClick()
        compose.runOnIdle { assertEquals(2, addedQuantity) }
    }

    @Test
    fun bundleDetailListsProductComponentsAndTheirQuantities() {
        val bundle = ComboDto(
            id = "bbq-pack",
            name = "Weekend BBQ Pack",
            description = "A bundle for a backyard barbecue.",
            price = Money.fromMajorUnits(249.0),
            imageUrl = "",
            shopId = "store-1",
            shopName = "Pickaroo Centro",
            items = listOf(
                ComboItemDto("steak", "Ribeye steak", 2, ""),
                ComboItemDto("onion", "White onion", 3, ""),
            ),
            availableStock = 4,
            alaCarteTotal = Money.fromMajorUnits(299.0),
            savings = Money.fromMajorUnits(50.0),
        )
        var addedBundleQuantity = 0

        compose.setContent {
            var quantity by remember { mutableIntStateOf(1) }
            MaterialTheme {
                ProductDetailScreen(
                    product = null,
                    bundle = bundle,
                    quantity = quantity,
                    isLoading = false,
                    error = null,
                    onBack = {},
                    onRetry = {},
                    onQuantityChange = { quantity = it.coerceIn(1, bundle.availableStock!!) },
                    onAddProduct = { _, _ -> },
                    onAddBundle = { _, count -> addedBundleQuantity = count },
                )
            }
        }

        compose.onNodeWithTag(ProductDetailTestTags.TITLE).assertTextEquals("Weekend BBQ Pack")
        compose.onNodeWithTag(ProductDetailTestTags.BUNDLE_ITEMS).assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.bundleItem("steak")).assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.bundleItem("onion")).assertIsDisplayed()
        compose.onNodeWithText("× 2").assertIsDisplayed()
        compose.onNodeWithText("× 3").assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.SAVINGS).assertIsDisplayed()
        compose.onNodeWithTag(ProductDetailTestTags.ADD).performClick()
        compose.runOnIdle { assertEquals(1, addedBundleQuantity) }
    }
}
