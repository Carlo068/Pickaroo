package com.example.pikaroo.ui.navigation

import com.example.pikaroo.ui.auth.model.RoleMode

sealed class AppRoute(val route: String) {
    object Login : AppRoute("login")
    object PasswordRecovery : AppRoute("password_recovery")
    object VerifyEmail : AppRoute("verify_email")
    object ShopSelection : AppRoute("shop_selection")
    object Catalog : AppRoute("catalog")
    object Tabs : AppRoute("tabs")
    object ShopHome : AppRoute("shop")
    object DriverHome : AppRoute("driver")

    // Rutas dentro de las pestañas
    object Home : AppRoute("home")
    object Offers : AppRoute("offers")
    object Order : AppRoute("order")
    object Products : AppRoute("products")
    object ProductDetail : AppRoute("product_detail/{productId}") {
        fun create(productId: String) = "product_detail/${android.net.Uri.encode(productId)}"
    }
    object BundleDetail : AppRoute("bundle_detail/{bundleId}") {
        fun create(bundleId: String) = "bundle_detail/${android.net.Uri.encode(bundleId)}"
    }
    object User : AppRoute("user")
    object AddressBook : AppRoute("address_book")
    object Cart : AppRoute("cart")
    object OrderLookup : AppRoute("order_lookup")
    object Receipt : AppRoute("receipt/{orderId}") {
        fun create(orderId: String) = "receipt/${android.net.Uri.encode(orderId)}"
    }
    object Orders : AppRoute("orders")
    object Tracking : AppRoute("tracking/{orderId}") {
        fun create(orderId: String) = "tracking/$orderId"
    }
}

/** Pantalla de inicio de cada modo; sin modo válido se vuelve al login. */
fun homeRouteFor(mode: RoleMode?): String = when (mode) {
    RoleMode.SHOP -> AppRoute.ShopHome.route
    RoleMode.DRIVER -> AppRoute.DriverHome.route
    RoleMode.CUSTOMER -> AppRoute.Tabs.route
    null -> AppRoute.Login.route
}

/** Where the verification screen leads: the live session's home, or login when there is none. */
fun verifyEmailExitRoute(isLoggedIn: Boolean, activeMode: RoleMode?): String =
    if (isLoggedIn && activeMode != null) homeRouteFor(activeMode) else AppRoute.Login.route

object NavTestTags {
    const val CUSTOMER_HOME = "home_customer"
    const val SHOP_HOME = "home_shop"
    const val DRIVER_HOME = "home_driver"
    fun switchTo(mode: RoleMode) = "switch_${mode.name}"
}
