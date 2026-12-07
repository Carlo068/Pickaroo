package com.example.pikaroo.ui.shop

import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.orders.model.OrderStatus
import com.example.pikaroo.ui.shop.data.toApiOrderStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ShopOrderStatusMappingTest {
    @Test
    fun `shop transitions map to shared backend statuses`() {
        assertEquals(ApiOrderStatus.CONFIRMED, OrderStatus.ACCEPTED.toApiOrderStatus())
        assertEquals(ApiOrderStatus.PREPARING, OrderStatus.PREPARING.toApiOrderStatus())
        assertEquals(ApiOrderStatus.READY, OrderStatus.READY.toApiOrderStatus())
        assertEquals(ApiOrderStatus.DELIVERED, OrderStatus.PICKED_UP.toApiOrderStatus())
    }

    @Test
    fun `delivery statuses keep backend semantics`() {
        assertEquals(ApiOrderStatus.IN_DELIVERY, OrderStatus.OUT_FOR_DELIVERY.toApiOrderStatus())
        assertEquals(ApiOrderStatus.DELIVERED, OrderStatus.DELIVERED.toApiOrderStatus())
    }

    @Test(expected = IllegalStateException::class)
    fun `legacy driver assignment state is rejected`() {
        OrderStatus.DRIVER_ASSIGNED.toApiOrderStatus()
    }
}
