package com.example.pikaroo.ui.navigation

import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Home
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.pikaroo.ui.home.view.HomeView
import com.example.pikaroo.ui.offers.view.OffersView
import com.example.pikaroo.ui.order.viewmodel.PlaceOrderViewModel
import com.example.pikaroo.ui.order.view.OrderView
import com.example.pikaroo.ui.products.view.ProductsView
import com.example.pikaroo.ui.products.view.ProductDetailView
import com.example.pikaroo.ui.user.view.UserView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import androidx.compose.ui.platform.LocalContext
import com.example.pikaroo.ui.auth.model.RoleMode
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.pikaroo.ui.cart.view.CartView
import com.example.pikaroo.ui.orders.view.OrderLookupView
import com.example.pikaroo.ui.orders.view.ReceiptView
import com.example.pikaroo.ui.orders.view.OrdersView
import com.example.pikaroo.ui.orders.view.TrackingView
import com.example.pikaroo.ui.cart.viewmodel.CartViewModel
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.notifications.CustomerOrderNotificationScheduler
import kotlinx.coroutines.flow.first

@Composable
fun TabsScaffold(
    initialOrderId: String? = null,
    notificationRequestId: Long = 0L,
    onLogout: () -> Unit = {},
    otherModes: List<RoleMode> = emptyList(),
    onSwitchMode: (RoleMode) -> Unit = {}
) {
    val nestedNavController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(initialOrderId, notificationRequestId) {
        initialOrderId?.let { orderId ->
            nestedNavController.currentBackStackEntryFlow.first()
            val session = context.appContainer().sessionRepository
            if (RoleMode.CUSTOMER in session.availableModes()) session.setActiveMode(RoleMode.CUSTOMER)
            nestedNavController.navigate(AppRoute.Tracking.create(orderId)) { launchSingleTop = true }
        }
    }

    // Compartido para enviar el filtro de Inicio a Productos.
    val productosViewModel: ProductsViewModel = viewModel(factory = ProductsViewModel.Factory)

    LaunchedEffect(Unit) {
        CustomerOrderNotificationScheduler.schedule(context)
        CustomerOrderNotificationScheduler.syncNow(context)
    }
    val cartViewModel: CartViewModel = viewModel(factory = CartViewModel.factory(context, context.appContainer().shopperCartRepository))
    val cartState by cartViewModel.uiState.collectAsState()
    val placeOrderViewModel: PlaceOrderViewModel = viewModel(factory = PlaceOrderViewModel.Factory)
    val placeState by placeOrderViewModel.state.collectAsState()

    val openCart = { nestedNavController.navigate(AppRoute.Cart.route) { launchSingleTop = true } }

    Scaffold(
        bottomBar = {
            BottomNavigationBar(
                navController = nestedNavController
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = nestedNavController,
            startDestination = AppRoute.Home.route,
            // The padding already covers the system bars and the bottom bar; consuming it keeps the
            // screens' own Scaffolds and imePadding from adding the same insets a second time.
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(200)) },
        ) {
            composable(AppRoute.Home.route) {
                HomeView(
                    viewModel = productosViewModel,
                    onOpenProducts = { category ->
                        productosViewModel.selectCategory(category)
                        nestedNavController.navigateToTab(AppRoute.Products.route)
                    },
                    onOpenCollection = { portfolio ->
                        productosViewModel.openCollection(portfolio.collectionId, portfolio.storeId ?: productosViewModel.state.selectedStoreId)
                        nestedNavController.navigateToTab(AppRoute.Products.route)
                    },
                    onOpenCatalogGroup = { group ->
                        productosViewModel.openCollection(group.id, group.storeId ?: productosViewModel.state.selectedStoreId)
                        nestedNavController.navigateToTab(AppRoute.Products.route)
                    },
                    onOpenBanner = { banner ->
                        banner.collectionId?.let { productosViewModel.openCollection(it) }
                            ?.also { nestedNavController.navigateToTab(AppRoute.Products.route) }
                            ?: banner.productId?.let { nestedNavController.navigate(AppRoute.ProductDetail.create(it)) }
                    },
                    onOpenProduct = { product -> nestedNavController.navigate(AppRoute.ProductDetail.create(product.id)) },
                    cartItemCount = cartState.itemCount,
                    onOpenCart = openCart,
                    onAddToCart = cartViewModel::add,
                    onToggleFavorite = { productosViewModel.toggleFavorite(it.id) },
                    onClearCart = cartViewModel::clear,
                )
            }

            composable(AppRoute.Offers.route) {
                OffersView(
                    productsViewModel = productosViewModel,
                    onAddToCart = cartViewModel::add,
                    onToggleFavorite = { productosViewModel.toggleFavorite(it.id) },
                    onOpenProduct = { nestedNavController.navigate(AppRoute.ProductDetail.create(it)) },
                    onBrowseProducts = { nestedNavController.navigateToTab(AppRoute.Products.route) },
                )
            }

            composable(AppRoute.Order.route) {
                OrderView(
                    cart = cartState,
                    onLookupOrder = { nestedNavController.navigate(AppRoute.OrderLookup.route) { launchSingleTop = true } },
                    onOpenLastOrder = { nestedNavController.navigate(AppRoute.Receipt.create("latest")) { launchSingleTop = true } },
                    isSaving = placeState.isSaving,
                    saveError = placeState.error,
                    pickupSlotConflict = placeState.pickupSlotConflict,
                    updatedQuoteTotal = placeState.updatedQuoteTotal,
                    onConfirmOrder = { delivery ->
                        val snapshot = cartState
                        placeOrderViewModel.place(snapshot, delivery) { order ->
                            cartViewModel.removeOrderedItems(snapshot.items)
                            nestedNavController.navigate(AppRoute.Receipt.create(order.id)) { launchSingleTop = true }
                        }
                    },
                    onDeliveryMethodSelected = cartViewModel::refresh,
                    onManageAddresses = { nestedNavController.navigate(AppRoute.AddressBook.route) { launchSingleTop = true } },
                    cartItemCount = cartState.itemCount,
                    onOpenCart = openCart,
                    onBrowseProducts = { nestedNavController.navigateToTab(AppRoute.Products.route) }
                )
            }

            composable(AppRoute.Products.route) {
                ProductsView(
                    viewModel = productosViewModel,
                    onAddToCart = cartViewModel::add,
                    onToggleFavorite = { productosViewModel.toggleFavorite(it.id) },
                    onOpenProduct = { nestedNavController.navigate(AppRoute.ProductDetail.create(it)) },
                    onOpenBundle = { nestedNavController.navigate(AppRoute.BundleDetail.create(it)) },
                )
            }

            composable(AppRoute.User.route) {
                UserView(
                    onLogout = onLogout,
                    otherModes = otherModes,
                    onSwitchMode = onSwitchMode,
                    onOpenOrders = { nestedNavController.navigate(AppRoute.Orders.route) { launchSingleTop = true } },
                    onOpenAddresses = { nestedNavController.navigate(AppRoute.AddressBook.route) { launchSingleTop = true } },
                    onOpenNotification = { _, orderId ->
                        nestedNavController.navigate(AppRoute.Tracking.create(orderId)) { launchSingleTop = true }
                    },
                    cartItemCount = cartState.itemCount,
                    onOpenCart = openCart,
                    cartStoreId = cartState.storeId,
                    cartStoreName = cartState.storeName,
                    onCartUpdated = { cartViewModel.refresh() },
                    onBrowseProducts = { nestedNavController.navigateToTab(AppRoute.Products.route) },
                )
            }

            composable(AppRoute.AddressBook.route) {
                com.example.pikaroo.ui.user.view.AddressBookView(
                    onBack = { nestedNavController.popBackStack() }
                )
            }

            composable(AppRoute.Orders.route) {
                OrdersView(
                    onBack = { nestedNavController.popBackStack() },
                    onOpenOrder = { orderId -> nestedNavController.navigate(AppRoute.Tracking.create(orderId)) },
                    onBrowseProducts = { nestedNavController.navigateToTab(AppRoute.Products.route) },
                )
            }

            composable(AppRoute.OrderLookup.route) {
                OrderLookupView(
                    onBack = { nestedNavController.popBackStack() },
                    onFound = { id ->
                        nestedNavController.navigate(AppRoute.Receipt.create(id)) {
                            popUpTo(AppRoute.OrderLookup.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = AppRoute.Receipt.route,
                arguments = listOf(navArgument("orderId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("orderId")
                ReceiptView(
                    orderId = id?.takeUnless { it == "latest" },
                    onBack = { nestedNavController.popBackStack() },
                    onTracking = { orderId -> nestedNavController.navigate(AppRoute.Tracking.create(orderId)) }
                )
            }

            composable(
                route = AppRoute.Tracking.route,
                arguments = listOf(navArgument("orderId") { type = NavType.StringType })
            ) { entry ->
                TrackingView(
                    orderId = entry.arguments?.getString("orderId").orEmpty(),
                    onBack = { nestedNavController.popBackStack() }
                )
            }

            composable(AppRoute.Cart.route) {
                CartView(
                    cartViewModel = cartViewModel,
                    onBack = { nestedNavController.popBackStack() },
                    onCheckout = { nestedNavController.navigateToTab(AppRoute.Order.route) }
                )
            }

            composable(
                route = AppRoute.ProductDetail.route,
                arguments = listOf(navArgument("productId") { type = NavType.StringType }),
            ) { entry ->
                ProductDetailView(
                    productId = entry.arguments?.getString("productId"),
                    onBack = { nestedNavController.popBackStack() },
                    onAddProduct = { product, quantity -> cartViewModel.add(product, quantity) },
                    onAddBundle = { bundle, quantity -> cartViewModel.add(bundle, quantity) },
                )
            }

            composable(
                route = AppRoute.BundleDetail.route,
                arguments = listOf(navArgument("bundleId") { type = NavType.StringType }),
            ) { entry ->
                ProductDetailView(
                    bundleId = entry.arguments?.getString("bundleId"),
                    onBack = { nestedNavController.popBackStack() },
                    onAddProduct = { product, quantity -> cartViewModel.add(product, quantity) },
                    onAddBundle = { bundle, quantity -> cartViewModel.add(bundle, quantity) },
                )
            }
        }
    }
}

data class NavigationItem(
    val route: AppRoute,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    @StringRes val label: Int
)

internal val customerNavigationItems = listOf(
    NavigationItem(AppRoute.Home, Icons.Outlined.Home, Icons.Filled.Home, R.string.nav_home),
    NavigationItem(AppRoute.Offers, Icons.Outlined.LocalOffer, Icons.Filled.LocalOffer, R.string.nav_offers),
    NavigationItem(AppRoute.Order, Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart, R.string.nav_order),
    NavigationItem(AppRoute.Products, Icons.Outlined.Inventory2, Icons.Filled.Inventory2, R.string.nav_products),
    NavigationItem(AppRoute.User, Icons.Outlined.Person, Icons.Filled.Person, R.string.nav_user)
)

internal object BottomNavigationTestTags {
    fun item(route: AppRoute) = "bottom_navigation_${route.route.substringBefore('/')}"
}

@Composable
fun BottomNavigationBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    PickarooBottomNavigationBar(
        selectedRoute = currentRoute,
        onItemSelected = { item ->
            if (currentRoute != item.route.route) {
                navController.navigateToTab(item.route.route)
            }
        }
    )
}

@Composable
internal fun PickarooBottomNavigationBar(
    selectedRoute: String?,
    onItemSelected: (NavigationItem) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        customerNavigationItems.forEach { item ->
            val isSelected = selectedRoute == item.route.route
            NavigationBarItem(
                modifier = Modifier.testTag(BottomNavigationTestTags.item(item.route)),
                icon = {
                    // The label under the icon already names the tab.
                    Icon(imageVector = if (isSelected) item.selectedIcon else item.icon, contentDescription = null)
                },
                label = { 
                    Text(
                        text = stringResource(item.label), 
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    ) 
                },
                selected = isSelected,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary
                ),
                onClick = { onItemSelected(item) }
            )
        }
    }
}

// El carrito no es una pestaña: se saca del back stack antes de cambiar de pestaña
// para que no quede guardado y se restaure dentro de otra.
fun NavHostController.navigateToTab(route: String) {
    popBackStack(AppRoute.Cart.route, inclusive = true)
    popBackStack(AppRoute.OrderLookup.route, inclusive = true)
    popBackStack(AppRoute.Receipt.route, inclusive = true)
    popBackStack(AppRoute.Orders.route, inclusive = true)
    popBackStack(AppRoute.Tracking.route, inclusive = true)
    navigate(route) {
        popUpTo(graph.startDestinationId) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
