package com.example.pikaroo.ui.user.model

/** The fields an address needs, in form order. */
enum class AddressField { LABEL, STREET, CITY }

data class AddressBookState(
    val addresses: List<SavedAddress> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorRes: Int? = null,
    val noticeRes: Int? = null,
    /** Required fields that were empty when saving. */
    val missingFields: Set<AddressField> = emptySet(),
    /** Goes up with each save stopped by [missingFields], so the form can focus the first one. */
    val blockedSaves: Int = 0,
    val showEditor: Boolean = false,
    val editing: SavedAddress? = null,
    val label: String = "",
    val street: String = "",
    val city: String = "",
    val state: String = "",
    val zipCode: String = "",
    val makeDefault: Boolean = false,
    val deleteTarget: SavedAddress? = null,
)
