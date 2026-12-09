package com.example.pikaroo.ui.cart.model

import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.common.money.Money

data class CartItem(
    val productId: String,
    val name: String,
    val price: Money,
    val imageUrl: String,
    val quantity: Int,
    val packageId: String? = null,
    val storeId: String? = null,
    val availableQuantity: Int? = null,
    val originalPrice: Money? = null,
    val discountPercent: Double = 0.0,
    val quotedLineDiscount: Money? = null,
    val quotedLineTotal: Money? = null,
) {
    val cartKey: String get() = packageId?.let { "package:$it" } ?: productId
    val lineTotal: Money get() = quotedLineTotal ?: price * quantity
    val lineDiscount: Money get() = quotedLineDiscount ?: originalPrice?.takeIf { discountPercent > 0.0 }?.let { listPrice ->
        val originalLineTotal = listPrice * quantity
        if (originalLineTotal > lineTotal) originalLineTotal - lineTotal else Money.ZERO
    } ?: Money.ZERO
    val hasDiscount: Boolean get() = discountPercent > 0.0 && lineDiscount > Money.ZERO
    val canIncrease: Boolean get() = availableQuantity?.let { quantity < it } ?: true

    constructor(productId: String, name: String, price: Double, imageUrl: String, quantity: Int,
                packageId: String? = null, storeId: String? = null, availableQuantity: Int? = null,
                originalPrice: Double? = null, discountPercent: Double = 0.0) :
        this(productId, name, Money.fromMajorUnits(price), imageUrl, quantity, packageId, storeId,
            availableQuantity, originalPrice?.let(Money::fromMajorUnits), discountPercent)

    companion object {
        fun from(product: Product, quantity: Int = 1) = CartItem(
            productId = product.id,
            name = product.name,
            price = product.price,
            imageUrl = product.imageUrl,
            quantity = quantity,
            availableQuantity = product.stock,
            originalPrice = product.originalPrice,
            discountPercent = product.activeDiscountPercent,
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
            availableQuantity = combo.availableStock,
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
    val quoteDiscountTotal: Money? = null,
    val quoteDeliveryFee: Money? = null,
    val quoteTotal: Money? = null,
    val quoteMode: DeliveryMethod? = null,
    val quoteError: String? = null,
    val isServerBacked: Boolean = false,
    val isLoading: Boolean = false,
    val error: UiText? = null,
) {
    val itemCount: Int get() = serverItemCount ?: (items.sumOf { it.quantity } + unavailable.sumOf { it.quantity })
    val subtotal: Money get() = quoteSubtotal ?: items.fold(Money.ZERO) { sum, item ->
        sum + ((item.originalPrice ?: item.price) * item.quantity)
    }
    val discountTotal: Money get() = quoteDiscountTotal ?: items.fold(Money.ZERO) { sum, item -> sum + item.lineDiscount }
    val payableSubtotal: Money get() = subtotal - discountTotal
    val deliveryFee: Money get() = quoteDeliveryFee ?: if (items.isEmpty()) Money.ZERO else DELIVERY_FEE
    val total: Money get() = quoteTotal ?: payableSubtotal + deliveryFee
    val isEmpty: Boolean get() = itemCount == 0
    val quoteReady: Boolean get() = !isServerBacked || (quoteId != null && unavailable.isEmpty() && quoteError == null)

    /** A server-backed cart with items has no quote for [method] yet; an empty cart never requests one. */
    fun needsQuote(method: DeliveryMethod?): Boolean = isServerBacked && !isEmpty && quoteMode != method
    /** True only while a quote request is in flight or a quote for [method] is still missing for a non-empty cart. */
    fun isQuotePending(method: DeliveryMethod?): Boolean = isServerBacked && (isLoading || (!isEmpty && quoteMode != method))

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
