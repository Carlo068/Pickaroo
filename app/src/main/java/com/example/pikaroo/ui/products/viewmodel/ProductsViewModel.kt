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
import kotlinx.coroutines.delay
import com.example.pikaroo.common.network.ApiErrorMessageMapper

class ProductsViewModel(
    private val repository: ProductsRepository,
    private val favoritesRepository: ProductFavoritesRepository? = null,
    private val shopRepository: ShopRepository? = null,
) : ViewModel() {
    private var catalogLoad: Job? = null
    private var searchLoad: Job? = null
    var state by mutableStateOf(ProductsState(favoriteProductIds = favoritesRepository?.favorites().orEmpty()))
        private set

    init {
        Log.d("ProductsViewModel", "Loading the selected store catalog from the repository")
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
                val catalog = repository.getStoreCatalog(selectedStoreId, limit = 48)
                val products = catalog.products
                
                Log.d("ProductsViewModel", "Productos recibidos: ${products.size}")
                
                val resolvedStoreId = selectedStoreId ?: products.firstNotNullOfOrNull { it.storeId }
                val storeProducts = products.filter { resolvedStoreId == null || it.storeId == resolvedStoreId }
                val categoryNames = catalog.categories.ifEmpty { storeProducts.map { it.category }.distinct().sorted() }
                val categories = listOf(ALL_CATEGORIES) + categoryNames
                
                state = state.copy(
                    products = products,
                    stores = stores,
                    filteredProducts = storeProducts,
                    categories = categories,
                    selectedStoreId = resolvedStoreId,
                    catalogGroups = catalog.groups,
                    packages = catalog.packages,
                    portfolios = catalog.portfolios,
                    homeBanners = catalog.banners.sortedBy { it.slot },
                    portfoliosLoading = false,
                    portfoliosError = null,
                    hasMoreProducts = catalog.hasMoreProducts,
                    isLoadingMoreProducts = false,
                    isLoading = false,
                    error = null
                )
                if (state.searchQuery.isNotBlank()) searchProducts(state.searchQuery, force = true)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("ProductsViewModel", "Error cargando productos", e)
                state = state.copy(
                    isLoading = false,
                    isLoadingMoreProducts = false,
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
        if (filtered.isEmpty() && state.hasMoreProducts) loadMoreProducts()
    }

    fun selectStore(storeId: String) {
        if (storeId == state.selectedStoreId) return
        shopRepository?.selectShop(storeId)
        state = state.copy(
            selectedStoreId = storeId,
            selectedCategory = ALL_CATEGORIES,
            selectedCollectionId = null,
            selectedProductId = null,
            products = emptyList(),
            filteredProducts = emptyList(),
            categories = listOf(ALL_CATEGORIES),
            homeBanners = emptyList(),
            catalogGroups = emptyList(),
            packages = emptyList(),
            hasMoreProducts = false,
            isLoading = true,
            isLoadingMoreProducts = false,
            paginationError = null,
            searchResults = emptyList(),
            hasMoreSearchResults = false,
            isSearching = state.searchQuery.isNotBlank(),
            error = null,
            portfolios = emptyList(),
        )
        fetchProducts(storeId)
        if (state.searchQuery.isNotBlank()) searchProducts(state.searchQuery, force = true)
    }

    fun searchProducts(query: String, force: Boolean = false) {
        val normalizedQuery = query.trim()
        if (!force && normalizedQuery == state.searchQuery && (normalizedQuery.isBlank() || state.searchResults.isNotEmpty() || state.isSearching)) return
        searchLoad?.cancel()
        state = state.copy(searchQuery = normalizedQuery, searchResults = emptyList(), hasMoreSearchResults = false, isSearching = normalizedQuery.isNotBlank(), searchError = null)
        if (normalizedQuery.isBlank()) return
        if (state.isLoading && state.selectedStoreId == null) return
        val storeId = state.selectedStoreId
        searchLoad = viewModelScope.launch {
            delay(250)
            try {
                val results = repository.searchProducts(storeId, normalizedQuery, limit = 48, offset = 0)
                if (state.searchQuery != normalizedQuery || state.selectedStoreId != storeId) return@launch
                state = state.copy(searchResults = results, hasMoreSearchResults = results.size == 48, isSearching = false, searchError = null)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (state.searchQuery != normalizedQuery || state.selectedStoreId != storeId) return@launch
                Log.e("ProductsViewModel", "Error buscando productos", e)
                state = state.copy(isSearching = false, searchError = ApiErrorMessageMapper.fromThrowable(e))
            }
        }
    }

    fun clearSearchAndFilters() {
        searchLoad?.cancel()
        val storeProducts = state.products.filter { state.selectedStoreId == null || it.storeId == state.selectedStoreId }
        state = state.copy(
            searchQuery = "",
            searchResults = emptyList(),
            hasMoreSearchResults = false,
            isSearching = false,
            searchError = null,
            selectedCategory = ALL_CATEGORIES,
            selectedCollectionId = null,
            selectedProductId = null,
            filteredProducts = storeProducts,
        )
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

    fun loadMoreProducts() {
        val storeId = state.selectedStoreId ?: return
        val searchQuery = state.searchQuery
        if (searchQuery.isNotBlank()) {
            if (!state.hasMoreSearchResults || state.isLoading || state.isLoadingMoreProducts) return
            val offset = state.searchResults.size
            state = state.copy(isLoadingMoreProducts = true, paginationError = null)
            viewModelScope.launch {
                try {
                    val nextPage = repository.searchProducts(storeId, searchQuery, limit = 48, offset = offset)
                    if (state.selectedStoreId != storeId || state.searchQuery != searchQuery) return@launch
                    val results = (state.searchResults + nextPage).distinctBy { it.id }
                    state = state.copy(searchResults = results, hasMoreSearchResults = nextPage.size == 48, isLoadingMoreProducts = false, paginationError = null)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (state.selectedStoreId != storeId || state.searchQuery != searchQuery) return@launch
                    state = state.copy(isLoadingMoreProducts = false, paginationError = ApiErrorMessageMapper.fromThrowable(e))
                }
            }
            return
        }
        if (!state.hasMoreProducts || state.isLoading || state.isLoadingMoreProducts || state.selectedCollectionId != null) return
        val currentCount = state.products.size
        state = state.copy(isLoadingMoreProducts = true, paginationError = null)
        viewModelScope.launch {
            try {
                val nextPage = repository.getStoreCatalog(storeId, limit = 48, offset = currentCount)
                if (state.selectedStoreId != storeId) return@launch
                val products = (state.products + nextPage.products).distinctBy { it.id }
                val filtered = when (state.selectedCategory) {
                    FAVORITES_CATEGORY -> products.filter { it.id in state.favoriteProductIds }
                    ALL_CATEGORIES -> products
                    else -> products.filter { it.category == state.selectedCategory }
                }
                state = state.copy(
                    products = products,
                    filteredProducts = filtered,
                    hasMoreProducts = nextPage.hasMoreProducts,
                    isLoadingMoreProducts = false,
                    paginationError = null,
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (state.selectedStoreId != storeId) return@launch
                state = state.copy(isLoadingMoreProducts = false, paginationError = ApiErrorMessageMapper.fromThrowable(e))
            }
        }
    }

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
