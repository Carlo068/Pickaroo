package com.example.pikaroo.ui.products.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.network.ApiErrorMessageMapper
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.shop.data.ShopRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class ProductDetailState(
    val product: Product? = null,
    val bundle: ComboDto? = null,
    val quantity: Int = 1,
    val isLoading: Boolean = true,
    val error: UiText? = null,
)

class ProductDetailViewModel(
    private val repository: ProductsRepository,
    private val shopRepository: ShopRepository,
) : ViewModel() {
    var state by mutableStateOf(ProductDetailState())
        private set

    fun loadProduct(id: String) {
        state = ProductDetailState(isLoading = true)
        viewModelScope.launch {
            try {
                val product = repository.getProduct(id)
                product?.storeId?.let(shopRepository::selectShop)
                state = ProductDetailState(product = product, isLoading = false)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                state = ProductDetailState(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(error))
            }
        }
    }

    fun loadBundle(id: String) {
        state = ProductDetailState(isLoading = true)
        viewModelScope.launch {
            try {
                val bundle = repository.getPackage(id)
                bundle?.shopId?.let(shopRepository::selectShop)
                state = ProductDetailState(bundle = bundle, isLoading = false)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                state = ProductDetailState(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(error))
            }
        }
    }

    fun retry(productId: String?, bundleId: String?) {
        when {
            productId != null -> loadProduct(productId)
            bundleId != null -> loadBundle(bundleId)
        }
    }

    fun setQuantity(quantity: Int, max: Int?) {
        state = state.copy(quantity = quantity.coerceIn(1, max?.coerceAtLeast(1) ?: Int.MAX_VALUE))
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ProductDetailViewModel(container.productsRepository, container.shopRepository)
            }
        }
    }
}
