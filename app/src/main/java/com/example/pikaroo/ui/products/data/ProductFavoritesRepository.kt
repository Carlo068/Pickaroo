package com.example.pikaroo.ui.products.data

import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** Stores shopper favorites per signed-in account, matching the web storefront's local persistence. */
class ProductFavoritesRepository(
    private val session: SessionRepository,
    private val storage: StringStore
) {
    private val gson = Gson()
    private val favoritesType = object : TypeToken<Set<String>>() {}.type

    @Synchronized
    fun favorites(): Set<String> = userId()?.let { id ->
        storage.get(key(id))?.let { raw ->
            runCatching { gson.fromJson<Set<String>>(raw, favoritesType).orEmpty() }.getOrDefault(emptySet())
        }.orEmpty()
    }.orEmpty()

    @Synchronized
    fun toggle(productId: String): Set<String>? {
        val id = userId() ?: return null
        val current = favorites()
        val next = if (productId in current) current - productId else current + productId
        storage.put(key(id), gson.toJson(next))
        return next
    }

    private fun userId(): String? = session.userId().takeIf(String::isNotBlank)

    private fun key(userId: String) = "pickaroo.favorites.$userId"
}
