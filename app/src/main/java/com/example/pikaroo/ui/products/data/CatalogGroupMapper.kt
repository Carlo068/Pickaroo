package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.CatalogGroupDto
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.Instant

object CatalogGroupMapper {
    fun activeAndOrdered(groups: Iterable<CatalogGroupDto>, now: Instant = Instant.now()): List<CatalogGroupDto> =
        groups.asSequence()
            .filter { it.isActiveAt(now) }
            .sortedWith(compareByDescending<CatalogGroupDto> { it.priority }.thenBy { it.position }.thenBy { it.id })
            .toList()

    /** Keeps store-scoped content isolated while allowing explicitly global groups. */
    fun activeForStore(
        groups: Iterable<CatalogGroupDto>,
        storeId: String?,
        now: Instant = Instant.now(),
    ): List<CatalogGroupDto> {
        val selectedStoreId = storeId?.takeIf(String::isNotBlank) ?: return emptyList()
        return activeAndOrdered(groups.filter { it.storeId == null || it.storeId == selectedStoreId }, now)
    }

    /** Reads the previous v2 fixture shape to preserve its scheduled-group contract. */
    fun parseLegacyV2Groups(catalogJson: String): List<CatalogGroupDto> {
        val root = JsonParser().parse(catalogJson).asJsonObject
        return root.getAsJsonArray("groups").map { element ->
            val group = element.asJsonObject
            CatalogGroupDto(
                id = group.requiredString("id"),
                name = group.requiredString("name"),
                slug = group.stringOr("slug", group.requiredString("id")),
                description = group.stringOr("description", ""),
                storeId = group.nullableString("shop_id") ?: group.nullableString("store_id"),
                rule = group.stringOr("type", "items").uppercase(),
                categoryId = group.nullableString("category_id"),
                productIds = group.getAsJsonArray("product_ids")?.map { it.asString }.orEmpty(),
                imageUrl = group.stringOr("image_url", ""),
                imageAlt = group.stringOr("image_alt", group.requiredString("name")),
                priority = group.get("priority")?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                position = group.get("position")?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                startsAt = group.nullableString("starts_at"),
                endsAt = group.nullableString("ends_at"),
            )
        }
    }

    private fun CatalogGroupDto.isActiveAt(now: Instant): Boolean {
        val start = startsAt?.let { parseInstantOrNull(it) ?: return false }
        val end = endsAt?.let { parseInstantOrNull(it) ?: return false }
        return (start == null || start <= now) && (end == null || end > now)
    }

    private fun parseInstantOrNull(value: String): Instant? = runCatching { Instant.parse(value) }.getOrNull()

    private fun JsonObject.requiredString(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.asString
        ?: throw IllegalArgumentException("Catalog group is missing '$key'.")

    private fun JsonObject.stringOr(key: String, fallback: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.asString ?: fallback

    private fun JsonObject.nullableString(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.asString
}
