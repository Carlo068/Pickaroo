package com.example.pikaroo.ui.products.model

import com.example.pikaroo.ui.cart.model.ComboDto
import com.google.gson.annotations.SerializedName
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.money.Money

data class Product(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String,
    @SerializedName("price") val price: Money,
    // Intentamos mapear tanto imageUrl como image_url por si acaso
    @SerializedName("imageUrl", alternate = ["image_url", "image"]) val imageUrl: String,
    @SerializedName("category") val category: String,
    @SerializedName("storeId", alternate = ["store_id", "shop_id", "shopId"]) val storeId: String? = null,
    val activeDiscountPercent: Double = 0.0,
    val originalPrice: Money? = null,
    val stock: Int? = null,
    val storeName: String? = null,
) {
    constructor(
        id: String,
        name: String,
        description: String,
        price: Double,
        imageUrl: String,
        category: String,
        storeId: String? = null,
        activeDiscountPercent: Double = 0.0,
        originalPrice: Double? = null,
        stock: Int? = null,
        storeName: String? = null,
    ) : this(id, name, description, Money.fromMajorUnits(price), imageUrl, category, storeId,
        activeDiscountPercent, originalPrice?.let(Money::fromMajorUnits), stock, storeName)
}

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
    val catalogGroups: List<CatalogGroupDto> = emptyList(),
    val packages: List<ComboDto> = emptyList(),
    val hasMoreProducts: Boolean = false,
    val isLoadingMoreProducts: Boolean = false,
    val paginationError: UiText? = null,
    val portfoliosLoading: Boolean = false,
    val portfoliosError: UiText? = null,
    val selectedCollectionId: String? = null,
    val homeBanners: List<HomeBannerDto> = emptyList(),
    val selectedProductId: String? = null,
    val stores: List<CatalogStoreDto> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<Product> = emptyList(),
    val isSearching: Boolean = false,
    val hasMoreSearchResults: Boolean = false,
    val searchError: UiText? = null
)
