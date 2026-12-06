package com.example.pikaroo.ui.products.model

import com.example.pikaroo.ui.cart.model.ComboDto

data class StoreCatalogDto(
    val store: CatalogStoreDto,
    val categories: List<String>,
    val groups: List<CatalogGroupDto>,
    val products: List<Product>,
    val packages: List<ComboDto>,
    val portfolios: List<PortfolioDto>,
    val banners: List<HomeBannerDto>,
    val hasMoreProducts: Boolean,
)
