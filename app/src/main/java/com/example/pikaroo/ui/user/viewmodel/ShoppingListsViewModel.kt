package com.example.pikaroo.ui.user.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.user.data.ShoppingListRepository
import com.example.pikaroo.ui.user.model.ShoppingListsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ShoppingListsViewModel(private val repository: ShoppingListRepository) : ViewModel() {
    var state by mutableStateOf(ShoppingListsState())
        private set

    init { refresh() }

    fun refresh() {
        if (state.isLoading || state.addingListId != null) return
        state = state.copy(isLoading = true, errorRes = null, noticeRes = null)
        viewModelScope.launch {
            try {
                state = state.copy(lists = repository.list(), isLoading = false, errorRes = null)
            } catch (e: CancellationException) { throw e
            } catch (_: Exception) {
                state = state.copy(isLoading = false, errorRes = R.string.user_lists_error_load)
            }
        }
    }

    fun addToCart(listId: String, storeId: String, onAdded: () -> Unit) {
        if (state.addingListId != null) return
        state = state.copy(addingListId = listId, errorRes = null, noticeRes = null)
        viewModelScope.launch {
            try {
                repository.addToCart(listId, storeId)
                state = state.copy(addingListId = null, noticeRes = R.string.user_list_added_to_cart, errorRes = null)
                onAdded()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                val message = e.message.orEmpty()
                val error = if (message.contains("CART_STORE_MISMATCH")) R.string.user_list_error_cart_store
                    else if (message.contains("SHOPPING_LIST_EMPTY_FOR_STORE")) R.string.user_list_error_store_empty
                    else R.string.user_lists_error_add
                state = state.copy(addingListId = null, errorRes = error)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ShoppingListsViewModel(appContainer().shoppingListRepository) }
        }
    }
}
