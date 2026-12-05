package com.example.pikaroo.ui.products.model

data class PortfolioDto(
    val id: String,
    val name: String,
    val description: String,
    val imageUrl: String,
    val collectionId: String,
    val storeId: String?
)
