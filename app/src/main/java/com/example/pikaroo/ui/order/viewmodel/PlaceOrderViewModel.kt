package com.example.pikaroo.ui.order.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.order.model.DeliveryMethod
import com.example.pikaroo.ui.order.model.OrderState
import com.example.pikaroo.ui.orders.data.OrdersRepository
import com.example.pikaroo.ui.cart.data.CartCheckoutRepository
import com.example.pikaroo.ui.cart.data.CartPriceChangedException
import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.orders.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.common.network.ApiErrorMessageMapper
import com.example.pikaroo.common.mock.toApiError
import retrofit2.HttpException

data class PlaceOrderUiState(
    val isSaving: Boolean = false,
    val error: UiText? = null,
    val updatedQuoteTotal: Money? = null,
    val acceptedQuoteId: String? = null,
    val acceptedCart: List<CartItem>? = null,
    val acceptedDelivery: OrderState? = null,
    val pickupSlotConflict: Boolean = false,
)

class PlaceOrderViewModel(
    private val orders: OrdersRepository,
    private val cartCheckout: CartCheckoutRepository? = null,
    private val shopRepository: ShopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PlaceOrderUiState())
    val state = _state.asStateFlow()
    private var pending: CreateOrderRequest? = null

    fun place(cart: CartUiState, delivery: OrderState, onSaved: (OrderDto) -> Unit) {
        if (_state.value.isSaving || !delivery.canReview(cart)) return
        val selectedShopId = shopRepository.selectedShopId()
        if (selectedShopId.isNullOrBlank()) {
            _state.value = PlaceOrderUiState(error = UiText.Res(R.string.checkout_select_shop_first))
            return
        }
        val draft = CreateOrderRequest(
            requestId = "", shopId = selectedShopId,
            fulfilment = if (delivery.method == DeliveryMethod.PICKUP) Fulfilment.PICKUP else Fulfilment.DELIVERY,
            items = cart.items.map { OrderLineDto(it.productId, it.name, it.quantity, it.price.toMajorUnits(), 0, it.lineTotal.toMajorUnits()) },
            address = if (delivery.method == DeliveryMethod.DELIVERY) delivery.address.trim() else null,
            pickupSlotStart = delivery.pickupSlotStart,
        )
        val request = pending?.takeIf { it.copy(requestId = "") == draft }
            ?: draft.copy(requestId = UUID.randomUUID().toString())
        pending = request
        val previousState = _state.value
        val acceptedQuoteId = previousState.acceptedQuoteId.takeIf {
            previousState.acceptedCart == cart.items && previousState.acceptedDelivery == delivery
        } ?: cart.quoteId.takeIf { cart.isServerBacked && cart.quoteMode == delivery.method }
        _state.value = PlaceOrderUiState(isSaving = true)
        viewModelScope.launch {
            val saved = try {
                cartCheckout?.checkout(cart.items, delivery, request.requestId, acceptedQuoteId, delivery.pickupSlotStart) ?: orders.create(request)
            } catch (e: CancellationException) {
                _state.value = PlaceOrderUiState()
                throw e
            } catch (e: CartPriceChangedException) {
                _state.value = PlaceOrderUiState(
                    error = UiText.Res(R.string.checkout_price_changed),
                    updatedQuoteTotal = e.total,
                    acceptedQuoteId = e.quoteId,
                    acceptedCart = cart.items.toList(),
                    acceptedDelivery = delivery,
                )
                return@launch
            } catch (error: Exception) {
                val apiCode = (error as? HttpException)?.toApiError()?.code
                _state.value = PlaceOrderUiState(
                    error = if (apiCode != null) ApiErrorMessageMapper.fromCode(apiCode) else ApiErrorMessageMapper.fromThrowable(error),
                    pickupSlotConflict = apiCode == "SLOT_FULL",
                )
                return@launch
            }
            // El callback de éxito queda fuera del catch: no confundir navegación con fallo de guardado.
            onSaved(saved)
            pending = null
            _state.value = PlaceOrderUiState()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { PlaceOrderViewModel(appContainer().ordersRepository, appContainer().cartCheckoutRepository, appContainer().shopRepository) }
        }
    }
}
