package com.example.pikaroo.common.di

import com.example.pikaroo.ui.shop.network.ShopOrdersApi
import com.example.pikaroo.ui.shop.network.MockShopOrdersService
import com.example.pikaroo.ui.shop.data.ShopOrdersRepository
import com.example.pikaroo.ui.shop.data.ApiShopOrdersRepository
import com.example.pikaroo.ui.shop.data.GraphQlShopOrdersRepository
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.data.MockShopRepository
import com.example.pikaroo.ui.shop.data.RemoteShopRepository
import com.example.pikaroo.BuildConfig
import com.example.pikaroo.common.mock.MockPickarooApi
import com.example.pikaroo.common.network.PickarooApolloClient
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.common.preferences.BiometricCredentialStore
import com.example.pikaroo.common.notifications.OrderNotificationReadStore
import com.example.pikaroo.ui.auth.data.SessionRepository
import com.example.pikaroo.ui.auth.data.AuthorizedCalls
import com.example.pikaroo.ui.auth.data.BiometricSignInCoordinator
import com.example.pikaroo.ui.auth.network.AuthApi
import com.example.pikaroo.ui.auth.network.MockAuthService
import com.example.pikaroo.ui.auth.network.MockAuthenticator
import com.example.pikaroo.ui.auth.network.RemoteAuthApi
import com.example.pikaroo.ui.driver.data.ApiDriverRepository
import com.example.pikaroo.ui.driver.data.DriverRepository
import com.example.pikaroo.ui.driver.data.GraphQlDriverRepository
import com.example.pikaroo.ui.driver.location.DriverLocationPreferences
import com.example.pikaroo.ui.driver.location.DriverTracking
import com.example.pikaroo.ui.driver.network.DriverApi
import com.example.pikaroo.ui.driver.network.MockDriverService
import com.example.pikaroo.ui.orders.data.ApiOrdersRepository
import com.example.pikaroo.ui.orders.data.OrdersRepository
import com.example.pikaroo.ui.orders.data.GraphQlOrdersRepository
import com.example.pikaroo.ui.orders.data.ApiOrderNotificationRepository
import com.example.pikaroo.ui.orders.data.MockOrderNotificationRepository
import com.example.pikaroo.ui.orders.data.OrderNotificationRepository
import com.example.pikaroo.ui.orders.network.MockOrdersService
import com.example.pikaroo.ui.orders.network.OrdersApi
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.data.RemoteProductsRepository
import com.example.pikaroo.ui.products.data.ProductFavoritesRepository
import com.example.pikaroo.ui.cart.data.CartCheckoutRepository
import com.example.pikaroo.ui.cart.data.GraphQlCartCheckoutRepository
import com.example.pikaroo.ui.user.data.UserRepository
import com.example.pikaroo.ui.user.data.ApiUserRepository
import com.example.pikaroo.ui.user.data.SavedAddressRepository
import com.example.pikaroo.ui.user.data.GraphQlSavedAddressRepository
import com.example.pikaroo.ui.user.data.ShoppingListRepository
import com.example.pikaroo.ui.user.data.GraphQlShoppingListRepository

/**
 * Único lugar donde se crean los repositorios. Las features usan fixtures en QA y
 * adaptadores Pickaroo GraphQL en Release; el esquema es el contrato compartido.
 */
class AppContainer(
    private val useMockApi: Boolean = BuildConfig.USE_MOCK_API,
    private val sessionStore: StringStore,
    mockApiFactory: () -> MockPickarooApi,
    val biometricCredentialStore: BiometricCredentialStore? = null,
    private val secureSessionRepository: SessionRepository? = null,
    private val useRemoteAuth: Boolean = BuildConfig.USE_REMOTE_AUTH
) {

    val sessionRepository: SessionRepository by lazy {
        secureSessionRepository ?: SessionRepository(sessionStore)
    }

    val productFavoritesRepository: ProductFavoritesRepository by lazy {
        ProductFavoritesRepository(sessionRepository, sessionStore)
    }

    val orderNotificationReadStore: OrderNotificationReadStore by lazy {
        OrderNotificationReadStore(sessionStore)
    }

    val apolloClient by lazy { PickarooApolloClient(sessionRepository).create() }

    val mockApi: MockPickarooApi by lazy(mockApiFactory)

    val authorizedCalls: AuthorizedCalls by lazy { AuthorizedCalls(sessionRepository, authApi) }

    val biometricSignInCoordinator: BiometricSignInCoordinator? by lazy {
        biometricCredentialStore?.let { BiometricSignInCoordinator(authApi, sessionRepository, it) }
    }

    val ordersApi: OrdersApi by lazy {
        check(useMockApi) { "Production orders use the Pickaroo GraphQL repository" }
        MockOrdersService(mockApi, MockAuthenticator { System.currentTimeMillis() / 1000 })
    }

    val driverApi: DriverApi by lazy {
        check(useMockApi) { "Production delivery uses the Pickaroo GraphQL repository" }
        MockDriverService(mockApi, MockAuthenticator { System.currentTimeMillis() / 1000 })
    }

    val shopOrdersApi: ShopOrdersApi by lazy {
        check(useMockApi) { "Production shop orders use the Pickaroo GraphQL repository" }
        MockShopOrdersService(mockApi, MockAuthenticator { System.currentTimeMillis() / 1000 })
    }

    val shopOrdersRepository: ShopOrdersRepository by lazy {
        if (useMockApi) ApiShopOrdersRepository(shopOrdersApi, authorizedCalls)
        else GraphQlShopOrdersRepository(apolloClient, authorizedCalls)
    }

    val driverTracking: DriverTracking by lazy { DriverTracking() }

    val driverLocationPreferences: DriverLocationPreferences by lazy { DriverLocationPreferences(sessionStore) }

    val driverRepository: DriverRepository by lazy {
        if (useMockApi) ApiDriverRepository(driverApi, authorizedCalls)
        else GraphQlDriverRepository(apolloClient, authorizedCalls)
    }

    val userRepository: UserRepository by lazy { ApiUserRepository(authApi, authorizedCalls) }

    val savedAddressRepository: SavedAddressRepository by lazy {
        GraphQlSavedAddressRepository(apolloClient, authorizedCalls, sessionRepository)
    }

    val shoppingListRepository: ShoppingListRepository by lazy {
        GraphQlShoppingListRepository(apolloClient, authorizedCalls, sessionRepository)
    }

    val ordersRepository: OrdersRepository by lazy {
        if (useMockApi) ApiOrdersRepository(ordersApi, authorizedCalls)
        else GraphQlOrdersRepository(apolloClient, authorizedCalls)
    }

    val orderNotificationRepository: OrderNotificationRepository by lazy {
        if (useMockApi) MockOrderNotificationRepository(ordersRepository)
        else ApiOrderNotificationRepository(apolloClient, authorizedCalls, sessionRepository)
    }

    val authApi: AuthApi by lazy {
        if (useRemoteAuth) {
            // Customer identity and sessions are shared between Android and web.
            RemoteAuthApi(apolloClient)
        } else {
            MockAuthService(mockApi)
        }
    }

    val productsRepository: ProductsRepository by lazy {
        RemoteProductsRepository(apolloClient)
    }

    val shopRepository: ShopRepository by lazy {
        if (useMockApi) MockShopRepository(mockApi, sessionStore)
        else RemoteShopRepository(apolloClient, sessionStore)
    }

    val cartCheckoutRepository: CartCheckoutRepository? by lazy {
        if (useMockApi) null else GraphQlCartCheckoutRepository(apolloClient, authorizedCalls)
    }

    val shopperCartRepository: com.example.pikaroo.ui.cart.data.ShopperCartRepository? by lazy {
        cartCheckoutRepository as? com.example.pikaroo.ui.cart.data.ShopperCartRepository
    }
}
