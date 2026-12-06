package com.example.pikaroo.ui.auth.data

import com.example.pikaroo.graphql.generated.MappingAccessQuery
import com.example.pikaroo.graphql.generated.type.UserRole
import com.example.pikaroo.ui.auth.model.RoleAssignment

fun MappingAccessQuery.MyAccess.toRoleAssignment(shopId: String? = null): RoleAssignment =
    RoleAssignment(role = role.toLegacyRole(), shopId = shopId)

fun MappingAccessQuery.MyAccess.toPermissions(): List<String> = permissions

private fun UserRole.toLegacyRole(): String = when (this) {
    UserRole.CUSTOMER -> "customer"
    UserRole.STAFF -> "staff"
    UserRole.DELIVERY -> "driver"
    UserRole.MANAGER -> "owner"
    UserRole.OWNER -> "owner"
    UserRole.ADMIN -> "admin"
    UserRole.UNKNOWN__ -> "customer"
}
