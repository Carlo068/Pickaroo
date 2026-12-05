package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.PortfolioDto
import com.example.pikaroo.ui.products.model.HomeBannerDto
import com.example.pikaroo.ui.products.model.StorefrontContentDto
import com.example.pikaroo.ui.products.model.CatalogStoreDto

interface ProductsRepository {
    suspend fun getProducts(storeId: String? = null): List<Product>
    suspend fun getProduct(id: String): Product? = null
    suspend fun getStores(): List<CatalogStoreDto> = emptyList()
    suspend fun getCategories(): List<String> = emptyList()
    suspend fun getPackages(storeId: String? = null): List<ComboDto> = emptyList()
    suspend fun getStorefrontContent(storeId: String): StorefrontContentDto = StorefrontContentDto(emptyList(), emptyList())
    suspend fun getCollectionProducts(collectionId: String, storeId: String): List<Product> = emptyList()
}
