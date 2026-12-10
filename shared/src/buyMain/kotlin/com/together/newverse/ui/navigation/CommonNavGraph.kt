package com.together.newverse.ui.navigation

import com.together.newverse.util.isDebugBuild
import com.together.newverse.ui.kit.catalogue.KitCatalogueScreen
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.together.newverse.ui.mainscreen.MainScreenModern
import com.together.newverse.ui.screens.common.*
import com.together.newverse.ui.state.AuthMode
import com.together.newverse.ui.state.BuyAppState
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyUiAction
import com.together.newverse.ui.state.BuyUserAction

/**
 * Common Navigation Routes Module
 *
 * Contains routes that are shared across all flavors:
 * - Home (MainScreenModern)
 * - Login
 * - Register
 * - About
 */
fun NavGraphBuilder.commonNavGraph(
    navController: NavHostController,
    appState: BuyAppState,
    onAction: (BuyAction) -> Unit
) {
    // Home/Main Screen
    composable(NavRoutes.Home.route) {
        MainScreenModern(
            // mainScreenState, not mainScreen: it carries the active market's
            // conditions, so the shelf quotes the price the basket will charge.
            state = appState.mainScreenState,
            onAction = onAction,
            onNavigateToProductDetail = { articleId ->
                navController.navigate(NavRoutes.Buy.ProductDetail.createRoute(articleId))
            }
        )
    }

    // Common Screens
    composable(NavRoutes.About.route) {
        AboutScreenModern(
            onBackClick = { navController.popBackStack() },
            // The directory: every buyer, demo included, sees all of it.
            contacts = appState.sellerContacts,
            // Resolved here rather than inside the screen: About is common code and
            // has no buy navigation to reach for. Null while there is no thread to
            // address -- a guest, or the seller config still loading -- and the row
            // is then left out rather than drawn dead.
            onOpenInAppMessage = appState.sellerConversationRoute()?.let { route ->
                { navController.navigate(route) }
            },
            onOpenKitCatalogue = if (isDebugBuild) {
                { navController.navigate(NavRoutes.KitCatalogue.route) }
            } else null
        )
    }

    composable(NavRoutes.KitCatalogue.route) {
        KitCatalogueScreen(onBack = { navController.popBackStack() })
    }

    composable(NavRoutes.Login.route) {
        LoginScreen(
            authState = appState.auth,
            onLogin = { email, pw -> onAction(BuyUserAction.Login(email, pw)) },
            onLoginWithGoogle = { onAction(BuyUserAction.LoginWithGoogle) },
            onLoginWithTwitter = { onAction(BuyUserAction.LoginWithTwitter) },
            onLoginWithApple = { onAction(BuyUserAction.LoginWithApple) },
            onContinueAsGuest = { onAction(BuyUserAction.ContinueAsGuest) },
            onNavigateToRegister = { onAction(BuyUiAction.SetAuthMode(AuthMode.REGISTER)) },
            onRequestPasswordReset = { email -> onAction(BuyUserAction.RequestPasswordReset(email)) },
            onShowPasswordResetDialog = { onAction(BuyUiAction.ShowPasswordResetDialog) },
            onHidePasswordResetDialog = { onAction(BuyUiAction.HidePasswordResetDialog) }
        )
    }

    composable(NavRoutes.Register.route) {
        RegisterScreen(
            authState = appState.auth,
            onRegister = { email, pw, name -> onAction(BuyUserAction.Register(email, pw, name)) },
            onNavigateToLogin = { onAction(BuyUiAction.SetAuthMode(AuthMode.LOGIN)) }
        )
    }
}
