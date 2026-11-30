package com.example.pikaroo.ui.user.data

import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.model.MeResponse
import com.example.pikaroo.ui.auth.model.UserDto
import com.example.pikaroo.ui.auth.network.AuthApi

interface UserRepository {
    suspend fun me(): MeResponse
    suspend fun updateCustomerProfile(name: String): UserDto
    suspend fun requestCustomerEmailChange(email: String): Boolean
    suspend fun changeCustomerPassword(currentPassword: String, newPassword: String): Boolean
}

class ApiUserRepository(private val api: AuthApi, private val authorized: AuthorizedCalls) : UserRepository {
    override suspend fun me() = authorized.call { api.me(it) }
    override suspend fun updateCustomerProfile(name: String) = authorized.call { api.updateCustomerProfile(name) }
    override suspend fun requestCustomerEmailChange(email: String) = authorized.call { api.requestCustomerEmailChange(email) }
    override suspend fun changeCustomerPassword(currentPassword: String, newPassword: String) = authorized.call { api.changeCustomerPassword(currentPassword, newPassword) }
}
