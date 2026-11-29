package com.example.pikaroo.ui.cart.model

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.order.model.DeliveryMethod
import java.util.Locale

data class CartItem(
    val productId: String,
    val name: String,
    val price: Double,
    val imageUrl: String,
    val quantity: Int,
    val packageId: String? = null,
    val storeId: String? = null,
    val availableQuantity: Int? = null,
) {
    val cartKey: String get() = packageId?.let { "package:$it" } ?: productId
    val lineTotal: Double get() = price * quantity

    companion object {
        fun from(product: Product, quantity: Int = 1) = CartItem(
            productId = product.id,
            name = product.name,
            price = product.price,
            imageUrl = product.imageUrl,
            quantity = quantity,
            storeId = product.storeId,
        )

        fun from(combo: ComboDto, quantity: Int = 1) = CartItem(
            productId = combo.id,
            name = combo.name,
            price = combo.price,
            imageUrl = combo.imageUrl,
            quantity = quantity,
            packageId = combo.id,
            storeId = combo.shopId,
        )
    }
}

data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val unavailable: List<UnavailableCartItem> = emptyList(),
    val serverItemCount: Int? = null,
    val storeId: String? = null,
    val storeName: String? = null,
    val quoteId: String? = null,
    val quoteSubtotal: Double? = null,
    val quoteDeliveryFee: Double? = null,
    val quoteTotal: Double? = null,
    val quoteMode: DeliveryMethod? = null,
    val quoteError: String? = null,
    val isServerBacked: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val itemCount: Int get() = serverItemCount ?: (items.sumOf { it.quantity } + unavailable.sumOf { it.quantity })
    val subtotal: Double get() = quoteSubtotal ?: items.sumOf { it.lineTotal }
    val deliveryFee: Double get() = quoteDeliveryFee ?: if (items.isEmpty()) 0.0 else DELIVERY_FEE
    val total: Double get() = quoteTotal ?: subtotal + deliveryFee
    val isEmpty: Boolean get() = itemCount == 0
    val quoteReady: Boolean get() = !isServerBacked || (quoteId != null && unavailable.isEmpty() && quoteError == null)

    companion object {
        const val DELIVERY_FEE = 2.99
    }
}

data class UnavailableCartItem(
    val productId: String?,
    val packageId: String?,
    val name: String,
    val quantity: Int,
    val reason: String,
    val availableQuantity: Int,
) {
    val cartKey: String get() = packageId?.let { "package:$it" } ?: productId.orEmpty()
}

fun formatPrice(amount: Double): String = String.format(Locale.US, "$%.2f", amount)
