package com.together.newverse.ui.navigation

import newverse.shared.generated.resources.nav_kit_catalogue
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation routes for the Newverse app
 *
 * Organized by feature area (Common, Buy, Sell)
 */
sealed class NavRoutes(val route: String) {

    // Common routes
    data object Home : NavRoutes("home")
    data object Login : NavRoutes("login")
    data object Register : NavRoutes("register")
    data object About : NavRoutes("about")
    /** Every kit component in every state; debug builds only (`KitCatalogueScreen`). */
    data object KitCatalogue : NavRoutes("debug/kit")
    // Note: NoInternet removed - no screen implementation exists

    // Buy (Customer) routes
    sealed class Buy(route: String) : NavRoutes(route) {
        // Note: Products browsing is handled by MainScreenModern (Home route)
        data object Basket : Buy("buy/basket") {
            fun createRoute(orderId: String? = null, orderDate: String? = null): String {
                return if (orderId != null && orderDate != null) {
                    "buy/basket?orderId=$orderId&orderDate=$orderDate"
                } else {
                    "buy/basket"
                }
            }
        }
        data object Profile : Buy("buy/profile")
        data object OrderHistory : Buy("buy/order_history")
        /**
         * One order from the buyer's own history, read-only.
         *
         * Deliberately absent from [getAllRoutesUnfiltered]: that list feeds the
         * drawer, and a drawer item cannot fill `{orderId}`. The top bar resolves
         * this title directly.
         */
        data object OrderDetail : Buy("buy/order/{orderId}") {
            fun createRoute(orderId: String): String {
                return "buy/order/$orderId"
            }
        }
        data object Favorites : Buy("buy/favorites")
        data object ProductDetail : Buy("buy/product/{articleId}") {
            fun createRoute(articleId: String): String {
                return "buy/product/$articleId"
            }
        }
        data object Messages : Buy("buy/messages")
        data object ConversationDetail : Buy("buy/conversation/{conversationId}") {
            fun createRoute(conversationId: String): String {
                return "buy/conversation/$conversationId"
            }
        }
        data object BuyerContacts : Buy("buy/contacts")
        data object AddBuyerContact : Buy("buy/contacts/add")
    }

    // Sell (Merchant) routes
    sealed class Sell(route: String) : NavRoutes(route) {
        data object Overview : Sell("sell/overview")
        data object Orders : Sell("sell/orders")
        data object OrderDetail : Sell("sell/order/{orderId}") {
            fun createRoute(orderId: String): String {
                return "sell/order/$orderId"
            }
        }
        data object Create : Sell("sell/create?articleId={articleId}") {
            fun createRoute(articleId: String? = null): String {
                return if (articleId != null) "sell/create?articleId=$articleId" else "sell/create"
            }
        }
        data object Profile : Sell("sell/profile")
        data object PickDay : Sell("sell/pick_day")
        data object NotificationSettings : Sell("sell/notification_settings")
        data object ImportPreview : Sell("sell/import_preview")
        data object Conversations : Sell("sell/conversations")
        /** What customers sent through a published message box. */
        data object Inbox : Sell("sell/inbox")
        data object Brand : Sell("sell/brand")
        /** The buyer's home screen as the seller composes it (ScreenSpec). */
        data object HomeEditor : Sell("sell/home_editor")
        data object ConversationDetail : Sell("sell/conversation/{conversationId}") {
            fun createRoute(conversationId: String): String {
                return "sell/conversation/$conversationId"
            }
        }
        data object Abrechnung : Sell("sell/abrechnung")
        data object Stock : Sell("sell/stock")
        data object CustomerDetail : Sell("sell/customer/{buyerId}") {
            fun createRoute(buyerId: String): String {
                return "sell/customer/$buyerId"
            }
        }
    }

    companion object {
        // Get all routes (unfiltered - for internal use)
        private fun getAllRoutesUnfiltered(): List<NavRoutes> = listOf(
            Home,
            // Common
            Login,
            Register,
            About,
            // Buy routes
            Buy.Basket,
            Buy.Profile,
            Buy.OrderHistory,
            Buy.Favorites,
            Buy.ProductDetail,
            Buy.Messages,
            Buy.ConversationDetail,
            Buy.BuyerContacts,
            Buy.AddBuyerContact,
            // Sell routes
            Sell.Overview,
            Sell.Orders,
            Sell.Abrechnung,
            Sell.Stock,
            Sell.Create,
            Sell.Profile,
            Sell.PickDay,
            Sell.Conversations,
            Sell.ConversationDetail,
            Sell.Inbox,
            Sell.Brand,
            Sell.HomeEditor
        )

        // Get all routes for navigation drawer (filtered by build flavor)
        fun getAllRoutes(): List<NavRoutes> {
            return getAllRoutesUnfiltered()
        }

        // Get routes filtered by current build flavor
        fun getRoutesForCurrentFlavor(): List<NavRoutes> {
            val allRoutes = getAllRoutesUnfiltered()

            return when {
                com.together.newverse.shared.BuildKonfig.IS_BUY_APP -> {
                    // Buy flavor: Show Common and Customer Features only
                    allRoutes.filter { route -> route !is Sell }
                }
                com.together.newverse.shared.BuildKonfig.IS_SELL_APP -> {
                    // Sell flavor: Show Common and Seller Features only
                    allRoutes.filter { route -> route !is Buy }
                }
                else -> {
                    // Combined build (both flags false): show all routes
                    allRoutes
                }
            }
        }

        // Check if this is a combined build (both Buy and Sell features enabled)
        fun isCombinedBuild(): Boolean {
            return !com.together.newverse.shared.BuildKonfig.IS_BUY_APP &&
                   !com.together.newverse.shared.BuildKonfig.IS_SELL_APP
        }

        // Check if Buy features are available in current build
        fun hasBuyFeatures(): Boolean {
            return com.together.newverse.shared.BuildKonfig.IS_BUY_APP || isCombinedBuild()
        }

        // Check if Sell features are available in current build
        fun hasSellFeatures(): Boolean {
            return com.together.newverse.shared.BuildKonfig.IS_SELL_APP || isCombinedBuild()
        }

        // Get display name for route (returns StringResource)
        fun getDisplayNameRes(route: NavRoutes): StringResource = when (route) {
            Home -> Res.string.nav_home
            About -> Res.string.nav_about
            Login -> Res.string.nav_login
            Register -> Res.string.nav_register
            Buy.Basket -> Res.string.nav_shopping_basket
            Buy.Profile -> Res.string.nav_customer_profile
            Buy.OrderHistory -> Res.string.action_orders
            Buy.OrderDetail -> Res.string.order_detail_title
            Buy.Favorites -> Res.string.action_favorites
            Buy.ProductDetail -> Res.string.products_detail_title
            Sell.Overview -> Res.string.nav_product_overview
            Sell.Orders -> Res.string.nav_manage_orders
            Sell.OrderDetail -> Res.string.order_detail_title
            Sell.Create -> Res.string.nav_create_product
            Sell.Profile -> Res.string.nav_seller_profile
            Sell.PickDay -> Res.string.nav_pick_delivery_day
            Sell.NotificationSettings -> Res.string.nav_notification_settings
            Sell.ImportPreview -> Res.string.topbar_import_products
            Buy.Messages -> Res.string.nav_messages
            Buy.ConversationDetail -> Res.string.nav_messages
            Buy.BuyerContacts -> Res.string.contacts_title
            Buy.AddBuyerContact -> Res.string.contacts_add
            Sell.Conversations -> Res.string.nav_messages
            Sell.Inbox -> Res.string.inbox_title
            Sell.Brand -> Res.string.brand_editor_title
            Sell.HomeEditor -> Res.string.home_editor_title
            Sell.ConversationDetail -> Res.string.nav_messages
            Sell.Abrechnung -> Res.string.topbar_abrechnung
            Sell.Stock -> Res.string.topbar_stock
            Sell.CustomerDetail -> Res.string.customer_detail_title
            KitCatalogue -> Res.string.nav_kit_catalogue
        }

        // Get category for grouping in drawer (returns StringResource)
        fun getCategoryRes(route: NavRoutes): StringResource = when (route) {
            Home, About, Login, Register, KitCatalogue -> Res.string.nav_category_common
            is Buy -> Res.string.nav_category_customer
            is Sell -> Res.string.nav_category_seller
        }
    }
}
