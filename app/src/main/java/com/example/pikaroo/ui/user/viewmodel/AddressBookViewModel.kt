package com.example.pikaroo.ui.user.viewmodel

import com.example.pikaroo.ui.user.model.AddressField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.user.data.SavedAddressRepository
import com.example.pikaroo.ui.user.model.AddressBookState
import com.example.pikaroo.ui.user.model.SavedAddress
import com.example.pikaroo.ui.user.model.SavedAddressDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AddressBookViewModel(private val repository: SavedAddressRepository) : ViewModel() {
    var state by mutableStateOf(AddressBookState())
        private set

    init { refresh() }

    fun refresh() {
        if (state.isLoading || state.isSaving) return
        state = state.copy(isLoading = true, errorRes = null, noticeRes = null)
        viewModelScope.launch {
            try {
                state = state.copy(addresses = repository.list(), isLoading = false, errorRes = null)
            } catch (e: CancellationException) { throw e
            } catch (_: Exception) {
                state = state.copy(isLoading = false, errorRes = R.string.address_error_load)
            }
        }
    }

    fun create() {
        state = state.copy(showEditor = true, editing = null, label = "", street = "", city = "", state = "", zipCode = "", makeDefault = state.addresses.isEmpty(), missingFields = emptySet(), errorRes = null, noticeRes = null)
    }

    fun edit(address: SavedAddress) {
        state = state.copy(showEditor = true, editing = address, label = address.label, street = address.street, city = address.city, state = address.state.orEmpty(), zipCode = address.zipCode.orEmpty(), makeDefault = address.isDefault, missingFields = emptySet(), errorRes = null, noticeRes = null)
    }

    fun dismissEditor() { if (!state.isSaving) state = state.copy(showEditor = false, errorRes = null) }
    fun setLabel(value: String) { state = state.copy(label = value.take(60), missingFields = state.missingFields - AddressField.LABEL, errorRes = null) }
    fun setStreet(value: String) { state = state.copy(street = value.take(160), missingFields = state.missingFields - AddressField.STREET, errorRes = null) }
    fun setCity(value: String) { state = state.copy(city = value.take(80), missingFields = state.missingFields - AddressField.CITY, errorRes = null) }
    fun setState(value: String) { state = state.copy(state = value.take(80), errorRes = null) }
    fun setZipCode(value: String) { state = state.copy(zipCode = value.take(20), errorRes = null) }
    fun setMakeDefault(value: Boolean) { state = state.copy(makeDefault = value) }

    fun save() {
        val label = state.label.trim()
        val street = state.street.trim()
        val city = state.city.trim()
        val missing = buildSet {
            if (label.isEmpty()) add(AddressField.LABEL)
            if (street.isEmpty()) add(AddressField.STREET)
            if (city.isEmpty()) add(AddressField.CITY)
        }
        if (missing.isNotEmpty()) {
            state = state.copy(missingFields = missing, blockedSaves = state.blockedSaves + 1, errorRes = R.string.address_error_required)
            return
        }
        if (state.addresses.size >= ADDRESS_LIMIT && state.editing == null) {
            state = state.copy(errorRes = R.string.address_error_limit)
            return
        }
        if (state.isSaving) return
        val draft = SavedAddressDraft(label, street, city, state.state.trim(), state.zipCode.trim(), state.makeDefault, state.editing?.lat, state.editing?.lng)
        val editId = state.editing?.id
        state = state.copy(isSaving = true, errorRes = null, noticeRes = null)
        viewModelScope.launch {
            try {
                val updated = if (editId == null) repository.add(draft) else repository.update(editId, draft)
                state = state.copy(addresses = updated, isSaving = false, showEditor = false, noticeRes = R.string.address_saved, errorRes = null)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                state = state.copy(isSaving = false, errorRes = if (e.message?.contains("ADDRESS_LIMIT_REACHED") == true) R.string.address_error_limit else R.string.address_error_save)
            }
        }
    }

    fun setDefault(address: SavedAddress) {
        if (address.isDefault || state.isSaving) return
        mutate(R.string.address_default_saved) { repository.setDefault(address.id) }
    }

    fun confirmDelete(address: SavedAddress) { state = state.copy(deleteTarget = address) }
    fun dismissDelete() { if (!state.isSaving) state = state.copy(deleteTarget = null) }
    fun deleteConfirmed() {
        val target = state.deleteTarget ?: return
        mutate(R.string.address_removed) { repository.remove(target.id) }
        state = state.copy(deleteTarget = null)
    }

    private fun mutate(successMessage: Int, action: suspend () -> List<SavedAddress>) {
        if (state.isSaving) return
        state = state.copy(isSaving = true, errorRes = null, noticeRes = null)
        viewModelScope.launch {
            try {
                state = state.copy(addresses = action(), isSaving = false, noticeRes = successMessage, errorRes = null)
            } catch (e: CancellationException) { throw e
            } catch (_: Exception) {
                state = state.copy(isSaving = false, errorRes = R.string.address_error_save)
            }
        }
    }

    companion object {
        private const val ADDRESS_LIMIT = 25
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AddressBookViewModel(appContainer().savedAddressRepository) }
        }
    }
}
