package com.together.newverse.ui.navigation

import com.together.newverse.ui.kit.catalogue.KitCatalogueScreen
import com.together.newverse.util.isDebugBuild
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.together.newverse.ui.screens.sell.BrandEditorScreen
import com.together.newverse.ui.screens.sell.HomeEditorScreen
import com.together.newverse.ui.screens.sell.AbrechnungScreen
import com.together.newverse.ui.screens.sell.StockScreen
import com.together.newverse.ui.screens.sell.CreateProductScreen
import com.together.newverse.ui.screens.sell.CustomerDetailScreen
import com.together.newverse.ui.screens.sell.ImportPreviewScreen
import com.together.newverse.ui.screens.sell.ImportState
import com.together.newverse.ui.screens.sell.NotificationsScreen
import com.together.newverse.ui.screens.sell.OrderDetailScreen
import com.together.newverse.ui.screens.sell.OrdersScreen
import com.together.newverse.ui.screens.sell.OverviewScreen
import com.together.newverse.ui.screens.sell.OverviewViewModel
import com.together.newverse.ui.screens.sell.PickDayScreen
import com.together.newverse.ui.screens.sell.SellerConversationDetailScreen
import com.together.newverse.ui.screens.sell.ConversationListScreen
import com.together.newverse.ui.screens.sell.SellerInboxScreen
import com.together.newverse.ui.screens.sell.SellerProfileScreen
import com.together.newverse.ui.screens.sell.SellerProfileViewModel
import org.koin.compose.viewmodel.koinViewModel
import com.together.newverse.ui.state.NotificationSettings
import com.together.newverse.ui.state.SellAppState
import com.together.newverse.ui.state.SellAction
import com.together.newverse.ui.state.SellUserAction

/**
 * Sell (Merchant) Navigation Routes Module
 *
 * Contains routes specific to the Sell/Merchant flavor:
 * - Overview
 * - Orders
 * - Products
 * - Create Product
 * - Seller Profile
 * - Pick Delivery Day
 * - Notification Settings
 *
 * This file is in sellMain source set, so it's ONLY compiled for Sell flavor.
 */
fun NavGraphBuilder.navGraph(
    navController: NavController,
    appState: SellAppState,
    onAction: (SellAction) -> Unit,
    sellAppViewModel: com.together.newverse.ui.state.SellAppViewModel,
    onNavigateToOrderDetail: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onNavigateToNotificationSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    notificationSettings: NotificationSettings = NotificationSettings(),
    onNotificationAction: (com.together.newverse.ui.state.NotificationAction) -> Unit = {},
    notificationPlatformContent: @androidx.compose.runtime.Composable (() -> Unit)? = null,
    getSelectionMode: () -> Boolean = { false },
    onSelectionModeChange: (Boolean) -> Unit = {},
    getAvailabilityMode: () -> Boolean = { false },
    onAvailabilityModeChange: (Boolean) -> Unit = {},
    onNavigateToImportPreview: () -> Unit = {},
    onNavigateBackFromImport: () -> Unit = {}
) {
    composable(NavRoutes.Sell.Overview.route) {
        val overviewViewModel: OverviewViewModel = koinViewModel()
        OverviewScreen(
            viewModel = overviewViewModel,
            sellAppViewModel = sellAppViewModel,
            isSelectionMode = getSelectionMode(),
            onSelectionModeChange = onSelectionModeChange,
            isAvailabilityMode = getAvailabilityMode(),
            onAvailabilityModeChange = onAvailabilityModeChange,
            onNavigateToImportPreview = onNavigateToImportPreview,
            onEditArticle = { articleId ->
                navController.navigate(NavRoutes.Sell.Create.createRoute(articleId))
            },
            onCreateArticle = {
                // createRoute(), not .route: the pattern's literal "{articleId}" would
                // arrive as an id, and the screen would call itself "Edit product".
                navController.navigate(NavRoutes.Sell.Create.createRoute())
            }
        )
    }

    composable(NavRoutes.Sell.ImportPreview.route) {
        // Get the ViewModel from the Overview screen's backStackEntry to share state
        val parentEntry = remember(it) {
            navController.getBackStackEntry(NavRoutes.Sell.Overview.route)
        }
        val overviewViewModel: OverviewViewModel = koinViewModel(viewModelStoreOwner = parentEntry)
        val importState = overviewViewModel.importState.collectAsState()
        val products = (importState.value as? ImportState.Preview)?.products ?: emptyList()
        val isImporting = importState.value is ImportState.Importing

        // Navigate back on success
        androidx.compose.runtime.LaunchedEffect(importState.value) {
            if (importState.value is ImportState.Success) {
                onNavigateBackFromImport()
            }
        }

        ImportPreviewScreen(
            products = products,
            isImporting = isImporting,
            onImportSelected = { selectedProducts ->
                overviewViewModel.importSelectedProducts(selectedProducts)
            },
            onCancel = {
                overviewViewModel.resetImportState()
                onNavigateBackFromImport()
            }
        )
    }

    composable(NavRoutes.Sell.Orders.route) {
        OrdersScreen(
            onOrderClick = { orderId ->
                onNavigateToOrderDetail(orderId)
            }
        )
    }

    composable(NavRoutes.Sell.Abrechnung.route) {
        AbrechnungScreen()
    }

    composable(NavRoutes.Sell.Stock.route) {
        StockScreen(sellAppViewModel = sellAppViewModel)
    }

    composable(
        route = NavRoutes.Sell.OrderDetail.route,
        arguments = listOf(
            navArgument("orderId") { type = NavType.StringType }
        )
    ) { backStackEntry ->
        val orderId = backStackEntry.arguments?.read { getStringOrNull("orderId") } ?: return@composable
        OrderDetailScreen(
            orderId = orderId,
            onNavigateBack = onNavigateBack
        )
    }

    composable(
        route = NavRoutes.Sell.Create.route,
        arguments = listOf(
            navArgument("articleId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { backStackEntry ->
        val articleId = backStackEntry.arguments?.read { getStringOrNull("articleId") }
        CreateProductScreen(
            articleId = articleId,
            onNavigateBack = onNavigateBack,
            onAction = onAction
        )
    }

    composable(NavRoutes.Sell.Profile.route) {
        val profileViewModel: SellerProfileViewModel = koinViewModel()
        val profileState = profileViewModel.profileState.collectAsState()
        val statsState = profileViewModel.statsState.collectAsState()
        val dialogState = profileViewModel.dialogState.collectAsState()
        val customerState = profileViewModel.customerState.collectAsState()
        val invitationState = profileViewModel.invitationState.collectAsState()
        val isSaving = profileViewModel.isSaving.collectAsState()
        val ordersByCycle = profileViewModel.ordersByCycle.collectAsState()
        val accessRequests = profileViewModel.accessRequests.collectAsState()
        val generatedBuyerLink = profileViewModel.generatedBuyerLink.collectAsState()
        val pricingArticles = profileViewModel.pricingArticles.collectAsState()
        val uiActions = profileViewModel.uiActions.collectAsState()
        val uiActionError = profileViewModel.uiActionError.collectAsState()

        SellerProfileScreen(
            profileState = profileState.value,
            statsState = statsState.value,
            dialogState = dialogState.value,
            pricingArticles = pricingArticles.value,
            customerState = customerState.value,
            invitationState = invitationState.value,
            isSaving = isSaving.value,
            onNotificationSettingsClick = onNavigateToNotificationSettings,
            onBrandClick = { navController.navigate(NavRoutes.Sell.Brand.route) },
            onHomeEditorClick = { navController.navigate(NavRoutes.Sell.HomeEditor.route) },
            onOpenInbox = { navController.navigate(NavRoutes.Sell.Inbox.route) },
            onOpenConversations = { navController.navigate(NavRoutes.Sell.Conversations.route) },
            onOpenKitCatalogue = if (isDebugBuild) {
                { navController.navigate(NavRoutes.KitCatalogue.route) }
            } else null,
            onLogout = onLogout,
            canChangePassword = appState.canChangePassword,
            changePasswordState = appState.changePassword,
            onShowChangePassword = { onAction(SellUserAction.ShowChangePasswordDialog) },
            onDismissChangePassword = { onAction(SellUserAction.DismissChangePasswordDialog) },
            onChangePasswordCurrent = { onAction(SellUserAction.UpdateChangePasswordCurrent(it)) },
            onChangePasswordNew = { onAction(SellUserAction.UpdateChangePasswordNew(it)) },
            onChangePasswordConfirm = { onAction(SellUserAction.UpdateChangePasswordConfirm(it)) },
            onSubmitChangePassword = { onAction(SellUserAction.SubmitChangePassword) },
            onShowPaymentInfo = { profileViewModel.showPaymentInfo() },
            onHidePaymentInfo = { profileViewModel.hidePaymentInfo() },
            onShowMarketDialog = { market -> profileViewModel.showMarketDialog(market) },
            onHideMarketDialog = { profileViewModel.hideMarketDialog() },
            onSaveMarket = { market ->
                if (dialogState.value.editingMarket != null) {
                    profileViewModel.updateMarket(market)
                } else {
                    profileViewModel.addMarket(market)
                }
            },
            onDeleteMarket = { marketId -> profileViewModel.removeMarket(marketId) },
            onSaveSellerContacts = { contacts -> profileViewModel.saveSellerContacts(contacts) },
            uiActions = uiActions.value,
            onSaveUiAction = { action -> profileViewModel.saveUiAction(action) },
            onRemoveUiAction = { actionId -> profileViewModel.deleteUiAction(actionId) },
            uiActionError = uiActionError.value,
            onSaveClosures = { closures -> profileViewModel.saveClosures(closures) },
            onSetAllowedMarkets = { buyerId, markets ->
                profileViewModel.setAllowedMarkets(buyerId, markets)
            },
            ordersByCycle = ordersByCycle.value,
            onGenerateInvitation = { minutes -> profileViewModel.generateInvitation(minutes) },
            onSendInvitationToBuyer = { buyerId -> profileViewModel.sendInvitationToBuyer(buyerId) },
            onRevokeInvitation = { invitationId -> profileViewModel.revokeInvitation(invitationId) },
            accessRequests = accessRequests.value,
            generatedBuyerLink = generatedBuyerLink.value,
            onGenerateBuyerLink = { profileViewModel.generateBuyerLink() },
            onApproveRequest = { uuid -> profileViewModel.approveRequest(uuid) },
            onBlockBuyer = { uuid -> profileViewModel.blockBuyer(uuid) },
            onBlockApprovedBuyer = { buyerId -> profileViewModel.blockBuyer(buyerId) },
            onUnblockApprovedBuyer = { buyerId -> profileViewModel.unblockBuyer(buyerId) },
            onClearGeneratedLink = { profileViewModel.clearGeneratedLink() },
            onRetry = { profileViewModel.refresh() },
            onBuyerClick = { entry ->
                navController.navigate(NavRoutes.Sell.CustomerDetail.createRoute(entry.id))
            }
        )
    }

    composable(
        route = NavRoutes.Sell.CustomerDetail.route,
        arguments = listOf(
            navArgument("buyerId") { type = NavType.StringType }
        )
    ) { backStackEntry ->
        val buyerId = backStackEntry.arguments?.read { getStringOrNull("buyerId") } ?: return@composable
        CustomerDetailScreen(
            buyerId = buyerId,
            onViewOrders = { navController.navigate(NavRoutes.Sell.Orders.route) }
        )
    }

    composable(NavRoutes.Sell.PickDay.route) {
        PickDayScreen()
    }

    // Messaging routes
    composable(NavRoutes.Sell.Conversations.route) {
        ConversationListScreen(
            onConversationClick = { conversationId ->
                navController.navigate(NavRoutes.Sell.ConversationDetail.createRoute(conversationId))
            }
        )
    }

    composable(
        route = NavRoutes.Sell.ConversationDetail.route,
        arguments = listOf(
            navArgument("conversationId") { type = NavType.StringType }
        )
    ) { backStackEntry ->
        val conversationId = backStackEntry.arguments?.read { getStringOrNull("conversationId") } ?: return@composable
        SellerConversationDetailScreen(
            conversationId = conversationId,
            onNavigateBack = onNavigateBack
        )
    }

    // What customers sent through a published message box. Its own screen rather than
    // a card on the profile: a list that grows does not belong on a form.
    composable(NavRoutes.Sell.Inbox.route) {
        SellerInboxScreen(onNavigateBack = onNavigateBack)
    }

    // The seller's brand: what the buy app is called and how it looks.
    composable(NavRoutes.KitCatalogue.route) {
        KitCatalogueScreen(onBack = { navController.popBackStack() })
    }

    composable(NavRoutes.Sell.Brand.route) {
        BrandEditorScreen()
    }

    // The buyer's home: which sections, in what order, with what words.
    composable(NavRoutes.Sell.HomeEditor.route) {
        HomeEditorScreen()
    }

    composable(NavRoutes.Sell.NotificationSettings.route) {
        NotificationsScreen(
            notificationSettings = notificationSettings,
            onAction = onNotificationAction,
            platformContent = notificationPlatformContent
        )
    }
}
