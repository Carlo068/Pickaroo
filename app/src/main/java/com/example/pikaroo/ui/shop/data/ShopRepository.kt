package com.example.pikaroo.ui.shop.data

import com.example.pikaroo.ui.shop.model.Shop

interface ShopRepository {
    suspend fun getActiveShops(): List<Shop>
    fun selectedShopId(): String?
    fun selectShop(shopId: String)
    fun clearSelection()
}
