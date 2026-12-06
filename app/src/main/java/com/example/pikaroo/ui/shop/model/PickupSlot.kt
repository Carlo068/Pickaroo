package com.example.pikaroo.ui.shop.model

data class PickupSlot(
    val startsAt: String,
    val endsAt: String,
    val capacity: Int,
    val remaining: Int,
    val available: Boolean,
)

data class PickupAvailability(
    val configured: Boolean = false,
    val timeZone: String = "America/Chihuahua",
    val slots: List<PickupSlot> = emptyList(),
)
