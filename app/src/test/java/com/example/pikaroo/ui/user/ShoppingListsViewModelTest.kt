package com.example.pikaroo.ui.user

import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.ui.user.data.ShoppingListRepository
import com.example.pikaroo.ui.user.model.SavedShoppingList
import com.example.pikaroo.ui.user.model.SavedShoppingListItem
import com.example.pikaroo.ui.user.viewmodel.ShoppingListsViewModel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ShoppingListsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class Repository : ShoppingListRepository {
        var lists = listOf(SavedShoppingList("l1", "Compra semanal", listOf(SavedShoppingListItem("p1", "Manzanas", 2, "s1", "Centro", true))))
        var requested: Pair<String, String>? = null
        var failure: Exception? = null
        override suspend fun list() = lists
        override suspend fun addToCart(listId: String, storeId: String) {
            failure?.let { throw it }
            requested = listId to storeId
        }
    }

    @Test fun `loads persisted lists and adds selected branch to cart`() = runTest {
        val repository = Repository()
        val viewModel = ShoppingListsViewModel(repository)
        runCurrent()
        assertEquals("Compra semanal", viewModel.state.lists.single().name)
        var refreshed = false

        viewModel.addToCart("l1", "s1") { refreshed = true }
        runCurrent()

        assertEquals("l1" to "s1", repository.requested)
        assertTrue(refreshed)
        assertEquals(R.string.user_list_added_to_cart, viewModel.state.noticeRes)
        assertFalse(viewModel.state.isLoading)
    }

    @Test fun `maps a different branch cart to a safe retry message`() = runTest {
        val repository = Repository().apply { failure = IllegalStateException("CART_STORE_MISMATCH") }
        val viewModel = ShoppingListsViewModel(repository)
        runCurrent()

        viewModel.addToCart("l1", "s2") {}
        runCurrent()

        assertEquals(R.string.user_list_error_cart_store, viewModel.state.errorRes)
    }
}
