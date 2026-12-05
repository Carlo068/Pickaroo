package com.example.pikaroo.ui.shop.data

import com.example.pikaroo.common.mock.MockCollections
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.shop.model.Shop

class MockShopRepository(
    private val api: MockPickarooApi,
    private val preferences: StringStore,
) : ShopRepository {
    override suspend fun getActiveShops(): List<Shop> = api.call {
        all(MockCollections.SHOPS).mapNotNull { document ->
            val id = document.get("id")?.takeIf { it.isJsonPrimitive }?.asString ?: return@mapNotNull null
            val active = document.get("isActive")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: true
            if (!active) return@mapNotNull null
            Shop(
                id = id,
                name = document.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
                address = document.get("address")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
            )
        }.filter { it.name.isNotBlank() }
    }

    override fun selectedShopId(): String? = preferences.get(SELECTED_SHOP_ID)
    override fun selectShop(shopId: String) = preferences.put(SELECTED_SHOP_ID, shopId)
    override fun clearSelection() = preferences.remove(SELECTED_SHOP_ID)

    companion object {
        const val SELECTED_SHOP_ID = "selected_shop_id"
    }
}
