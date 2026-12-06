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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class OrderViewModel(private val shopRepository: ShopRepository? = null) : ViewModel() {
    var state by mutableStateOf(OrderState())
        private set
    var pickupAvailability by mutableStateOf(PickupAvailability())
        private set
    var isLoadingPickupSlots by mutableStateOf(false)
        private set
    var pickupSlotsFailed by mutableStateOf(false)
        private set

    fun selectMethod(method: DeliveryMethod) {
        val needsPickupSlot = method == DeliveryMethod.PICKUP && shopRepository != null
        state = state.copy(
            method = method,
            pickupSlotStart = null,
            pickupSlotRequired = needsPickupSlot,
        )
        if (method == DeliveryMethod.PICKUP) refreshPickupSlots(clearSelection = true)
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
            initializer { OrderViewModel(appContainer().shopRepository) }
        }
    }
}
