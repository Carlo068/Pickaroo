package com.example.pikaroo.ui.orders

import com.example.pikaroo.graphql.generated.MappingPackagesQuery
import com.example.pikaroo.graphql.generated.MappingStoresQuery
import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.graphql.generated.type.UserRole
import com.example.pikaroo.ui.auth.data.toPermissions
import com.example.pikaroo.ui.auth.data.toRoleAssignment
import com.example.pikaroo.ui.cart.model.ComboDto
import com.example.pikaroo.ui.orders.data.toOrderStatus
import com.example.pikaroo.ui.orders.data.toShopSummaryDto
import com.example.pikaroo.ui.products.data.toComboDto
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class GraphQlMappingTest {
    @Test fun orderStatusesMapToExistingClientStatuses() {
        assertEquals(OrderStatus.PLACED, ApiOrderStatus.PENDING.toOrderStatus())
        assertEquals(OrderStatus.ACCEPTED, ApiOrderStatus.CONFIRMED.toOrderStatus())
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, ApiOrderStatus.IN_DELIVERY.toOrderStatus())
        assertEquals(OrderStatus.PICKED_UP, ApiOrderStatus.DELIVERED.toOrderStatus(Fulfilment.PICKUP))
        assertEquals(OrderStatus.CANCELLED, ApiOrderStatus.CANCELLED.toOrderStatus())
    }

    @Test fun accessMapsRoleAndPreservesServerPermissions() {
        val access = com.example.pikaroo.graphql.generated.MappingAccessQuery.MyAccess(
            userId = "user-1", role = UserRole.MANAGER, permissions = listOf("orders:prepare", "stores:read")
        )
        assertEquals("owner", access.toRoleAssignment("store-1").role)
        assertEquals("store-1", access.toRoleAssignment("store-1").shopId)
        assertEquals(listOf("orders:prepare", "stores:read"), access.toPermissions())
    }

    @Test fun storeMapsLocationIntoLegacyShopSummary() {
        val shop = MappingStoresQuery.Store("store-1", "Central", MappingStoresQuery.Address("Main St", "Chihuahua", 28.6, -106.1))
        assertEquals("Main St, Chihuahua", shop.toShopSummaryDto().address)
        assertEquals(28.6, shop.toShopSummaryDto().lat, 0.0)
    }

    @Test fun packageMapsToComboWithoutLosingItsIdentity() {
        val shop = MappingPackagesQuery.Store("store-1", "Central", MappingPackagesQuery.Address("Main St", "Chihuahua", null, null))
        val combo = MappingPackagesQuery.Package("package-1", "Family pack", null, 199.0, null, shop).toComboDto()
        assertEquals(ComboDto("package-1", "Family pack", "", 199.0, "", "store-1", "Central"), combo)
    }
}
