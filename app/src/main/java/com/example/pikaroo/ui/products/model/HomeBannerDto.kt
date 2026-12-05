package com.example.pikaroo.ui.products.model

data class HomeBannerDto(
    val id: String,
    val slot: Int,
    val imageUrl: String,
    val imageAlt: String,
    val actionLabel: String,
    val productId: String?,
    val collectionId: String?
)
