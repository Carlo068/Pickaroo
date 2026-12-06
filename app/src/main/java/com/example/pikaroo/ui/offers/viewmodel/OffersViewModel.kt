package com.example.pikaroo.ui.offers.viewmodel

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
import com.example.pikaroo.ui.offers.model.OffersState
import com.example.pikaroo.ui.products.data.CatalogGroupMapper
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import com.example.pikaroo.ui.products.model.Product
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class OffersViewModel(private val repository: ProductsRepository) : ViewModel() {
    var state by mutableStateOf(OffersState())
        private set

    private var loadJob: Job? = null
    private var requestKey: String? = null
    private var requestedStoreId: String? = null
    private var requestedGroups: List<CatalogGroupDto> = emptyList()
    private var productsByGroup: Map<String, List<Product>> = emptyMap()
    private var allOffers: List<Product> = emptyList()

    fun load(storeId: String?, groups: List<CatalogGroupDto>, catalogLoading: Boolean) {
        requestedStoreId = storeId
        requestedGroups = groups
        if (catalogLoading) {
            loadJob?.cancel()
            requestKey = null
            if (state.storeId != storeId) {
                productsByGroup = emptyMap()
                allOffers = emptyList()
                state = OffersState(storeId = storeId, isLoading = true)
            } else {
                state = state.copy(isLoading = true, error = null)
            }
            return
        }

        if (storeId.isNullOrBlank()) {
            loadJob?.cancel()
            requestKey = null
            state = OffersState()
            return
        }

        val activeGroups = CatalogGroupMapper.activeForStore(groups, storeId)
            .filter { it.rule.equals(ACTIVE_OFFERS_RULE, ignoreCase = true) }
        val key = "$storeId|${activeGroups.joinToString { "${it.id}:${it.startsAt}:${it.endsAt}" }}"
        if (key == requestKey) return

        requestKey = key
        loadJob?.cancel()
        productsByGroup = emptyMap()
        allOffers = emptyList()
        state = OffersState(storeId = storeId, groups = activeGroups, isLoading = true)

        loadJob = viewModelScope.launch {
            try {
                val grouped = if (activeGroups.isEmpty()) {
                    emptyMap()
                } else coroutineScope {
                    activeGroups.map { group ->
                        async { group.id to loadCollection(group.id, storeId) }
                    }.awaitAll().toMap()
                }
                val candidates = if (activeGroups.isEmpty()) {
                    // When no dynamic offer collection is configured, the public products query
                    // supplies the complete active catalog instead of only the current 48-item page.
                    repository.getProducts(storeId)
                } else {
                    grouped.values.flatten()
                }
                val offers = candidates.asSequence()
                    .filter { it.storeId == storeId && it.hasLiveDiscount() }
                    .distinctBy { it.id }
                    .toList()

                productsByGroup = grouped.mapValues { (_, products) ->
                    products.filter { it.storeId == storeId && it.hasLiveDiscount() }.distinctBy { it.id }
                }
                allOffers = offers
                state = OffersState(
                    storeId = storeId,
                    groups = activeGroups,
                    products = offers,
                    isLoading = false,
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                state = OffersState(
                    storeId = storeId,
                    groups = activeGroups,
                    isLoading = false,
                    error = ApiErrorMessageMapper.fromThrowable(error),
                )
            }
        }
    }

    fun selectGroup(groupId: String?) {
        val selectedProducts = if (groupId == null) allOffers else productsByGroup[groupId].orEmpty()
        state = state.copy(selectedGroupId = groupId, products = selectedProducts)
    }

    fun retry() {
        requestKey = null
        load(requestedStoreId, requestedGroups, catalogLoading = false)
    }

    private suspend fun loadCollection(groupId: String, storeId: String): List<Product> {
        val products = mutableListOf<Product>()
        var offset = 0
        while (true) {
            val page = repository.getCollectionProducts(groupId, storeId, limit = COLLECTION_PAGE_SIZE, offset = offset)
            products += page
            if (page.size < COLLECTION_PAGE_SIZE) return products
            offset += page.size
        }
    }

    private fun Product.hasLiveDiscount(): Boolean =
        activeDiscountPercent > 0.0 && (originalPrice ?: price) > price

    companion object {
        private const val ACTIVE_OFFERS_RULE = "ACTIVE_OFFERS"
        private const val COLLECTION_PAGE_SIZE = 48

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { OffersViewModel(appContainer().productsRepository) }
        }
    }
}
