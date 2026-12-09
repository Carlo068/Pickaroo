package com.example.pikaroo.common.network

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional
import com.example.pikaroo.graphql.generated.AuthLoginMutation
import com.example.pikaroo.graphql.generated.AuthLogoutMutation
import com.example.pikaroo.graphql.generated.AuthRefreshMutation
import com.example.pikaroo.graphql.generated.UpdateCustomerProfileMutation
import com.example.pikaroo.graphql.generated.RequestCustomerEmailChangeMutation
import com.example.pikaroo.graphql.generated.ChangeCustomerPasswordMutation
import com.example.pikaroo.graphql.generated.RequestPasswordRecoveryMutation
import com.example.pikaroo.graphql.generated.ResetPasswordMutation
import com.example.pikaroo.graphql.generated.ResendCustomerVerificationMutation
import com.example.pikaroo.graphql.generated.VerifyCustomerEmailMutation
import com.example.pikaroo.graphql.generated.CurrentUserAndAccessQuery
import com.example.pikaroo.graphql.generated.RegisterCustomerMutation
import com.example.pikaroo.graphql.generated.type.CreateUserInput
import com.example.pikaroo.graphql.generated.type.LoginInput
import com.example.pikaroo.ui.auth.model.LoginRequest
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.LogoutRequest
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.auth.model.RefreshRequest
import com.example.pikaroo.ui.auth.model.RefreshResponse
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.RegisterRequest
import com.example.pikaroo.ui.auth.model.RegistrationResponse
import com.example.pikaroo.ui.auth.model.UserDto
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.Locale

/** Auth adapter for the deployed GraphQL API, retaining the app's existing AuthApi contract. */
class GraphQlAuthApi(private val apollo: ApolloClient) : com.example.pikaroo.ui.auth.network.AuthApi {
    override suspend fun register(body: RegisterRequest): RegistrationResponse {
        val result = apollo.mutation(RegisterCustomerMutation(
            CreateUserInput(name = body.name, email = body.email, password = body.password)
        )).execute().requireData().registerCustomer
        return RegistrationResponse(accepted = result.accepted, user = UserDto("", body.name, body.email))
    }

    override suspend fun login(body: LoginRequest): LoginResponse {
        val data = apollo.mutation(
            AuthLoginMutation(LoginInput(email = body.email.trim(), password = body.password))
        ).execute().requireData()
        return data.login.toLoginResponse()
    }

    override suspend fun refresh(body: RefreshRequest): RefreshResponse {
        val data = apollo.mutation(AuthRefreshMutation(body.refresh)).execute().requireData()
        return RefreshResponse(
            access = data.refreshToken.token,
            refresh = data.refreshToken.refreshToken,
        )
    }

    override suspend fun logout(bearer: String, body: LogoutRequest) {
        apollo.mutation(AuthLogoutMutation(Optional.present(body.refresh)))
            .addHttpHeader("Authorization", bearer)
            .execute()
            .requireData()
    }

    override suspend fun me(bearer: String): MeResponse {
        val data = apollo.query(CurrentUserAndAccessQuery())
            .addHttpHeader("Authorization", bearer)
            .execute()
            .requireData()
        val user = data.me ?: throw apiFailure("UNAUTHENTICATED", "The current session is no longer valid")
        val access = data.myAccess
        return MeResponse(
            user = UserDto(id = user.id, name = user.name, email = user.email),
            roles = listOf(access.role.toRoleAssignment(access.stores.firstOrNull()?.id)),
            permissions = access.permissions,
        )
    }

    override suspend fun updateCustomerProfile(name: String): UserDto {
        val user = apollo.mutation(UpdateCustomerProfileMutation(name.trim()))
            .execute().requireData().updateCustomerProfile
        return UserDto(id = user.id, name = user.name, email = user.email)
    }

    override suspend fun requestCustomerEmailChange(email: String): Boolean = apollo
        .mutation(RequestCustomerEmailChangeMutation(email)).execute().requireData().requestCustomerEmailChange

    override suspend fun changeCustomerPassword(currentPassword: String, newPassword: String): Boolean = apollo
        .mutation(ChangeCustomerPasswordMutation(currentPassword, newPassword)).execute().requireData().changeCustomerPassword

    override suspend fun requestPasswordRecovery(email: String): Boolean = apollo
        .mutation(RequestPasswordRecoveryMutation(email.trim())).execute().requireData().requestPasswordRecovery.accepted

    override suspend fun resetPassword(token: String, newPassword: String): Boolean = apollo
        .mutation(ResetPasswordMutation(token = token, newPassword = newPassword))
        .execute().requireData().resetPassword

    override suspend fun resendCustomerVerification(email: String): Boolean = apollo
        .mutation(ResendCustomerVerificationMutation(email.trim())).execute().requireData().resendCustomerVerification

    override suspend fun verifyCustomerEmail(token: String): Boolean = apollo
        .mutation(VerifyCustomerEmailMutation(token)).execute().requireData().verifyCustomerEmail

    private fun AuthLoginMutation.Login.toLoginResponse() = LoginResponse(
        access = token,
        refresh = refreshToken,
        user = UserDto(id = user.id, name = user.name, email = user.email),
        roles = listOf(access.role.toRoleAssignment(access.stores.firstOrNull()?.id)),
        permissions = access.permissions,
    )

    private fun com.example.pikaroo.graphql.generated.type.UserRole.toRoleAssignment(shopId: String?) =
        RoleAssignment(
            role = when (this) {
                com.example.pikaroo.graphql.generated.type.UserRole.CUSTOMER -> "customer"
                com.example.pikaroo.graphql.generated.type.UserRole.STAFF -> "staff"
                com.example.pikaroo.graphql.generated.type.UserRole.DELIVERY -> "driver"
                com.example.pikaroo.graphql.generated.type.UserRole.MANAGER -> "owner"
                com.example.pikaroo.graphql.generated.type.UserRole.OWNER -> "owner"
                com.example.pikaroo.graphql.generated.type.UserRole.ADMIN -> "admin"
                com.example.pikaroo.graphql.generated.type.UserRole.UNKNOWN__ -> "customer"
            },
            shopId = shopId,
        )

    private fun <D : Operation.Data> ApolloResponse<D>.requireData(): D {
        val responseErrors = errors
        if (!responseErrors.isNullOrEmpty()) throw responseErrors.first().toHttpException()
        exception?.let { throw it }
        return data ?: throw apiFailure("EMPTY_RESPONSE", "The API returned no authentication data")
    }

    private fun Error.toHttpException(): HttpException {
        val code = extensions?.get("code")?.toString()?.uppercase(Locale.ROOT) ?: "GRAPHQL_ERROR"
        val status = when (code) {
            "UNAUTHENTICATED", "INVALID_CREDENTIALS", "INVALID_REFRESH_TOKEN", "REFRESH_TOKEN_REUSED" -> 401
            "FORBIDDEN", "PERMISSION_REQUIRED", "EMAIL_NOT_VERIFIED" -> 403
            "NOT_FOUND" -> 404
            "RATE_LIMITED" -> 429
            "SERVICE_UNAVAILABLE" -> 503
            else -> 400
        }
        return apiFailure(code, message, status)
    }

    private fun apiFailure(code: String, message: String, status: Int = 400): HttpException {
        val body = JsonObject().apply {
            add("error", JsonObject().apply {
                addProperty("code", code)
                addProperty("message", message)
            })
        }.toString().toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(status, body))
    }
}
