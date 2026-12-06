package com.example.pikaroo.ui.cart.data

import android.content.Context
import com.example.pikaroo.common.preferences.AppPreferences
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.common.money.Money
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken

interface CartStorage {
    fun load(): List<CartItem>
    fun save(items: List<CartItem>)
}

object CartJson {
    private val gson = Gson()

    // Gson no respeta la nulabilidad de Kotlin: se lee a un tipo con campos
    // opcionales y se descartan los elementos incompletos.
    private data class StoredCartItem(
        val productId: String?,
        val name: String?,
        val price: Double?,
        val priceCents: Long?,
        val imageUrl: String?,
        val quantity: Int?,
        val packageId: String?,
        val storeId: String?,
        val originalPriceCents: Long? = null,
        val discountPercent: Double? = null,
        val availableQuantity: Int? = null,
    )

    private val listType = object : TypeToken<List<StoredCartItem?>>() {}.type

    fun encode(items: List<CartItem>): String = gson.toJson(items.map {
        StoredCartItem(it.productId, it.name, null, it.price.cents, it.imageUrl, it.quantity, it.packageId, it.storeId,
            it.originalPrice?.cents, it.discountPercent, it.availableQuantity)
    })

    fun decode(json: String): List<CartItem> {
        if (json.isBlank()) return emptyList()
        val stored: List<StoredCartItem?> = try {
            gson.fromJson(json, listType) ?: emptyList()
        } catch (_: JsonParseException) {
            return emptyList()
        }
        return stored.mapNotNull { item ->
            val id = item?.productId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = item.name ?: return@mapNotNull null
            val price = runCatching {
                item.priceCents?.let(Money::fromCents) ?: item.price?.let(Money::fromMajorUnits)
            }.getOrNull() ?: return@mapNotNull null
            val quantity = item.quantity?.takeIf { it > 0 } ?: return@mapNotNull null
            val originalPrice = item.originalPriceCents?.let { cents -> runCatching { Money.fromCents(cents) }.getOrNull() }
            CartItem(id, name, price, item.imageUrl.orEmpty(), quantity, item.packageId, item.storeId,
                item.availableQuantity, originalPrice, item.discountPercent ?: 0.0)
        }
    }
}

/**
 * Carrito persistido en SharedPreferences (vía [AppPreferences]), una clave por
 * usuario para que los carritos no se mezclen entre cuentas.
 */
class CartPreferences(
    context: Context,
    userId: String = "guest"
) : CartStorage {

    private val preferences = AppPreferences(context)
    private val key = keyFor(userId)

    override fun load(): List<CartItem> = CartJson.decode(preferences.getString(key))

    override fun save(items: List<CartItem>) {
        preferences.putString(key, CartJson.encode(items))
    }

    companion object {
        fun keyFor(userId: String) = "cart_$userId"
    }
}
