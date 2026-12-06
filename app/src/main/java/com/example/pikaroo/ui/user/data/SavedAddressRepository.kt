package com.example.pikaroo.ui.user.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.api.Operation
import com.example.pikaroo.graphql.generated.AddSavedAddressMutation
import com.example.pikaroo.graphql.generated.RemoveSavedAddressMutation
import com.example.pikaroo.graphql.generated.SavedAddressesQuery
import com.example.pikaroo.graphql.generated.SetDefaultSavedAddressMutation
import com.example.pikaroo.graphql.generated.UpdateSavedAddressMutation
import com.example.pikaroo.graphql.generated.type.AddressInput
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.user.model.SavedAddress
import com.example.pikaroo.ui.user.model.SavedAddressDraft

interface SavedAddressRepository {
    suspend fun list(): List<SavedAddress>
    suspend fun add(draft: SavedAddressDraft): List<SavedAddress>
    suspend fun update(id: String, draft: SavedAddressDraft): List<SavedAddress>
    suspend fun setDefault(id: String): List<SavedAddress>
    suspend fun remove(id: String): List<SavedAddress>
}

class GraphQlSavedAddressRepository(
    private val apollo: ApolloClient,
    private val authorized: AuthorizedCalls,
    private val session: SessionRepository,
) : SavedAddressRepository {
    override suspend fun list(): List<SavedAddress> = authorized.call {
        val response = apollo.query(SavedAddressesQuery()).execute()
        response.exception?.let { throw it }
        if (!response.errors.isNullOrEmpty()) throw IllegalStateException("Saved addresses could not be loaded")
        response.data?.me?.addresses?.map { it.toSavedAddress() }
            ?: throw IllegalStateException("Saved addresses response was empty")
    }

    override suspend fun add(draft: SavedAddressDraft): List<SavedAddress> = mutate {
        apollo.mutation(AddSavedAddressMutation(userId(), draft.toInput())).execute().requireAddresses { addUserAddress.addresses.map { it.toSavedAddress() } }
    }

    override suspend fun update(id: String, draft: SavedAddressDraft): List<SavedAddress> = mutate {
        apollo.mutation(UpdateSavedAddressMutation(userId(), id, draft.toInput())).execute().requireAddresses { updateUserAddress.addresses.map { it.toSavedAddress() } }
    }

    override suspend fun setDefault(id: String): List<SavedAddress> = mutate {
        apollo.mutation(SetDefaultSavedAddressMutation(userId(), id)).execute().requireAddresses { setDefaultAddress.addresses.map { it.toSavedAddress() } }
    }

    override suspend fun remove(id: String): List<SavedAddress> = mutate {
        apollo.mutation(RemoveSavedAddressMutation(userId(), id)).execute().requireAddresses { removeUserAddress.addresses.map { it.toSavedAddress() } }
    }

    private suspend fun <T> mutate(block: suspend () -> T): T = authorized.call { block() }

    private fun userId(): String = session.userId().takeIf(String::isNotBlank)
        ?: throw IllegalStateException("No authenticated customer identity")

    private fun SavedAddressDraft.toInput() = AddressInput(
        label = label.trim(),
        street = street.trim(),
        city = city.trim(),
        state = Optional.present(state.trim().ifBlank { null }),
        zipCode = Optional.present(zipCode.trim().ifBlank { null }),
        lat = Optional.present(lat),
        lng = Optional.present(lng),
        isDefault = Optional.present(isDefault),
    )

    private fun SavedAddressesQuery.Address.toSavedAddress() = SavedAddress(
        id = id, label = label, street = street, city = city, state = state, zipCode = zipCode,
        lat = lat, lng = lng, isDefault = isDefault,
    )

    private inline fun <T : Operation.Data, R> com.apollographql.apollo.api.ApolloResponse<T>.requireAddresses(
        selector: T.() -> List<R>,
    ): List<R> {
        exception?.let { throw it }
        errors?.firstOrNull()?.let { error ->
            val code = error.extensions?.get("code") as? String
            throw IllegalStateException(code ?: "Saved address could not be changed")
        }
        return data?.selector() ?: throw IllegalStateException("Saved address response was empty")
    }

    private fun AddSavedAddressMutation.Address.toSavedAddress() = SavedAddress(id, label, street, city, state, zipCode, lat, lng, isDefault)
    private fun UpdateSavedAddressMutation.Address.toSavedAddress() = SavedAddress(id, label, street, city, state, zipCode, lat, lng, isDefault)
    private fun SetDefaultSavedAddressMutation.Address.toSavedAddress() = SavedAddress(id, label, street, city, state, zipCode, lat, lng, isDefault)
    private fun RemoveSavedAddressMutation.Address.toSavedAddress() = SavedAddress(id, label, street, city, state, zipCode, lat, lng, isDefault)
}
