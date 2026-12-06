package com.example.pikaroo.ui.user.model

data class AddressBookState(
    val addresses: List<SavedAddress> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorRes: Int? = null,
    val noticeRes: Int? = null,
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
