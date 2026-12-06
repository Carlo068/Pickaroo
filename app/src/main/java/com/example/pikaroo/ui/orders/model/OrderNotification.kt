package com.example.pikaroo.ui.orders.model

data class OrderNotificationDto(
    val id: String,
    val orderId: String,
    val orderNumber: String,
    val storeName: String?,
    val mode: String,
    val status: String,
    val occurredAt: String,
)

data class OrderNotificationPageDto(
    val items: List<OrderNotificationDto>,
    val nextCursor: String?,
)
