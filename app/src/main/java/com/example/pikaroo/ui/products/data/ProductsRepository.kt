package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.PortfolioDto
import com.example.pikaroo.ui.products.model.HomeBannerDto
import com.example.pikaroo.ui.products.model.StorefrontContentDto
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import com.example.pikaroo.ui.products.model.StoreCatalogDto

interface ProductsRepository {
    suspend fun getProducts(storeId: String? = null): List<Product>
    suspend fun searchProducts(storeId: String?, query: String, limit: Int = 48, offset: Int = 0): List<Product> =
        getProducts(storeId).filter { product ->
            product.name.contains(query, ignoreCase = true) ||
                product.description.contains(query, ignoreCase = true) ||
                product.category.contains(query, ignoreCase = true)
        }.drop(offset.coerceAtLeast(0)).take(limit.coerceIn(1, 100))
    suspend fun getProduct(id: String): Product? = null
    suspend fun getPackage(id: String): ComboDto? = null
    suspend fun getStores(): List<CatalogStoreDto> = emptyList()
    suspend fun getCategories(): List<String> = emptyList()
    suspend fun getPackages(storeId: String? = null): List<ComboDto> = emptyList()
    suspend fun getStorefrontContent(storeId: String): StorefrontContentDto = StorefrontContentDto(emptyList(), emptyList())
    suspend fun getCollectionProducts(
        collectionId: String,
        storeId: String,
        limit: Int = 48,
        offset: Int = 0,
    ): List<Product> = emptyList()
    suspend fun getStoreCatalog(storeId: String?, limit: Int = 100, offset: Int = 0): StoreCatalogDto {
        val products = getProducts(storeId)
        val content = storeId?.takeIf(String::isNotBlank)?.let { getStorefrontContent(it) }
            ?: StorefrontContentDto(emptyList(), emptyList())
        val store = getStores().firstOrNull { it.id == storeId }
            ?: CatalogStoreDto(storeId ?: products.firstNotNullOfOrNull { it.storeId }.orEmpty(), products.firstNotNullOfOrNull { it.storeName }.orEmpty())
        val categoryNames = getCategories().ifEmpty { products.map { it.category }.distinct().sorted() }
        return StoreCatalogDto(
            store = store,
            categories = categoryNames,
            groups = emptyList(),
            products = products.drop(offset.coerceAtLeast(0)).take(limit.coerceIn(1, 100)),
            packages = getPackages(storeId),
            portfolios = content.portfolios,
            banners = content.banners,
            hasMoreProducts = products.size > offset.coerceAtLeast(0) + limit.coerceIn(1, 100),
        )
    }
}
