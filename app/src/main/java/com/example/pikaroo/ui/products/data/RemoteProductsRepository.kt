package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto
import com.apollographql.apollo.ApolloClient
import com.example.pikaroo.graphql.generated.CatalogCategoriesQuery
import com.example.pikaroo.graphql.generated.CatalogProductsQuery
import com.example.pikaroo.graphql.generated.CatalogPackagesQuery

class RemoteProductsRepository(private val apollo: ApolloClient) : ProductsRepository {

    override suspend fun getProducts(): List<Product> = apollo.query(CatalogProductsQuery()).execute()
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

    override suspend fun getCategories(): List<String> = apollo.query(CatalogCategoriesQuery()).execute()
        .dataOrThrow().categories.map { it.name }

    override suspend fun getPackages(): List<ComboDto> = apollo.query(CatalogPackagesQuery()).execute()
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
}
