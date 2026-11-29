package com.example.pikaroo.common.network

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.http.HttpRequest
import com.apollographql.apollo.api.http.HttpResponse
import com.apollographql.apollo.network.http.HttpInterceptor
import com.apollographql.apollo.network.http.HttpInterceptorChain
import com.example.pikaroo.BuildConfig
import com.example.pikaroo.ui.auth.data.SessionRepository

/** Builds the Android GraphQL client against the deployed Pickaroo API gateway. */
class PickarooApolloClient(
    private val sessionRepository: SessionRepository,
    private val serverUrl: String = BuildConfig.API_URL
) {
    fun create(): ApolloClient = ApolloClient.Builder()
        .serverUrl(serverUrl)
        .addHttpInterceptor(SessionAuthorizationInterceptor(sessionRepository))
        .build()
}

/** Reads the current session on every request so login, refresh, and logout take effect immediately. */
class SessionAuthorizationInterceptor(
    private val sessionRepository: SessionRepository
) : HttpInterceptor {
    internal fun authorizationHeader(): String? =
        sessionRepository.accessToken().takeIf(String::isNotBlank)?.let { "Bearer $it" }

    override suspend fun intercept(
        request: HttpRequest,
        chain: HttpInterceptorChain
    ): HttpResponse {
        val authorization = authorizationHeader()
        val authenticatedRequest = if (authorization == null) {
            request
        } else {
            request.newBuilder()
                .addHeader("Authorization", authorization)
                .build()
        }
        return chain.proceed(authenticatedRequest)
    }
}
