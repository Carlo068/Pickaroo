package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.products.model.PortfolioDto
import com.example.pikaroo.ui.products.model.HomeBannerDto
import com.example.pikaroo.ui.products.model.StorefrontContentDto
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.example.pikaroo.graphql.generated.CatalogCategoriesQuery
import com.example.pikaroo.graphql.generated.CatalogStoresQuery
import com.example.pikaroo.graphql.generated.CatalogProductsQuery
import com.example.pikaroo.graphql.generated.ProductByIdQuery
import com.example.pikaroo.graphql.generated.CatalogPackagesQuery
import com.example.pikaroo.graphql.generated.StorefrontContentQuery
import com.example.pikaroo.graphql.generated.CollectionProductsQuery

class RemoteProductsRepository(private val apollo: ApolloClient) : ProductsRepository {

    override suspend fun getProducts(storeId: String?): List<Product> = apollo.query(CatalogProductsQuery(storeId = Optional.presentIfNotNull(storeId))).execute()
        .dataOrThrow().products.map { item ->
            Product(
                id = item.id,
                name = item.name,
                description = item.description.orEmpty(),
                price = item.effectivePrice,
                imageUrl = item.imageUrl.orEmpty(),
                category = item.category.name,
                storeId = item.store.id,
                activeDiscountPercent = item.activeDiscountPercent,
                originalPrice = item.price,
                stock = item.stock,
                storeName = item.store.name,
            )
        }

    override suspend fun getProduct(id: String): Product? = apollo.query(ProductByIdQuery(id)).execute()
        .dataOrThrow().product?.let { item ->
            if (!item.isActive) null else Product(item.id, item.name, item.description.orEmpty(), item.effectivePrice, item.imageUrl.orEmpty(), item.category.name, item.store.id, item.activeDiscountPercent, item.price, item.stock, item.store.name)
        }

    override suspend fun getCategories(): List<String> = apollo.query(CatalogCategoriesQuery()).execute()
        .dataOrThrow().categories.map { it.name }

    override suspend fun getStores(): List<CatalogStoreDto> = apollo.query(CatalogStoresQuery()).execute()
        .dataOrThrow().stores.map { CatalogStoreDto(it.id, it.name) }

    override suspend fun getPackages(storeId: String?): List<ComboDto> = apollo.query(CatalogPackagesQuery(storeId = Optional.presentIfNotNull(storeId))).execute()
        .dataOrThrow().packages.map { item ->
            ComboDto(
                id = item.id,
                name = item.name,
                description = item.description.orEmpty(),
                price = item.price,
                imageUrl = item.imageUrl.orEmpty(),
                shopId = item.store.id,
                shopName = item.store.name,
            )
        }

    override suspend fun getStorefrontContent(storeId: String): StorefrontContentDto = apollo.query(StorefrontContentQuery(storeId))
        .execute().dataOrThrow().storefrontContent.let { content ->
            StorefrontContentDto(
                portfolios = content.portfolios.map { item -> PortfolioDto(item.id, item.name, item.description.orEmpty(), item.imageUrl, item.collectionId, item.storeId) },
                banners = content.banners.map { item -> HomeBannerDto(item.id, item.slot, item.imageUrl, item.imageAlt, item.actionLabel, item.productId, item.collectionId) }
            )
        }

    override suspend fun getCollectionProducts(collectionId: String, storeId: String): List<Product> =
        apollo.query(CollectionProductsQuery(collectionId, storeId, 0, 48)).execute()
            .dataOrThrow().collectionProducts.map { item ->
                Product(
                    id = item.id,
                    name = item.name,
                    description = item.description.orEmpty(),
                    price = item.effectivePrice,
                    imageUrl = item.imageUrl.orEmpty(),
                    category = item.category.name,
                    storeId = item.store.id,
                    activeDiscountPercent = item.activeDiscountPercent,
                    originalPrice = item.price,
                    stock = item.stock,
                    storeName = item.store.name,
                )
            }
}
