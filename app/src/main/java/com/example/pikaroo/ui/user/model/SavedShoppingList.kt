package com.example.pikaroo.ui.user.model

data class SavedShoppingList(
    val id: String,
    val name: String,
    val items: List<SavedShoppingListItem>,
)

data class SavedShoppingListItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val storeId: String?,
    val storeName: String?,
    val storeIsActive: Boolean,
)

data class ShoppingListsState(
    val lists: List<SavedShoppingList> = emptyList(),
    val isLoading: Boolean = false,
    val addingListId: String? = null,
    val errorRes: Int? = null,
    val noticeRes: Int? = null,
)
