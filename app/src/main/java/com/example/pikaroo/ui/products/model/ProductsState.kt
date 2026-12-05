package com.example.pikaroo.ui.products.model

import com.google.gson.annotations.SerializedName
import com.example.pikaroo.common.text.UiText

data class Product(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String,
    @SerializedName("price") val price: Double,
    // Intentamos mapear tanto imageUrl como image_url por si acaso
    @SerializedName("imageUrl", alternate = ["image_url", "image"]) val imageUrl: String,
    @SerializedName("category") val category: String,
    val storeId: String? = null,
    val activeDiscountPercent: Double = 0.0,
    val originalPrice: Double? = null,
    val stock: Int? = null,
    val storeName: String? = null,
)

data class ProductResponse(
    @SerializedName("products") val products: List<Product>
)

/** Stands for "every category" in the filter; the screen shows it as text from resources. */
const val ALL_CATEGORIES = "__all__"
const val FAVORITES_CATEGORY = "__favorites__"

data class ProductsState(
    val products: List<Product> = emptyList(),
    val filteredProducts: List<Product> = emptyList(),
    val categories: List<String> = listOf(ALL_CATEGORIES),
    val selectedCategory: String = ALL_CATEGORIES,
    val favoriteProductIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val error: UiText? = null,
    val selectedStoreId: String? = null,
    val portfolios: List<PortfolioDto> = emptyList(),
    val portfoliosLoading: Boolean = false,
    val portfoliosError: UiText? = null,
    val selectedCollectionId: String? = null,
    val homeBanners: List<HomeBannerDto> = emptyList(),
    val selectedProductId: String? = null,
    val stores: List<CatalogStoreDto> = emptyList()
)
