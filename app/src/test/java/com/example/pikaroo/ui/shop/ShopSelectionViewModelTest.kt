package com.example.pikaroo.ui.shop

import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.R
import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.Shop
import com.example.pikaroo.ui.shop.viewmodel.ShopSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ShopSelectionViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class Repository : ShopRepository {
        val shops = listOf(Shop("shop_1", "Pickaroo Centro"), Shop("shop_2", "Pickaroo Norte"))
        var selected: String? = null
        var failure: Exception? = null
        override suspend fun getActiveShops(): List<Shop> { failure?.let { throw it }; return shops }
        override fun selectedShopId() = selected
        override fun selectShop(shopId: String) { selected = shopId }
        override fun clearSelection() { selected = null }
    }

    @Test fun `loads shops and saves the selection for the next launch`() {
        val repository = Repository()
        val viewModel = ShopSelectionViewModel(repository)

        assertEquals(repository.shops, viewModel.state.value.shops)
        viewModel.select(repository.shops[1])

        assertEquals("shop_2", repository.selectedShopId())
        assertEquals("shop_2", viewModel.state.value.selectedShopId)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test fun `an inactive saved shop is cleared from persisted selection`() {
        val repository = Repository().apply { selected = "removed-shop" }
        val viewModel = ShopSelectionViewModel(repository)

        assertEquals(null, repository.selectedShopId())
        assertEquals(null, viewModel.state.value.selectedShopId)
    }

    @Test fun `a failed load shows a translated message instead of the technical one`() {
        val repository = Repository().apply { failure = java.io.IOException("Unable to resolve host") }
        val viewModel = ShopSelectionViewModel(repository)
        assertEquals(UiText.Res(R.string.common_error_network), viewModel.state.value.error)

        repository.failure = null
        viewModel.loadShops()
        assertEquals(null, viewModel.state.value.error)
        assertEquals(repository.shops, viewModel.state.value.shops)
    }
}
