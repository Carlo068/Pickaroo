package com.example.pikaroo.ui.auth.network

import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.LogoutRequest
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.auth.model.RefreshRequest
import com.example.pikaroo.ui.auth.model.RefreshResponse
import com.example.pikaroo.ui.auth.model.RegisterRequest
import com.example.pikaroo.ui.auth.model.RegistrationResponse
import com.example.pikaroo.common.network.GraphQlAuthApi
import com.apollographql.apollo.ApolloClient
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/** Contrato de autenticación de PickarooAPI (docs/PLAN.md §5). Lo implementan el mock y, luego, Retrofit. */
interface AuthApi {

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): RegistrationResponse

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): RefreshResponse

    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String, @Body body: LogoutRequest)

    @GET("me")
    suspend fun me(@Header("Authorization") bearer: String): MeResponse

    suspend fun updateCustomerProfile(name: String): com.example.pikaroo.ui.auth.model.UserDto = throw UnsupportedOperationException("Profile edit is not available in this API adapter")
    suspend fun requestCustomerEmailChange(email: String): Boolean = throw UnsupportedOperationException("Email changes are not available in this API adapter")
    suspend fun changeCustomerPassword(currentPassword: String, newPassword: String): Boolean = throw UnsupportedOperationException("Password changes are not available in this API adapter")
    suspend fun requestPasswordRecovery(email: String): Boolean = throw UnsupportedOperationException("Password recovery is not available in this API adapter")
    suspend fun resetPassword(token: String, newPassword: String): Boolean = throw UnsupportedOperationException("Password recovery is not available in this API adapter")
    suspend fun resendCustomerVerification(email: String): Boolean = throw UnsupportedOperationException("Email verification is not available in this API adapter")
    suspend fun verifyCustomerEmail(token: String): Boolean = throw UnsupportedOperationException("Email verification is not available in this API adapter")
}

class RemoteAuthApi(apollo: ApolloClient) : AuthApi by GraphQlAuthApi(apollo) {
}
