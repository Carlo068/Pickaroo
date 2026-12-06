package com.example.pikaroo.ui.auth

import com.example.pikaroo.ui.auth.model.Permission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionContractTest {
    @Test
    fun `delivery UI actions use the backend permission`() {
        val deliveryPermission = "orders:deliver"

        assertEquals(deliveryPermission, Permission.DELIVERY_READ_AVAILABLE)
        assertEquals(deliveryPermission, Permission.DELIVERY_ACCEPT)
        assertEquals(deliveryPermission, Permission.DELIVERY_UPDATE)
        assertEquals(deliveryPermission, Permission.LOCATION_WRITE)
        assertTrue(Permission.all.distinct().contains(deliveryPermission))
        assertEquals(Permission.all.size, Permission.all.distinct().size)
    }
}
