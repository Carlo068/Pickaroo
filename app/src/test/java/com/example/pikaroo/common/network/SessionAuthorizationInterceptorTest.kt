package com.example.pikaroo.common.network

import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.UserDto
import com.apollographql.apollo.api.http.HttpMethod
import com.apollographql.apollo.api.http.HttpRequest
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

    @Test
    fun explicitOperationAuthorizationTakesPrecedenceOverPersistedSession() {
        val session = SessionRepository(InMemoryStringStore())
        session.save(loginResponse("stale-token"))
        val interceptor = SessionAuthorizationInterceptor(session)
        val request = HttpRequest.Builder(HttpMethod.Post, "https://api.example.test/graphql")
            .addHeader("Authorization", "Bearer just-refreshed-token")
            .build()

        val headers = interceptor.addSessionAuthorization(request).headers
            .filter { it.name.equals("Authorization", ignoreCase = true) }

        assertEquals(1, headers.size)
        assertEquals("Bearer just-refreshed-token", headers.single().value)
    }

    private fun loginResponse(accessToken: String) = LoginResponse(
        access = accessToken,
        refresh = "refresh-token",
        user = UserDto("user-1", "Justin", "justin@example.test"),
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
