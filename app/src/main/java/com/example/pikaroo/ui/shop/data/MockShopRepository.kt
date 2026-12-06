package com.example.pikaroo.ui.shop.data

import com.example.pikaroo.common.mock.MockCollections
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.shop.model.Shop
import com.example.pikaroo.ui.shop.model.PickupAvailability
import com.example.pikaroo.ui.shop.model.PickupSlot
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

    override suspend fun pickupAvailability(storeId: String): PickupAvailability = api.call {
        val shop = find(MockCollections.SHOPS, storeId) ?: return@call PickupAvailability()
        val pickup = shop.getAsJsonObject("pickup") ?: return@call PickupAvailability()
        if (pickup.get("enabled")?.asBoolean != true) return@call PickupAvailability()
        val timezone = runCatching { ZoneId.of(shop.get("timezone")?.asString ?: "America/Chihuahua") }
            .getOrElse { ZoneId.of("America/Chihuahua") }
        val duration = pickup.get("slot_minutes")?.asInt?.coerceIn(15, 240) ?: 60
        val capacity = pickup.get("capacity_per_slot")?.asInt?.coerceAtLeast(1) ?: 1
        val lead = pickup.get("lead_minutes")?.asLong?.coerceAtLeast(0) ?: 0L
        val hours = shop.getAsJsonArray("hours")?.map { it.asJsonObject }.orEmpty()
        val now = Instant.now()
        val earliest = now.plusSeconds(lead * 60)
        val slots = buildList {
            for (offset in 0..2) {
                val date = now.atZone(timezone).toLocalDate().plusDays(offset.toLong())
                val day = date.dayOfWeek.value
                for (window in hours) {
                    if (window.getAsJsonArray("days")?.any { it.asInt == day } != true) continue
                    val open = runCatching { LocalTime.parse(window.get("open").asString) }.getOrNull() ?: continue
                    val close = runCatching { LocalTime.parse(window.get("close").asString) }.getOrNull() ?: continue
                    var start = date.atTime(open).atZone(timezone)
                    val end = date.atTime(close).atZone(timezone)
                    while (!start.plusMinutes(duration.toLong()).isAfter(end)) {
                        val startInstant = start.toInstant()
                        val endInstant = start.plusMinutes(duration.toLong()).toInstant()
                        if (!startInstant.isBefore(earliest)) add(
                            PickupSlot(
                                DateTimeFormatter.ISO_INSTANT.format(startInstant),
                                DateTimeFormatter.ISO_INSTANT.format(endInstant),
                                capacity, capacity, true,
                            )
                        )
                        start = start.plusMinutes(duration.toLong())
                    }
                }
            }
        }.sortedBy { it.startsAt }
        PickupAvailability(configured = true, timeZone = timezone.id, slots = slots)
    }

    override fun selectedShopId(): String? = preferences.get(SELECTED_SHOP_ID)
    override fun selectShop(shopId: String) = preferences.put(SELECTED_SHOP_ID, shopId)
    override fun clearSelection() = preferences.remove(SELECTED_SHOP_ID)

    companion object {
        const val SELECTED_SHOP_ID = "selected_shop_id"
    }
}
