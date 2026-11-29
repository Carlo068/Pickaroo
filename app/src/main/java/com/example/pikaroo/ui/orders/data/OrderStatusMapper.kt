package com.example.pikaroo.ui.orders.data

import com.example.pikaroo.graphql.generated.type.OrderStatus as ApiOrderStatus
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderStatus

fun ApiOrderStatus.toOrderStatus(fulfilment: Fulfilment = Fulfilment.DELIVERY): OrderStatus = when (this) {
    ApiOrderStatus.PENDING -> OrderStatus.PLACED
    ApiOrderStatus.CONFIRMED -> OrderStatus.ACCEPTED
    ApiOrderStatus.PREPARING -> OrderStatus.PREPARING
    ApiOrderStatus.READY -> OrderStatus.READY
    ApiOrderStatus.IN_DELIVERY -> OrderStatus.OUT_FOR_DELIVERY
    ApiOrderStatus.DELIVERED -> if (fulfilment == Fulfilment.PICKUP) OrderStatus.PICKED_UP else OrderStatus.DELIVERED
    ApiOrderStatus.CANCELLED -> OrderStatus.CANCELLED
    ApiOrderStatus.UNKNOWN__ -> OrderStatus.PLACED
}
