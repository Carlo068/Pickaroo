package com.example.pikaroo.common.network

import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.mock.MockErrors
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ApiErrorMessageMapperTest {
    @Test fun `known API error codes map to localized resources`() {
        assertEquals(UiText.Res(R.string.common_error_session), ApiErrorMessageMapper.fromCode("UNAUTHENTICATED"))
        assertEquals(UiText.Res(R.string.common_error_forbidden), ApiErrorMessageMapper.fromCode("FORBIDDEN"))
        assertEquals(UiText.Res(R.string.common_error_service_unavailable), ApiErrorMessageMapper.fromCode("SERVICE_UNAVAILABLE"))
        assertEquals(UiText.Res(R.string.common_error_conflict), ApiErrorMessageMapper.fromCode("EMAIL_ALREADY_REGISTERED"))
        assertEquals(UiText.Res(R.string.common_error_state_changed), ApiErrorMessageMapper.fromCode("PRICE_CHANGED"))
    }

    @Test fun `unknown and blank codes use a safe generic message`() {
        val generic = UiText.Res(R.string.common_error_generic)
        assertEquals(generic, ApiErrorMessageMapper.fromCode("NEW_SERVER_CODE"))
        assertEquals(generic, ApiErrorMessageMapper.fromCode(null))
        assertEquals(generic, ApiErrorMessageMapper.fromCode("  "))
    }

    @Test fun `network errors use a connection message without exposing exception text`() {
        assertEquals(UiText.Res(R.string.common_error_network), ApiErrorMessageMapper.fromThrowable(IOException("host.internal:443")))
        assertEquals(UiText.Res(R.string.common_error_generic), ApiErrorMessageMapper.fromThrowable(IllegalStateException("secret detail")))
    }

    @Test fun `server messages are never returned to the user`() {
        val error = MockErrors.http(500, "INTERNAL_SERVER_ERROR", "database password at db.internal")
        assertEquals(UiText.Res(R.string.common_error_server), ApiErrorMessageMapper.fromThrowable(error))
    }
}
