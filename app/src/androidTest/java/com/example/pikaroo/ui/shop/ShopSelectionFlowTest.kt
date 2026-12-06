package com.example.pikaroo.ui.shop

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import com.example.pikaroo.R
import com.example.pikaroo.ui.home.view.HomeView
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import com.example.pikaroo.ui.products.view.CatalogStoreSelectorTestTags
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.Shop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShopSelectionFlowTest {
    @get:Rule val compose = createComposeRule()

    private class Products : ProductsRepository {
        val requestedShopIds = mutableListOf<String?>()
        private val stores = listOf(CatalogStoreDto("store-1", "Pickaroo Centro"), CatalogStoreDto("store-2", "Pickaroo Norte"))
        override suspend fun getProducts(storeId: String?): List<Product> {
            requestedShopIds += storeId
            return emptyList()
        }
        override suspend fun getStores() = stores
    }

    private class Shops : ShopRepository {
        private val shops = listOf(Shop("store-1", "Pickaroo Centro"), Shop("store-2", "Pickaroo Norte"))
        private var selectedId: String? = null
        override suspend fun getActiveShops() = shops
        override fun selectedShopId() = selectedId
        override fun selectShop(shopId: String) { selectedId = shopId }
        override fun clearSelection() { selectedId = null }
    }

    @Test fun selectingAndChangingShopPersistsAndReloadsTheShopCatalog() {
        val products = Products()
        val shops = Shops()
        val viewModel = ProductsViewModel(products, shopRepository = shops)
        val cartItemCount = mutableIntStateOf(0)
        var clearedCartCount = 0

        compose.setContent {
            MaterialTheme {
                HomeView(
                    viewModel = viewModel,
                    onOpenProducts = {},
                    onOpenCollection = {},
                    onOpenBanner = {},
                    cartItemCount = cartItemCount.intValue,
                    onClearCart = { clearedCartCount++ },
                )
            }
        }

        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(CatalogStoreSelectorTestTags.HOME_PICKER).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(10_000) { shops.selectedShopId() == "store-1" }
        compose.onNodeWithTag(CatalogStoreSelectorTestTags.HOME_PICKER).assertTextContains("Pickaroo Centro", substring = true)
        assertEquals("Catalog requests use the selected store", "store-1", products.requestedShopIds.last())

        cartItemCount.intValue = 1
        compose.onNodeWithTag(CatalogStoreSelectorTestTags.HOME_PICKER).performClick()
        compose.onNodeWithTag(CatalogStoreSelectorTestTags.option("store-2")).performClick()
        val confirmLabel = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.shop_picker_change_cart_confirm)
        compose.onNodeWithText(confirmLabel).assertExists()
        compose.onNodeWithText(confirmLabel).performClick()

        compose.waitUntil(10_000) { shops.selectedShopId() == "store-2" }
        assertEquals(1, clearedCartCount)
        assertEquals("Changing stores reloads the catalog", "store-2", products.requestedShopIds.last())
    }
}
