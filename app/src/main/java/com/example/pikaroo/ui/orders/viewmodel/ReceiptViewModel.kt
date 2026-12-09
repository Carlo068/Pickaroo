package com.example.pikaroo.ui.orders.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pikaroo.appContainer
import com.example.pikaroo.ui.orders.data.OrdersRepository
import com.example.pikaroo.ui.orders.model.OrderDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText

data class ReceiptUiState(
    val order: OrderDto? = null,
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isCancelling: Boolean = false,
    val cancelError: UiText? = null,
    val cancelBlocked: Boolean = false,
)

class ReceiptViewModel(private val orderId: String?, private val repository: OrdersRepository) : ViewModel() {
    private val _state = MutableStateFlow(ReceiptUiState())
    val state = _state.asStateFlow()

    private var jobActive = false

    val canCancel: Boolean get() = repository.supportsCancel

    fun cancel() {
        val order = _state.value.order ?: return
        if (!canCancel || order.status != com.example.pikaroo.ui.orders.model.OrderStatus.PLACED || _state.value.isCancelling || _state.value.cancelBlocked) return
        _state.value = _state.value.copy(isCancelling = true, cancelError = null)
        viewModelScope.launch {
            try {
                val updated = repository.cancel(order.id)
                _state.value = _state.value.copy(order = updated, isCancelling = false)
            } catch (e: CancellationException) {
                _state.value = _state.value.copy(isCancelling = false)
                throw e
            } catch (e: HttpException) {
                val latest = if (e.code() == 409) runCatching { repository.get(order.id) }.getOrNull() else null
                _state.value = _state.value.copy(
                    order = latest ?: _state.value.order,
                    isCancelling = false,
                    cancelBlocked = e.code() == 409,
                    cancelError = UiText.Res(when (e.code()) {
                        403 -> R.string.order_error_forbidden
                        409 -> R.string.order_cancel_too_late
                        else -> R.string.order_cancel_error
                    }),
                )
            } catch (_: Exception) {
                _state.value = _state.value.copy(isCancelling = false, cancelError = UiText.Res(R.string.order_cancel_error))
            }
        }
    }

    init { load() }

    fun load() {
        if (_state.value.isLoading && jobActive) return
        jobActive = true
        _state.value = ReceiptUiState()
        viewModelScope.launch {
            try {
                val order = if (orderId != null) repository.get(orderId)
                    else repository.listMine().maxByOrNull { it.createdAt }
                _state.value = ReceiptUiState(order, false, if (order == null) UiText.Res(R.string.orders_empty_title) else null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _state.value = ReceiptUiState(isLoading = false, error = when (e.code()) {
                    403 -> UiText.Res(R.string.order_error_forbidden)
                    404 -> UiText.Res(R.string.order_error_not_found)
                    else -> UiText.Res(R.string.receipt_error_load)
                })
            } catch (_: Exception) {
                _state.value = ReceiptUiState(isLoading = false, error = UiText.Res(R.string.receipt_error_load_retry))
            } finally { jobActive = false }
        }
    }

    companion object {
        fun factory(orderId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer { ReceiptViewModel(orderId, appContainer().ordersRepository) }
        }
    }
}
