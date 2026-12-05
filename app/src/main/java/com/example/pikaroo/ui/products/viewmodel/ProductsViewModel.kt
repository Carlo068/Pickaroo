package com.example.pikaroo.ui.products.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.data.ProductFavoritesRepository
import com.example.pikaroo.ui.products.model.ALL_CATEGORIES
import com.example.pikaroo.ui.products.model.FAVORITES_CATEGORY
import com.example.pikaroo.ui.products.model.ProductsState
import kotlinx.coroutines.launch
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText

class ProductsViewModel(
    private val repository: ProductsRepository,
    private val favoritesRepository: ProductFavoritesRepository? = null
) : ViewModel() {
    var state by mutableStateOf(ProductsState(favoriteProductIds = favoritesRepository?.favorites().orEmpty()))
        private set

    init {
        Log.d("ProductsViewModel", "Iniciando fetchProducts con Retrofit...")
        fetchProducts()
    }

    private fun fetchProducts() {
        viewModelScope.launch {
            state = state.copy(isLoading = true)
            try {
                val products = repository.getProducts()
                val stores = repository.getStores()
                
                Log.d("ProductsViewModel", "Productos recibidos: ${products.size}")
                
                val selectedStoreId = state.selectedStoreId?.takeIf { id -> stores.any { it.id == id } }
                    ?: stores.firstOrNull()?.id
                    ?: products.firstNotNullOfOrNull { it.storeId }
                val storeProducts = products.filter { selectedStoreId == null || it.storeId == selectedStoreId }
                val categoryNames = storeProducts.map { it.category }.distinct().sorted()
                val categories = listOf(ALL_CATEGORIES) + categoryNames
                
                state = state.copy(
                    products = products,
                    stores = stores,
                    filteredProducts = storeProducts,
                    categories = categories,
                    selectedStoreId = selectedStoreId,
                    isLoading = false,
                    error = null
                )
                loadPortfolios(selectedStoreId)
            } catch (e: Exception) {
                Log.e("ProductsViewModel", "Error cargando productos", e)
                state = state.copy(
                    isLoading = false,
                    error = e.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.products_error_unknown)
                )
            }
        }
    }

    fun retry() {
        if (!state.isLoading) fetchProducts()
    }

    fun selectCategory(category: String) {
        val storeProducts = state.products.filter { state.selectedStoreId == null || it.storeId == state.selectedStoreId }
        val filtered = if (category == ALL_CATEGORIES) {
            storeProducts
        } else if (category == FAVORITES_CATEGORY) {
            storeProducts.filter { it.id in state.favoriteProductIds }
        } else {
            storeProducts.filter { it.category == category }
        }
        state = state.copy(
            selectedCategory = category,
            selectedCollectionId = null,
            selectedProductId = null,
            filteredProducts = filtered
        )
    }

    fun selectStore(storeId: String) {
        if (storeId == state.selectedStoreId) return
        val storeProducts = state.products.filter { it.storeId == storeId }
        state = state.copy(
            selectedStoreId = storeId,
            selectedCategory = ALL_CATEGORIES,
            selectedCollectionId = null,
            selectedProductId = null,
            homeBanners = emptyList(),
            portfolios = emptyList(),
            filteredProducts = storeProducts,
            categories = listOf(ALL_CATEGORIES) + storeProducts.map { it.category }.distinct().sorted(),
        )
        loadPortfolios(storeId)
    }

    fun openCollection(collectionId: String, storeId: String? = state.selectedStoreId) {
        val resolvedStoreId = storeId ?: return
        if (resolvedStoreId != state.selectedStoreId) selectStore(resolvedStoreId)
        state = state.copy(selectedCategory = ALL_CATEGORIES, selectedCollectionId = collectionId, selectedProductId = null, isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val products = repository.getCollectionProducts(collectionId, resolvedStoreId)
                state = state.copy(filteredProducts = products, isLoading = false, error = null)
            } catch (e: Exception) {
                state = state.copy(isLoading = false, error = e.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.products_error_unknown))
            }
        }
    }

    fun openProduct(productId: String) {
        state = state.copy(selectedCategory = ALL_CATEGORIES, selectedCollectionId = null, selectedProductId = productId, isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val product = repository.getProduct(productId)
                if (product == null) {
                    state = state.copy(filteredProducts = emptyList(), isLoading = false)
                } else {
                    if (product.storeId != null && product.storeId != state.selectedStoreId) selectStore(product.storeId)
                    state = state.copy(products = state.products.filterNot { it.id == product.id } + product, filteredProducts = listOf(product), selectedCategory = ALL_CATEGORIES, selectedCollectionId = null, selectedProductId = productId, isLoading = false, error = null)
                }
            } catch (e: Exception) {
                state = state.copy(isLoading = false, error = e.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.products_error_unknown))
            }
        }
    }

    private fun loadPortfolios(storeId: String?) {
        if (storeId == null) {
            state = state.copy(portfolios = emptyList(), homeBanners = emptyList(), portfoliosLoading = false, portfoliosError = null)
            return
        }
        viewModelScope.launch {
            state = state.copy(portfoliosLoading = true, portfoliosError = null)
            try {
                val content = repository.getStorefrontContent(storeId)
                state = state.copy(portfolios = content.portfolios, homeBanners = content.banners.sortedBy { it.slot }, portfoliosLoading = false, portfoliosError = null)
            } catch (e: Exception) {
                state = state.copy(portfoliosLoading = false, portfoliosError = e.message?.let { UiText.Raw(it) } ?: UiText.Res(R.string.products_error_unknown))
            }
        }
    }

    fun retryPortfolios() = loadPortfolios(state.selectedStoreId)

    /** Returns false for guests, whose favorite action should route to sign-in. */
    fun toggleFavorite(productId: String): Boolean {
        val favorites = favoritesRepository?.toggle(productId) ?: return false
        state = state.copy(
            favoriteProductIds = favorites,
            filteredProducts = if (state.selectedCategory == FAVORITES_CATEGORY) {
                state.products.filter { (state.selectedStoreId == null || it.storeId == state.selectedStoreId) && it.id in favorites }
            } else state.filteredProducts
        )
        return true
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ProductsViewModel(appContainer().productsRepository, appContainer().productFavoritesRepository) }
        }
    }
}
