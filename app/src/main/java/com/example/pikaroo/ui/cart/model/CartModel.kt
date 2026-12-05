package com.example.pikaroo.ui.cart.model

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.common.money.Money
import java.util.Locale

data class CartItem(
    val productId: String,
    val name: String,
    val price: Money,
    val imageUrl: String,
    val quantity: Int,
    val packageId: String? = null,
    val storeId: String? = null,
    val availableQuantity: Int? = null,
) {
    val cartKey: String get() = packageId?.let { "package:$it" } ?: productId
    val lineTotal: Money get() = price * quantity

    constructor(productId: String, name: String, price: Double, imageUrl: String, quantity: Int,
                packageId: String? = null, storeId: String? = null, availableQuantity: Int? = null) :
        this(productId, name, Money.fromMajorUnits(price), imageUrl, quantity, packageId, storeId, availableQuantity)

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
    val quoteSubtotal: Money? = null,
    val quoteDeliveryFee: Money? = null,
    val quoteTotal: Money? = null,
    val quoteMode: DeliveryMethod? = null,
    val quoteError: String? = null,
    val isServerBacked: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val itemCount: Int get() = serverItemCount ?: (items.sumOf { it.quantity } + unavailable.sumOf { it.quantity })
    val subtotal: Money get() = quoteSubtotal ?: items.fold(Money.ZERO) { sum, item -> sum + item.lineTotal }
    val deliveryFee: Money get() = quoteDeliveryFee ?: if (items.isEmpty()) Money.ZERO else DELIVERY_FEE
    val total: Money get() = quoteTotal ?: subtotal + deliveryFee
    val isEmpty: Boolean get() = itemCount == 0
    val quoteReady: Boolean get() = !isServerBacked || (quoteId != null && unavailable.isEmpty() && quoteError == null)

    companion object {
        val DELIVERY_FEE = Money.fromCents(299)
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

fun formatPrice(amount: Money): String = String.format(Locale.US, "$%s", amount.toDecimalString())
fun formatPrice(amount: Double): String = formatPrice(Money.fromMajorUnits(amount))
