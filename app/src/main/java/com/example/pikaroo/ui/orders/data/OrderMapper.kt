package com.example.pikaroo.ui.orders.data

import com.example.pikaroo.graphql.generated.fragment.OrderDetails
import com.example.pikaroo.graphql.generated.type.OrderMode
import com.example.pikaroo.ui.orders.model.DeliveryDto
import com.example.pikaroo.ui.orders.model.Fulfilment
import com.example.pikaroo.ui.orders.model.OrderDto
import com.example.pikaroo.ui.orders.model.OrderEventDto
import com.example.pikaroo.ui.orders.model.OrderLineDto
import com.example.pikaroo.ui.orders.model.ShopSummaryDto

fun OrderDetails.toOrderDto(): OrderDto {
    val fulfilment = mode.toFulfilment()
    val address = deliveryAddress
    return OrderDto(
        id = id,
        shopId = store.id,
        customerId = user.id,
        fulfilment = fulfilment,
        status = status.toOrderStatus(fulfilment),
        items = items.map { line ->
            OrderLineDto(
                productId = line.product?.id ?: line.`package`?.id.orEmpty(),
                name = line.name,
                quantity = line.quantity,
                unitPrice = line.unitPrice,
                discountPercentage = line.discountPercent.toInt(),
                lineTotal = line.lineTotal,
            )
        },
        subtotal = subtotal,
        deliveryFee = deliveryFee,
        total = total,
        pickup = pickupSlotStart?.toString()?.let { com.example.pikaroo.ui.orders.model.PickupDto(it) },
        delivery = address?.let {
            DeliveryDto(
                address = listOf(it.street, it.city).filter(String::isNotBlank).joinToString(", "),
                lat = it.lat,
                lng = it.lng,
                driverId = driver?.id,
            )
        },
        createdAt = createdAt.toString(),
        orderNumber = number,
        driverName = driver?.name,
        shop = ShopSummaryDto(
            id = store.id,
            name = store.name,
            address = listOf(store.address.street, store.address.city).joinToString(", "),
            lat = store.address.lat ?: 0.0,
            lng = store.address.lng ?: 0.0,
        ),
    )
}

fun OrderDetails.toOrderEvents(): List<OrderEventDto> = statusHistory.map { change ->
    OrderEventDto(
        status = change.status.toOrderStatus(mode.toFulfilment()),
        at = change.at.toString(),
        by = change.by?.name ?: change.byRole?.rawValue ?: "system",
    )
}

fun OrderMode.toFulfilment() = if (this == OrderMode.PICKUP) Fulfilment.PICKUP else Fulfilment.DELIVERY
