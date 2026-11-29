package com.example.pikaroo.common.network

import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.UserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionAuthorizationInterceptorTest {
    @Test
    fun omitsAuthorizationWhenThereIsNoSession() {
        val interceptor = SessionAuthorizationInterceptor(SessionRepository(InMemoryStringStore()))

        assertNull(interceptor.authorizationHeader())
    }

    @Test
    fun readsTheCurrentAccessTokenFromTheSessionRepository() {
        val session = SessionRepository(InMemoryStringStore())
        val interceptor = SessionAuthorizationInterceptor(session)

        session.save(loginResponse("first-token"))
        assertEquals("Bearer first-token", interceptor.authorizationHeader())

        session.save(loginResponse("refreshed-token"))
        assertEquals("Bearer refreshed-token", interceptor.authorizationHeader())
    }

    private fun loginResponse(accessToken: String) = LoginResponse(
        access = accessToken,
        refresh = "refresh-token",
        user = UserDto("user-1", "justin", "Justin", "justin@example.test"),
        roles = listOf(RoleAssignment("customer")),
        permissions = listOf("catalog:read")
    )

    private class InMemoryStringStore : StringStore {
        private val values = mutableMapOf<String, String>()

        override fun get(key: String): String? = values[key]
        override fun put(key: String, value: String) { values[key] = value }
        override fun remove(key: String) { values.remove(key) }
    }
}
