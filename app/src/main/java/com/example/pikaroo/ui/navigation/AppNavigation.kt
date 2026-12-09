package com.example.pikaroo.ui.navigation

import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.pikaroo.appContainer
import com.example.pikaroo.common.notifications.CustomerOrderNotificationScheduler
import com.example.pikaroo.ui.auth.model.Permission
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.view.LoginView
import com.example.pikaroo.ui.auth.view.PasswordRecoveryView
import com.example.pikaroo.ui.auth.data.PasswordRecoveryLink
import com.example.pikaroo.ui.auth.data.EmailVerificationLink
import com.example.pikaroo.ui.auth.view.VerifyEmailView
import com.example.pikaroo.ui.auth.viewmodel.LogoutViewModel
import com.example.pikaroo.ui.driver.view.DriverHomeView
import com.example.pikaroo.ui.onboarding.data.OnboardingPreferences
import com.example.pikaroo.ui.onboarding.view.OnboardingView
import com.example.pikaroo.ui.shop.view.ShopHomeView
import com.example.pikaroo.ui.shop.view.ShopSelectionView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppNavigation(
    initialOrderId: String? = null,
    notificationRequestId: Long = 0L,
    recoveryLink: PasswordRecoveryLink? = null,
    recoveryRequestId: Long = 0L,
    onRecoveryLinkHandled: () -> Unit = {},
    verificationLink: EmailVerificationLink? = null,
    verificationRequestId: Long = 0L,
    onVerificationLinkHandled: () -> Unit = {},
) {
    val rootNavController = rememberNavController()
    val context = LocalContext.current
    val container = remember { context.appContainer() }
    val session = container.sessionRepository

    val startDestination = remember(recoveryRequestId, verificationRequestId) {
        when {
            verificationRequestId > 0L && verificationLink != null -> AppRoute.VerifyEmail.route
            recoveryRequestId > 0L && recoveryLink != null -> AppRoute.PasswordRecovery.route
            container.biometricCredentialStore?.isEnabled() == true -> AppRoute.Login.route
            initialOrderId != null && RoleMode.CUSTOMER in session.availableModes() -> AppRoute.Tabs.route
            session.isLoggedIn() && session.activeMode() != null -> homeRouteFor(session.activeMode())
            OnboardingPreferences(context).hasCompletedOnboarding() -> AppRoute.Catalog.route
            else -> "onboarding"
        }
    }

    // Lleva al usuario al inicio de su modo activo; sin modo válido no hay sesión utilizable.
    fun goHome(leaving: String) {
        val target = homeRouteFor(session.activeMode())
        if (target == leaving || target == AppRoute.Login.route) session.clear()
        val destination = if (target == leaving) AppRoute.Login.route else target
        rootNavController.navigate(destination) {
            popUpTo(leaving) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun switchMode(leaving: String, mode: RoleMode) {
        session.setActiveMode(mode)
        goHome(leaving)
    }

    fun otherModes(current: RoleMode) = session.availableModes().filter { it != current }

    fun openNotificationOrHome(leaving: String) {
        if (initialOrderId != null && RoleMode.CUSTOMER in session.availableModes()) {
            session.setActiveMode(RoleMode.CUSTOMER)
            rootNavController.navigate(AppRoute.Tabs.route) {
                popUpTo(leaving) { inclusive = true }
                launchSingleTop = true
            }
        } else goHome(leaving)
    }

    // Si la sesión ya no se puede renovar, todo vuelve al login.
    LaunchedEffect(Unit) {
        container.authorizedCalls.sessionExpired.collect {
            withContext(Dispatchers.Main.immediate) {
                rootNavController.navigate(AppRoute.Login.route) {
                    popUpTo(rootNavController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(
        navController = rootNavController,
        startDestination = startDestination,
        enterTransition = { fadeIn(tween(200)) },
        exitTransition = { fadeOut(tween(200)) },
    ) {
        composable("onboarding") {
            OnboardingView(
                onFinishOnboarding = {
                    rootNavController.navigate(AppRoute.ShopSelection.route) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AppRoute.ShopSelection.route) {
            ShopSelectionView(
                onBack = { rootNavController.popBackStack() },
                onContinue = {
                    rootNavController.navigate(AppRoute.Catalog.route) {
                        popUpTo("onboarding") { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(AppRoute.Login.route) {
            LoginView(
                onLoginSuccess = { openNotificationOrHome(AppRoute.Login.route) },
                onForgotPassword = { rootNavController.navigate(AppRoute.PasswordRecovery.route) { launchSingleTop = true } },
                onBrowseCatalog = {
                    rootNavController.navigate(AppRoute.Catalog.route) {
                        popUpTo(AppRoute.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AppRoute.PasswordRecovery.route) {
            PasswordRecoveryView(
                initialLink = recoveryLink,
                linkRequestId = recoveryRequestId,
                onLinkHandled = onRecoveryLinkHandled,
                onBackToLogin = {
                    if (!rootNavController.popBackStack()) {
                        rootNavController.navigate(AppRoute.Login.route) { launchSingleTop = true }
                    }
                },
            )
        }

        composable(AppRoute.VerifyEmail.route) {
            VerifyEmailView(
                link = verificationLink,
                linkRequestId = verificationRequestId,
                onLinkHandled = onVerificationLinkHandled,
                hasSession = session.isLoggedIn() && session.activeMode() != null,
                onGoToLogin = {
                    rootNavController.navigate(verifyEmailExitRoute(session.isLoggedIn(), session.activeMode())) {
                        popUpTo(AppRoute.VerifyEmail.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(AppRoute.Catalog.route) {
            GuestCatalogView(onRequireLogin = {
                rootNavController.navigate(AppRoute.Login.route) { launchSingleTop = true }
            })
        }

        composable(AppRoute.Tabs.route) {
            val logoutViewModel: LogoutViewModel = viewModel()
            RequireRoleMode(session, RoleMode.CUSTOMER, onDenied = { goHome(AppRoute.Tabs.route) }) {
                Box(Modifier.fillMaxSize().testTag(NavTestTags.CUSTOMER_HOME)) {
                    TabsScaffold(
                        initialOrderId = initialOrderId,
                        notificationRequestId = notificationRequestId,
                        onLogout = {
                            CustomerOrderNotificationScheduler.cancel(context)
                            logoutViewModel.logout {
                                rootNavController.navigate(AppRoute.Login.route) {
                                    popUpTo(AppRoute.Tabs.route) { inclusive = true }
                                }
                            }
                        },
                        otherModes = otherModes(RoleMode.CUSTOMER),
                        onSwitchMode = { switchMode(AppRoute.Tabs.route, it) }
                    )
                }
            }
        }

        composable(AppRoute.ShopHome.route) {
            val logoutViewModel: LogoutViewModel = viewModel()
            RequirePermission(session, Permission.SHOP_ORDERS_READ, onDenied = { goHome(AppRoute.ShopHome.route) }) {
                Box(Modifier.fillMaxSize().testTag(NavTestTags.SHOP_HOME)) {
                    ShopHomeView(
                        displayName = session.session()?.user?.name.orEmpty(),
                        otherModes = otherModes(RoleMode.SHOP),
                        onSwitchMode = { switchMode(AppRoute.ShopHome.route, it) },
                        onLogout = {
                            CustomerOrderNotificationScheduler.cancel(context)
                            logoutViewModel.logout {
                                rootNavController.navigate(AppRoute.Login.route) {
                                    popUpTo(AppRoute.ShopHome.route) { inclusive = true }
                                }
                            }
                        }
                    )
                }
            }
        }

        composable(AppRoute.DriverHome.route) {
            val logoutViewModel: LogoutViewModel = viewModel()
            RequirePermission(session, Permission.DELIVERY_READ_AVAILABLE, onDenied = { goHome(AppRoute.DriverHome.route) }) {
                Box(Modifier.fillMaxSize().testTag(NavTestTags.DRIVER_HOME)) {
                    DriverHomeView(
                        displayName = session.session()?.user?.name.orEmpty(),
                        otherModes = otherModes(RoleMode.DRIVER),
                        onSwitchMode = { switchMode(AppRoute.DriverHome.route, it) },
                        onLogout = {
                            CustomerOrderNotificationScheduler.cancel(context)
                            logoutViewModel.logout {
                                rootNavController.navigate(AppRoute.Login.route) {
                                    popUpTo(AppRoute.DriverHome.route) { inclusive = true }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(verificationRequestId, verificationLink) {
        if (verificationRequestId > 0L && verificationLink != null) {
            rootNavController.navigate(AppRoute.VerifyEmail.route) { launchSingleTop = true }
        }
    }
    LaunchedEffect(recoveryRequestId, recoveryLink) {
        if (recoveryRequestId > 0L && recoveryLink != null) {
            rootNavController.navigate(AppRoute.PasswordRecovery.route) { launchSingleTop = true }
        }
    }
}
