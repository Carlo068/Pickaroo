package com.example.pikaroo.ui.user.model

data class SavedAddress(
    val id: String,
    val label: String,
    val street: String,
    val city: String,
    val state: String? = null,
    val zipCode: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val isDefault: Boolean = false,
) {
    val displayAddress: String
        get() = listOfNotNull(street, city, state, zipCode).filter(String::isNotBlank).joinToString(", ")
}

data class SavedAddressDraft(
    val label: String,
    val street: String,
    val city: String,
    val state: String,
    val zipCode: String,
    val isDefault: Boolean,
    val lat: Double? = null,
    val lng: Double? = null,
)
