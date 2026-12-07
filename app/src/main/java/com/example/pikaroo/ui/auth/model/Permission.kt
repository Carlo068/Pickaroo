package com.example.pikaroo.ui.auth.model

/** Backend permission codes from PickarooAPI. The API still enforces each operation. */
object Permission {
    const val CATALOG_READ = "catalog:read"
    const val CART_USE = "cart:use"
    const val ORDER_CREATE = "order:create"
    const val ORDER_READ_OWN = "order:read:own"
    const val ORDER_CANCEL_OWN = "order:cancel:own"
    const val SHOP_ORDERS_READ = "orders:prepare"
    const val ORDER_STATUS_UPDATE = "orders:prepare"
    const val PRODUCT_STOCK_UPDATE = "stock:manage"
    const val PRODUCT_MANAGE = "catalog:manage"
    const val SLOTS_MANAGE = "stores:manage"
    const val STAFF_MANAGE = "staff:manage"
    const val SHOP_STATS_READ = "reports:view"
    // PickarooAPI authorizes delivery listing, acceptance, status changes, and
    // location reports through this single RBAC permission. Keep the UI gates
    // aligned with that contract; the API remains the enforcement authority.
    const val DELIVERY_READ_AVAILABLE = "orders:deliver"
    const val DELIVERY_ACCEPT = "orders:deliver"
    const val DELIVERY_UPDATE = "orders:deliver"
    const val LOCATION_WRITE = "orders:deliver"

    val all = listOf(
        CATALOG_READ, CART_USE, ORDER_CREATE, ORDER_READ_OWN, ORDER_CANCEL_OWN,
        SHOP_ORDERS_READ, ORDER_STATUS_UPDATE, PRODUCT_STOCK_UPDATE, PRODUCT_MANAGE,
        SLOTS_MANAGE, STAFF_MANAGE, SHOP_STATS_READ,
        DELIVERY_READ_AVAILABLE, DELIVERY_ACCEPT, DELIVERY_UPDATE, LOCATION_WRITE
    ).distinct()
}

/** Modo en el que usa la app un usuario; el orden es la prioridad para elegir el modo inicial. */
enum class RoleMode {
    SHOP, DRIVER, CUSTOMER;

    companion object {
        fun of(role: String): RoleMode? = when (role) {
            // Administrators use the staff/shop shell; backend permissions remain authoritative.
            "admin", "staff", "owner" -> SHOP
            "driver" -> DRIVER
            "customer" -> CUSTOMER
            else -> null
        }
    }
}
