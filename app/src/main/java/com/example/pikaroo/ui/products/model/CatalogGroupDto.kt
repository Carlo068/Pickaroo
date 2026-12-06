package com.example.pikaroo.ui.products.model

data class CatalogGroupDto(
    val id: String,
    val name: String,
    val slug: String,
    val description: String,
    val storeId: String?,
    val rule: String,
    val categoryId: String?,
    val productIds: List<String>,
    val imageUrl: String,
    val imageAlt: String,
    val priority: Int,
    val position: Int,
    val startsAt: String?,
    val endsAt: String?,
)
