package com.example.pikaroo.ui.shop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.Shop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ShopSelectionUiState(
    val shops: List<Shop> = emptyList(),
    val selectedShopId: String? = null,
    val isLoading: Boolean = false,
    val error: UiText? = null,
)

class ShopSelectionViewModel(private val repository: ShopRepository) : ViewModel() {
    private val _state = MutableStateFlow(ShopSelectionUiState(selectedShopId = repository.selectedShopId()))
    val state = _state.asStateFlow()

    init { loadShops() }

    fun select(shop: Shop) {
        if (_state.value.shops.none { it.id == shop.id }) return
        repository.selectShop(shop.id)
        _state.value = _state.value.copy(selectedShopId = shop.id)
    }

    fun loadShops() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val shops = repository.getActiveShops()
                val selectedId = repository.selectedShopId()?.takeIf { id -> shops.any { it.id == id } }
                if (repository.selectedShopId() != null && selectedId == null) repository.clearSelection()
                _state.value = ShopSelectionUiState(shops = shops, selectedShopId = selectedId)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = error.message?.let(UiText::Raw) ?: UiText.Res(R.string.products_error_unknown),
                )
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ShopSelectionViewModel(appContainer().shopRepository) }
        }
    }
}
