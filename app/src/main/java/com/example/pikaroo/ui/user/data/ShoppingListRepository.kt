package com.example.pikaroo.ui.user.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Operation
import com.example.pikaroo.graphql.generated.AddShoppingListToCartMutation
import com.example.pikaroo.graphql.generated.CustomerShoppingListsQuery
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.user.model.SavedShoppingList
import com.example.pikaroo.ui.user.model.SavedShoppingListItem

interface ShoppingListRepository {
    suspend fun list(): List<SavedShoppingList>
    suspend fun addToCart(listId: String, storeId: String)
}

class GraphQlShoppingListRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
    private val session: SessionRepository,
) : ShoppingListRepository {
    override suspend fun list(): List<SavedShoppingList> = authorized.call {
        val response = apollo.query(CustomerShoppingListsQuery(userId())).execute()
        response.exception?.let { throw it }
        response.errors?.firstOrNull()?.let { throw IllegalStateException(it.extensions?.get("code") as? String ?: "SHOPPING_LIST_LOAD_FAILED") }
        response.data?.shoppingLists?.map { list ->
            SavedShoppingList(
                id = list.id,
                name = list.name,
                items = list.items.mapNotNull { item ->
                    val product = item.product
                    val packageItem = item.`package`
                    when {
                        product != null -> SavedShoppingListItem(product.id, product.name, item.quantity, product.store.id, product.store.name, product.store.isActive)
                        packageItem != null -> SavedShoppingListItem(packageItem.id, packageItem.name, item.quantity, packageItem.store.id, packageItem.store.name, packageItem.store.isActive)
                        else -> null
                    }
                },
            )
        } ?: throw IllegalStateException("SHOPPING_LIST_LOAD_FAILED")
    }

    override suspend fun addToCart(listId: String, storeId: String) = authorized.call {
        val response = apollo.mutation(AddShoppingListToCartMutation(listId, storeId)).execute()
        response.exception?.let { throw it }
        response.errors?.firstOrNull()?.let { throw IllegalStateException(it.extensions?.get("code") as? String ?: "SHOPPING_LIST_ADD_FAILED") }
        if (response.data?.addShoppingListToCart == null) throw IllegalStateException("SHOPPING_LIST_ADD_FAILED")
    }

    private fun userId(): String = session.userId().takeIf(String::isNotBlank)
        ?: throw IllegalStateException("UNAUTHENTICATED")
}
