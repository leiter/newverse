package com.together.newverse.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.ui.screens.buy.BasketScreen
import com.together.newverse.ui.screens.buy.AddBuyerContactScreen
import com.together.newverse.ui.screens.buy.BuyerContactsScreen
import com.together.newverse.ui.screens.buy.BuyerConversationDetailScreen
import com.together.newverse.ui.screens.buy.CustomerProfileScreenModern
import com.together.newverse.ui.screens.buy.FavoritesScreen
import com.together.newverse.ui.screens.buy.MessagesScreen
import com.together.newverse.ui.screens.buy.OrderDetailScreen
import com.together.newverse.ui.screens.buy.OrderHistoryScreen
import com.together.newverse.ui.screens.buy.ProductDetailScreen
import com.together.newverse.ui.state.AuthProvider
import com.together.newverse.ui.state.BuyAppState
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyNavigationAction
import com.together.newverse.ui.state.UserState

/**
 * Navigation Graph for Buy/Customer App
 *
 * Contains:
 * - Common routes (Home, Login, Register, About)
 * - Buy-specific routes (Basket, Customer Profile, Order History)
 *
 * This file is in buyMain source set, so it's ONLY compiled for Buy flavor.
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    appState: BuyAppState,
    onAction: (BuyAction) -> Unit,
    onPlatformAction: (PlatformAction) -> Unit = {},
        startDestination: String = NavRoutes.Home.route,
) {
    // Handle pending navigation events
    appState.navigation.pendingRoute?.let {
        LaunchedEffect(it) {
            navController.navigate(it.route)
            onAction(BuyNavigationAction.ClearPendingNavigation)
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Common routes (Home, Login, Register, About)
        commonNavGraph(navController, appState, onAction)

        // Buy-specific routes

        // Basket screen - uses base route with optional query parameters
        composable(
            route = NavRoutes.Buy.Basket.route + "?orderId={orderId}&orderDate={orderDate}",
            arguments = listOf(
                navArgument("orderId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("orderDate") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val orderIdArg = backStackEntry.arguments?.read { getStringOrNull("orderId") }
            val orderDateArg = backStackEntry.arguments?.read { getStringOrNull("orderDate") }

            BasketScreen(
                state = appState.basketScreen,
                currentArticles = appState.mainScreen.articles,
                onAction = { action -> onAction(action) },
                onNavigateToOrders = { navController.navigate(NavRoutes.Buy.OrderHistory.route) },
                // The detail page is where a basket row's amount gets changed. Its
                // own add/remove buttons pop back here, so the trip is a loop.
                onNavigateToProductDetail = { articleId ->
                    navController.navigate(NavRoutes.Buy.ProductDetail.createRoute(articleId))
                },
                isDemoMode = appState.isDemoMode,
                // The conservative half, for a decision about a write — see isApproved.
                isApproved = appState.isApproved,
                // BLOCKED and PENDING buyers have nothing left to request.
                canRequestAccess = appState.accessStatus == AccessStatus.NONE,
                onRequestAccess = {
                    onAction(BuyNavigationAction.TriggerScrollToAccessInProfile)
                },
                pricedAtMarketName = appState.adjustedPricingMarketName,
                eligibleMarkets = appState.eligibleMarkets,
                profileAddress = DeliveryAddress.fromProfile(appState.customerProfile.profile),
                profilePickupTime = appState.customerProfile.profile?.defaultPickUpTime.orEmpty(),
                profilePhone = appState.customerProfile.profile?.telephoneNumber.orEmpty(),
                profileName = appState.customerProfile.profile?.displayName.orEmpty(),
                orderId = orderIdArg ?: appState.basket.currentOrderId,
                orderDate = orderDateArg ?: appState.basket.currentOrderDate
            )
        }

        composable(NavRoutes.Buy.Profile.route) {
            // Determine auth status from user state and profile
            val userState = appState.user
            val profile = appState.customerProfile.profile

            // Resolved from the auth session by the ViewModel. It cannot be
            // guessed from the email address: Apple issues private relay
            // addresses, and a Google account need not be a gmail.com one.
            val authProvider = if (profile?.anonymous == true) {
                AuthProvider.ANONYMOUS
            } else {
                appState.authProvider
            }

            // From the auth session. BuyerProfile.anonymous is not usable here - it
            // is never set to true anywhere - and an anonymous user is in
            // UserState.LoggedIn like any other, so neither identifies a guest.
            // isAnonymousUser defaults to false, so a real account holder is never
            // shown the guest branch and its account-wiping button while it loads.
            val isAnonymous = appState.isAnonymousUser || userState !is UserState.LoggedIn

            val userEmail = when (userState) {
                is UserState.LoggedIn -> userState.email.ifEmpty { null }
                else -> null
            }

            CustomerProfileScreenModern(
                state = appState.customerProfile,
                onAction = onAction,
                onNavigateToAbout = { navController.navigate(NavRoutes.About.route) },
                onNavigateToOrders = { navController.navigate(NavRoutes.Buy.OrderHistory.route) },
                onNavigateToFavorites = { navController.navigate(NavRoutes.Buy.Favorites.route) },
                isAnonymous = isAnonymous,
                authProvider = authProvider,
                authProviders = appState.linkedProviders,
                userEmail = userEmail,
                connectedSellerId = appState.connectedSellerId,
                connectedSellerDisplayName = appState.connectedSellerDisplayName,
                isDemoMode = appState.isDemoMode,
                accessRequestDraft = appState.accessRequestDraft,
                accessStatus = appState.accessStatus,
                sellerContacts = appState.sellerContacts.sellerContacts.filter { it.isUsable },
                onOpenInAppMessage = appState.sellerConversationRoute()?.let { route ->
                    { navController.navigate(route) }
                },
                buyerId = appState.customerProfile.profile?.id ?: "",
                orderReminder = appState.orderReminder,
                reminderSchedule = appState.reminderSchedule,
                onRequestNotificationPermission = {
                    onPlatformAction(PlatformAction.RequestNotificationPermission)
                },
                notificationsBlocked = appState.notificationsBlocked,
                isRequestingAccess = appState.isRequestingAccess,
                pendingInvitations = appState.pendingInvitations,
                showConnectionConfirmDialog = appState.showConnectionConfirmDialog,
                onScanQrCode = { onPlatformAction(PlatformAction.ScanQrCode) },
                eligibleMarkets = appState.eligibleMarkets,
                chosenMarket = appState.chosenDefaultMarket,
                triggerScrollToAccess = appState.triggerScrollToAccessInProfile
            )
        }

        composable(NavRoutes.Buy.OrderHistory.route) {
            OrderHistoryScreen(
                orderHistoryState = appState.orderHistory,
                showMergeDialog = appState.showHistoryMergeDialog,
                tappedOrder = appState.tappedHistoryOrder,
                draftOverwriteOrder = appState.draftOverwriteOrder,
                isApproved = appState.isApproved,
                onAction = onAction,
                onNavigateToBasket = {
                    navController.navigate(NavRoutes.Buy.Basket.route) {
                        popUpTo(NavRoutes.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigateToOrderDetail = { id ->
                    navController.navigate(NavRoutes.Buy.OrderDetail.createRoute(id))
                },
                onRetry = { onAction(com.together.newverse.ui.state.BuyProfileAction.LoadOrderHistory) }
            )
        }

        // One order of the buyer's own, read. Reached by tapping a history row.
        composable(
            route = NavRoutes.Buy.OrderDetail.route,
            arguments = listOf(
                navArgument("orderId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val orderIdArg = backStackEntry.arguments?.read { getString("orderId") } ?: ""
            OrderDetailScreen(
                orderId = orderIdArg,
                orderHistoryState = appState.orderHistory,
                draftOverwriteOrder = appState.draftOverwriteOrder,
                isApproved = appState.isApproved,
                onAction = onAction,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.Buy.Favorites.route) {
            FavoritesScreen(
                state = appState.mainScreenState,
                onAction = onAction,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Messages screen
        composable(NavRoutes.Buy.Messages.route) {
            val myUserId = when (val user = appState.user) {
                is UserState.LoggedIn -> user.id
                else -> ""
            }
            MessagesScreen(
                state = appState.messaging,
                myUserId = myUserId,
                onConversationClick = { conversationId ->
                    navController.navigate(NavRoutes.Buy.ConversationDetail.createRoute(conversationId))
                },
                onContactsClick = {
                    navController.navigate(NavRoutes.Buy.BuyerContacts.route)
                }
            )
        }

        // Conversation detail screen
        composable(
            route = NavRoutes.Buy.ConversationDetail.route,
            arguments = listOf(
                navArgument("conversationId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val conversationId = backStackEntry.arguments?.read { getString("conversationId") } ?: ""
            BuyerConversationDetailScreen(
                conversationId = conversationId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Buyer contacts screens
        composable(NavRoutes.Buy.BuyerContacts.route) {
            BuyerContactsScreen(
                onNavigateBack = { navController.popBackStack() },
                onAddContact = { navController.navigate(NavRoutes.Buy.AddBuyerContact.route) },
                onStartConversation = { contactUserId ->
                    // Create conversation ID deterministically and navigate
                    val myId = (appState.user as? UserState.LoggedIn)?.id ?: ""
                    val convId = com.together.newverse.domain.model.Conversation.createId(myId, contactUserId)
                    navController.navigate(NavRoutes.Buy.ConversationDetail.createRoute(convId))
                }
            )
        }

        composable(NavRoutes.Buy.AddBuyerContact.route) {
            AddBuyerContactScreen(
                onNavigateBack = { navController.popBackStack() },
                onPlatformAction = onPlatformAction
            )
        }

        // Product Detail screen
        composable(
            route = NavRoutes.Buy.ProductDetail.route,
            arguments = listOf(
                navArgument("articleId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val articleId = backStackEntry.arguments?.read { getString("articleId") } ?: ""
            val article = appState.mainScreen.articles.find { it.id == articleId }

            ProductDetailScreen(
                article = article,
                priceOf = appState.mainScreenState::priceOf,
                basketItems = appState.mainScreen.basketItems,
                favouriteArticles = appState.mainScreen.favouriteArticles,
                onAddToCart = { art, qty ->
                    // Use the same logic as HeroProductCard for adding to cart
                    onAction(com.together.newverse.ui.state.BuyMainScreenAction.SelectArticle(art))
                    onAction(com.together.newverse.ui.state.BuyMainScreenAction.UpdateQuantity(qty))
                    onAction(com.together.newverse.ui.state.BuyMainScreenAction.AddToCart)
                    navController.popBackStack()
                },
                onRemoveFromCart = { productId ->
                    // Find the article and remove it
                    val art = appState.mainScreen.articles.find { it.id == productId }
                    if (art != null) {
                        onAction(com.together.newverse.ui.state.BuyMainScreenAction.SelectArticle(art))
                        onAction(com.together.newverse.ui.state.BuyMainScreenAction.RemoveFromBasket)
                    }
                    navController.popBackStack()
                },
                onToggleFavourite = { id ->
                    onAction(com.together.newverse.ui.state.BuyMainScreenAction.ToggleFavourite(id))
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
