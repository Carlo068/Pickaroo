package com.example.pikaroo.ui.offers.model

import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import com.example.pikaroo.ui.products.model.Product

data class OffersState(
    val storeId: String? = null,
    val groups: List<CatalogGroupDto> = emptyList(),
    val selectedGroupId: String? = null,
    val products: List<Product> = emptyList(),
    val isLoading: Boolean = false,
    val error: UiText? = null,
)
