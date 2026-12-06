package com.example.pikaroo.ui.order.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.PickupAvailability
import com.example.pikaroo.ui.shop.model.PickupSlot
import com.example.pikaroo.ui.user.data.SavedAddressRepository
import com.example.pikaroo.ui.user.model.SavedAddress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class OrderViewModel(
    private val shopRepository: ShopRepository? = null,
    private val savedAddressRepository: SavedAddressRepository? = null,
) : ViewModel() {
    var state by mutableStateOf(OrderState())
        private set
    var pickupAvailability by mutableStateOf(PickupAvailability())
        private set
    var isLoadingPickupSlots by mutableStateOf(false)
        private set
    var pickupSlotsFailed by mutableStateOf(false)
        private set
    var savedAddresses by mutableStateOf<List<SavedAddress>>(emptyList())
        private set
    var isLoadingSavedAddresses by mutableStateOf(false)
        private set
    var savedAddressesFailed by mutableStateOf(false)
        private set

    fun selectMethod(method: DeliveryMethod) {
        val needsPickupSlot = method == DeliveryMethod.PICKUP && shopRepository != null
        state = state.copy(
            method = method,
            pickupSlotStart = null,
            pickupSlotRequired = needsPickupSlot,
        )
        if (method == DeliveryMethod.PICKUP) refreshPickupSlots(clearSelection = true)
        if (method == DeliveryMethod.DELIVERY) refreshSavedAddresses()
    }

    fun refreshSavedAddresses() {
        val repository = savedAddressRepository ?: return
        if (isLoadingSavedAddresses) return
        isLoadingSavedAddresses = true
        savedAddressesFailed = false
        viewModelScope.launch {
            try {
                val addresses = repository.list()
                savedAddresses = addresses
                val selected = addresses.firstOrNull { it.id == state.addressId }
                    ?: addresses.firstOrNull { it.isDefault }
                    ?: addresses.firstOrNull()
                state = state.copy(
                    addressId = selected?.id,
                    address = selected?.displayAddress.orEmpty(),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                savedAddressesFailed = true
            } finally {
                isLoadingSavedAddresses = false
            }
        }
    }

    fun selectSavedAddress(address: SavedAddress) {
        if (savedAddresses.none { it.id == address.id }) return
        state = state.copy(addressId = address.id, address = address.displayAddress)
    }

    fun selectPickupSlot(slot: PickupSlot) {
        if (!slot.available) return
        state = state.copy(pickupSlotStart = slot.startsAt)
    }

    fun refreshPickupSlots(clearSelection: Boolean = false) {
        val repository = shopRepository ?: return
        val storeId = repository.selectedShopId()?.takeIf(String::isNotBlank)
        if (storeId == null) {
            pickupAvailability = PickupAvailability(configured = true)
            pickupSlotsFailed = true
            state = state.copy(pickupSlotRequired = true, pickupSlotStart = null)
            return
        }
        viewModelScope.launch {
            isLoadingPickupSlots = true
            pickupSlotsFailed = false
            try {
                val updated = repository.pickupAvailability(storeId)
                pickupAvailability = updated
                state = state.copy(
                    pickupSlotRequired = updated.configured,
                    pickupSlotStart = if (clearSelection || state.pickupSlotStart !in updated.slots.filter { it.available }.map { it.startsAt }) null
                    else state.pickupSlotStart,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                pickupSlotsFailed = true
                state = state.copy(pickupSlotRequired = true, pickupSlotStart = null)
            } finally {
                isLoadingPickupSlots = false
            }
        }
    }

    fun updateAddress(address: String) {
        state = state.copy(address = address)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { OrderViewModel(appContainer().shopRepository, appContainer().savedAddressRepository) }
        }
    }
}
