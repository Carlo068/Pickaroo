package com.example.pikaroo.ui.cart.model

import com.example.pikaroo.common.money.Money

data class ComboDto(
    val id: String,
    val name: String,
    val description: String,
    val price: Money,
    val imageUrl: String,
    val shopId: String,
    val shopName: String,
    val items: List<ComboItemDto> = emptyList(),
    val availableStock: Int? = null,
    val alaCarteTotal: Money? = null,
    val savings: Money? = null,
) {
    constructor(id: String, name: String, description: String, price: Double, imageUrl: String, shopId: String, shopName: String) :
        this(id, name, description, Money.fromMajorUnits(price), imageUrl, shopId, shopName)
}

data class ComboItemDto(
    val productId: String,
    val productName: String,
    val quantity: Int,
    val imageUrl: String,
)
