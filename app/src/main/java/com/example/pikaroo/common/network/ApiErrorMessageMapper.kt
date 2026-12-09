package com.example.pikaroo.common.network

import com.example.pikaroo.R
import com.example.pikaroo.common.mock.toApiError
import com.example.pikaroo.common.text.UiText
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale

/** Maps stable PickarooAPI error codes to safe, localized copy. Server messages stay out of UI. */
object ApiErrorMessageMapper {
    fun fromCode(code: String?): UiText = when (code?.trim()?.uppercase(Locale.ROOT)) {
        "UNAUTHENTICATED", "INVALID_CREDENTIALS", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED" ->
            UiText.Res(R.string.common_error_session)
        "FORBIDDEN" -> UiText.Res(R.string.common_error_forbidden)
        "NOT_FOUND" -> UiText.Res(R.string.common_error_not_found)
        "SERVICE_UNAVAILABLE" -> UiText.Res(R.string.common_error_service_unavailable)
        "RATE_LIMITED" -> UiText.Res(R.string.common_error_rate_limited)
        "EMAIL_NOT_VERIFIED" -> UiText.Res(R.string.login_error_email_not_verified)
        "VALIDATION_ERROR", "BAD_USER_INPUT", "GRAPHQL_VALIDATION_FAILED", "GRAPHQL_PARSE_FAILED",
        "INVALID_NAME", "INVALID_PRICE", "INVALID_STOCK", "INVALID_QUANTITY", "INVALID_DAY_FORMAT" ->
            UiText.Res(R.string.common_error_invalid_data)
        "DUPLICATE_VALUE", "EMAIL_ALREADY_REGISTERED" -> UiText.Res(R.string.common_error_conflict)
        "SLOT_FULL" -> UiText.Res(R.string.checkout_pickup_slot_full)
        "QUOTE_EXPIRED", "QUOTE_MISMATCH", "PRICE_CHANGED", "INVALID_ORDER_STATE",
        "INVALID_ORDER_STATUS", "INVALID_STATUS_TRANSITION", "ORDER_ALREADY_IN_STATUS" ->
            UiText.Res(R.string.common_error_state_changed)
        "INTERNAL_SERVER_ERROR" -> UiText.Res(R.string.common_error_server)
        null, "", "GRAPHQL_ERROR" -> UiText.Res(R.string.common_error_generic)
        else -> UiText.Res(R.string.common_error_generic)
    }

    fun fromThrowable(error: Throwable): UiText = when (error) {
        is IOException -> UiText.Res(R.string.common_error_network)
        is HttpException -> {
            val code = error.toApiError()?.code
            fromCode(code ?: when (error.code()) {
                401 -> "UNAUTHENTICATED"
                403 -> "FORBIDDEN"
                404 -> "NOT_FOUND"
                409 -> "QUOTE_MISMATCH"
                429 -> "RATE_LIMITED"
                503 -> "SERVICE_UNAVAILABLE"
                else -> null
            })
        }
        else -> UiText.Res(R.string.common_error_generic)
    }
}
