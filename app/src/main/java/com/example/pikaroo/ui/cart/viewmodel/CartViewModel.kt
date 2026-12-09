package com.example.pikaroo.ui.cart.viewmodel

import com.example.pikaroo.common.network.ApiErrorMessageMapper
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.cart.data.CartPreferences
import com.example.pikaroo.ui.cart.data.CartStorage
import com.example.pikaroo.ui.cart.data.ShopperCartRepository
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import com.example.pikaroo.ui.order.model.DeliveryMethod

/**
 * Dueño del carrito. Recibe un [CartStorage] para poder probarse sin Android
 * (en las pruebas se usa uno en memoria); en la app se usa [CartPreferences].
 */
class CartViewModel(private val storage: CartStorage, private val remote: ShopperCartRepository? = null) : ViewModel() {
    private val remoteMutationMutex = Mutex()

    private val _uiState = MutableStateFlow(
        if (remote == null) CartUiState(storage.load()) else CartUiState(isServerBacked = true, isLoading = true)
    )
    val uiState: StateFlow<CartUiState> = _uiState.asStateFlow()

    init { if (remote != null) refresh() }

    fun add(product: Product) {
        add(product, 1)
    }

    fun add(product: Product, quantity: Int) {
        val requested = quantity.coerceAtLeast(1)
        if (remote != null) {
            val currentQuantity = _uiState.value.items.firstOrNull { it.cartKey == product.id }?.quantity
                ?: _uiState.value.unavailable.firstOrNull { it.cartKey == product.id }?.quantity
                ?: 0
            val remaining = product.stock?.minus(currentQuantity) ?: 0
            val amount = requested.coerceAtMost(remaining)
            if (amount <= 0) return
            mutate { remote.add(CartItem.from(product, amount), amount) }
            return
        }
        val items = _uiState.value.items
        val existing = items.find { it.cartKey == product.id }
        val remaining = product.stock?.minus(existing?.quantity ?: 0)
        val amount = remaining?.let { requested.coerceAtMost(it) } ?: requested
        if (amount <= 0) return
        val updated = if (existing == null) {
            items + CartItem.from(product, amount)
        } else {
            items.map { if (it.cartKey == product.id) CartItem.from(product, it.quantity + amount) else it }
        }
        commit(updated)
    }

    fun add(combo: ComboDto) {
        add(combo, 1)
    }

    fun add(combo: ComboDto, quantity: Int) {
        val requested = quantity.coerceAtLeast(1)
        if (remote != null) {
            val cartKey = "package:${combo.id}"
            val currentQuantity = _uiState.value.items.firstOrNull { it.cartKey == cartKey }?.quantity
                ?: _uiState.value.unavailable.firstOrNull { it.cartKey == cartKey }?.quantity
                ?: 0
            val remaining = combo.availableStock?.minus(currentQuantity) ?: 0
            val amount = requested.coerceAtMost(remaining)
            if (amount <= 0) return
            mutate { remote.add(CartItem.from(combo, amount), amount) }
            return
        }
        val existing = _uiState.value.items.find { it.cartKey == "package:${combo.id}" }
        val remaining = combo.availableStock?.minus(existing?.quantity ?: 0)
        val amount = remaining?.let { requested.coerceAtMost(it) } ?: requested
        if (amount <= 0) return
        val updated = if (existing == null) {
            _uiState.value.items + CartItem.from(combo, amount)
        } else {
            _uiState.value.items.map { if (it.cartKey == "package:${combo.id}") CartItem.from(combo, it.quantity + amount) else it }
        }
        commit(updated)
    }

    fun increment(productId: String) {
        val item = _uiState.value.items.find { it.cartKey == productId } ?: return
        if (!item.canIncrease) return
        if (remote != null) { changeQuantity(productId, 1); return }
        commit(_uiState.value.items.map {
            if (it.cartKey == productId) it.copy(quantity = it.quantity + 1) else it
        })
    }

    fun decrement(productId: String) {
        if (remote != null) { changeQuantity(productId, -1); return }
        commit(_uiState.value.items
            .map { if (it.cartKey == productId) it.copy(quantity = it.quantity - 1) else it }
            .filter { it.quantity > 0 })
    }

    fun remove(productId: String) {
        if (remote != null) {
            val item = _uiState.value.items.find { it.cartKey == productId } ?: _uiState.value.unavailable
                .find { it.cartKey == productId }
                ?.let { CartItem(it.productId ?: it.packageId.orEmpty(), it.name, 0.0, "", it.quantity, packageId = it.packageId) }
                ?: return
            mutate { remote.remove(item, _uiState.value.quoteMode ?: DeliveryMethod.PICKUP) }
            return
        }
        commit(_uiState.value.items.filterNot { it.cartKey == productId })
    }

    /** Descuenta solo el snapshot confirmado: conserva artículos añadidos durante el guardado. */
    fun removeOrderedItems(ordered: List<CartItem>) {
        if (remote != null) { refresh(_uiState.value.quoteMode ?: DeliveryMethod.PICKUP); return }
        val quantities = ordered.associate { it.cartKey to it.quantity }
        commit(_uiState.value.items.map {
            it.copy(quantity = it.quantity - (quantities[it.cartKey] ?: 0))
        }.filter { it.quantity > 0 })
    }

    fun clear() {
        if (remote != null) {
            _uiState.value.items.toList().forEach { item -> mutate { remote.remove(item, DeliveryMethod.PICKUP) } }
            return
        }
        commit(emptyList())
    }

    fun refresh(mode: DeliveryMethod = DeliveryMethod.PICKUP) {
        if (remote != null) mutate { remote.refresh(mode) }
    }

    private fun changeQuantity(key: String, delta: Int) {
        val item = _uiState.value.items.find { it.cartKey == key } ?: return
        val quantity = (item.quantity + delta).coerceAtLeast(0)
        if (delta > 0 && (item.availableQuantity == null || quantity > item.availableQuantity)) return
        mutate { remote!!.setQuantity(item, quantity, _uiState.value.quoteMode ?: DeliveryMethod.PICKUP) }
    }

    private fun mutate(action: suspend () -> CartUiState) {
        viewModelScope.launch {
            try {
                remoteMutationMutex.withLock {
                    _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                    _uiState.value = action()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = ApiErrorMessageMapper.fromThrowable(error))
            }
        }
    }

    private fun commit(items: List<CartItem>) {
        _uiState.value = CartUiState(items)
        storage.save(items)
    }

    companion object {
        fun factory(context: Context, remote: ShopperCartRepository? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val userId = appContext.appContainer().sessionRepository.userId().ifBlank { "guest" }
                CartViewModel(CartPreferences(appContext, userId), remote)
            }
        }
    }
}
