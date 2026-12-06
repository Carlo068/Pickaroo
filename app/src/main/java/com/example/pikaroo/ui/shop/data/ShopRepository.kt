package com.example.pikaroo.ui.shop.data

import com.example.pikaroo.ui.shop.model.Shop
import com.example.pikaroo.ui.shop.model.PickupAvailability

interface ShopRepository {
    suspend fun getActiveShops(): List<Shop>
    suspend fun pickupAvailability(storeId: String): PickupAvailability = PickupAvailability()
    fun selectedShopId(): String?
    fun selectShop(shopId: String)
    fun clearSelection()
}
