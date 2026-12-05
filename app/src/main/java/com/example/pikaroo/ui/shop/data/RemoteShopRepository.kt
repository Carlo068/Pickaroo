package com.example.pikaroo.ui.shop.data

import com.apollographql.apollo.ApolloClient
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.graphql.generated.CatalogStoresQuery
import com.example.pikaroo.ui.shop.model.Shop

class RemoteShopRepository(
    private val apollo: ApolloClient,
    private val preferences: StringStore,
) : ShopRepository {
    override suspend fun getActiveShops(): List<Shop> =
        apollo.query(CatalogStoresQuery()).execute().dataOrThrow().stores.map { store ->
            Shop(id = store.id, name = store.name)
        }

    override fun selectedShopId(): String? = preferences.get(MockShopRepository.SELECTED_SHOP_ID)
    override fun selectShop(shopId: String) = preferences.put(MockShopRepository.SELECTED_SHOP_ID, shopId)
    override fun clearSelection() = preferences.remove(MockShopRepository.SELECTED_SHOP_ID)
}
