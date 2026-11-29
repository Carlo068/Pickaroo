package com.example.pikaroo.ui.cart.model

data class ComboDto(
    val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val imageUrl: String,
    val shopId: String,
    val shopName: String,
)
