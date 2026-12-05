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
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.products.model.ALL_CATEGORIES
import com.example.pikaroo.ui.products.model.FAVORITES_CATEGORY
import com.example.pikaroo.ui.products.model.ProductsState
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import com.example.pikaroo.common.network.ApiErrorMessageMapper

class ProductsViewModel(
    private val repository: ProductsRepository,
    private val favoritesRepository: ProductFavoritesRepository? = null,
    private val shopRepository: ShopRepository? = null,
) : ViewModel() {
    private var catalogLoad: Job? = null
    var state by mutableStateOf(ProductsState(favoriteProductIds = favoritesRepository?.favorites().orEmpty()))
        private set

    init {
        Log.d("ProductsViewModel", "Iniciando fetchProducts con Retrofit...")
        fetchProducts()
    }

    private fun fetchProducts(preferredStoreId: String? = shopRepository?.selectedShopId()) {
        catalogLoad?.cancel()
        catalogLoad = viewModelScope.launch {
            state = state.copy(isLoading = true, error = null)
            try {
                val stores = repository.getStores()
                val selectedStoreId = preferredStoreId?.takeIf { id -> stores.any { it.id == id } }
                    ?: stores.firstOrNull()?.id
                    ?: preferredStoreId
                if (selectedStoreId != null && selectedStoreId != shopRepository?.selectedShopId()) {
                    shopRepository?.selectShop(selectedStoreId)
                }
                val products = repository.getProducts(selectedStoreId)
                
                Log.d("ProductsViewModel", "Productos recibidos: ${products.size}")
                
                val resolvedStoreId = selectedStoreId ?: products.firstNotNullOfOrNull { it.storeId }
                val storeProducts = products.filter { resolvedStoreId == null || it.storeId == resolvedStoreId }
                val categoryNames = storeProducts.map { it.category }.distinct().sorted()
                val categories = listOf(ALL_CATEGORIES) + categoryNames
                
                state = state.copy(
                    products = products,
                    stores = stores,
                    filteredProducts = storeProducts,
                    categories = categories,
                    selectedStoreId = resolvedStoreId,
                    isLoading = false,
                    error = null
                )
                loadPortfolios(resolvedStoreId)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("ProductsViewModel", "Error cargando productos", e)
                state = state.copy(
                    isLoading = false,
                    error = ApiErrorMessageMapper.fromThrowable(e)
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
        shopRepository?.selectShop(storeId)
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
        fetchProducts(storeId)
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
                state = state.copy(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(e))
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
                    if (product.storeId != null && product.storeId != state.selectedStoreId) {
                        selectStore(product.storeId)
                        catalogLoad?.join()
                    }
                    state = state.copy(products = state.products.filterNot { it.id == product.id } + product, filteredProducts = listOf(product), selectedCategory = ALL_CATEGORIES, selectedCollectionId = null, selectedProductId = productId, isLoading = false, error = null)
                }
            } catch (e: Exception) {
                state = state.copy(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(e))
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
                state = state.copy(portfoliosLoading = false, portfoliosError = ApiErrorMessageMapper.fromThrowable(e))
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
            initializer { ProductsViewModel(appContainer().productsRepository, appContainer().productFavoritesRepository, appContainer().shopRepository) }
        }
    }
}
