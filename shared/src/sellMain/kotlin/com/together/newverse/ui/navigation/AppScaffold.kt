package com.together.newverse.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.ProvideWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.ui.components.AppDialog
import com.together.newverse.ui.components.SellerBottomNavigationBar
import com.together.newverse.ui.components.SellerNavigationRail
import androidx.savedstate.read
import com.together.newverse.ui.components.SellerTopBar
import com.together.newverse.ui.state.SearchScope
import com.together.newverse.ui.screens.SplashScreen
import com.together.newverse.ui.state.NotificationAction
import com.together.newverse.ui.state.NotificationSettings
import com.together.newverse.ui.state.SellAppViewModel
import com.together.newverse.ui.state.SnackbarDuration
import com.together.newverse.ui.state.SellUiAction
import com.together.newverse.ui.state.SellUserAction
import com.together.newverse.ui.state.core.AsyncState
import com.together.newverse.ui.screens.sell.OrdersViewModel
import com.together.newverse.ui.screens.sell.StockViewModel
import com.together.newverse.domain.model.OrderStatus
import kotlin.time.Clock
import com.together.newverse.util.DocumentPickerResult
import com.together.newverse.util.LocalDocumentPicker
import com.together.newverse.util.keyboardPadding
import com.together.newverse.ui.modifier.clearFocusOnTap
import com.together.newverse.ui.theme.SystemNavigationBarScrim
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/**
 * App Scaffold for Sell/Merchant flavor
 * Uses SellAppViewModel and SellAppState
 *
 * This file is in sellMain source set, so it's ONLY compiled for Sell flavor.
 */

@Composable
fun AppScaffold(
    onPlatformAction: (PlatformAction) -> Unit = {},
    notificationPlatformContent: @Composable (() -> Unit)? = null
) {
    ProvideWindowWidthClass {
        AppScaffoldContent(onPlatformAction, notificationPlatformContent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppScaffoldContent(
    onPlatformAction: (PlatformAction) -> Unit,
    notificationPlatformContent: @Composable (() -> Unit)?
) {
    // Get the Sell-specific ViewModel
    val viewModel = koinViewModel<SellAppViewModel>()
    val state by viewModel.state.collectAsState()


    // Get orders ViewModel for pending orders count
    val ordersViewModel = koinViewModel<OrdersViewModel>()
    val ordersState by ordersViewModel.ordersState.collectAsState()

    // The refill badge: how many watched articles want attention. Read here so the
    // seller sees it without opening the stock screen, which is the whole point.
    val stockViewModel = koinViewModel<StockViewModel>()
    val stockState by stockViewModel.state.collectAsState()
    val refillCount = stockState.refillNeeds.size

    // Calculate pending orders count from orders state
    val pendingOrdersCount = when (val orders = ordersState) {
        is AsyncState.Success -> {
            val nowMs = Clock.System.now().toEpochMilliseconds()
            orders.data.count { order ->
                order.origin.isReal &&
                (order.status == OrderStatus.PLACED || order.status == OrderStatus.LOCKED) &&
                order.pickUpDate > nowMs
            }
        }
        else -> 0
    }

    // Snackbar host state
    val snackbarHostState = remember { SnackbarHostState() }

    // Notification settings. The refill switch is the one that does something: it is
    // stored where the background worker can read it and arms or cancels the
    // reminder (StockReminderStorage / StockReminderScheduler). The others are still
    // UI-only, kept in composition, and say nothing about what the app will send.
    var notificationSettings by remember { mutableStateOf(NotificationSettings()) }
    LaunchedEffect(stockState.reminderEnabled) {
        notificationSettings = notificationSettings.copy(lowStockNotifications = stockState.reminderEnabled)
    }

    // Handle notification actions
    val onNotificationAction: (NotificationAction) -> Unit = { action ->
        if (action is NotificationAction.ToggleLowStock) {
            stockViewModel.setReminderEnabled(action.enabled)
        }
        notificationSettings = when (action) {
            is NotificationAction.ToggleNewOrders -> notificationSettings.copy(newOrderNotifications = action.enabled)
            is NotificationAction.ToggleOrderUpdates -> notificationSettings.copy(orderUpdateNotifications = action.enabled)
            is NotificationAction.ToggleLowStock -> notificationSettings.copy(lowStockNotifications = action.enabled)
            is NotificationAction.ToggleMarketing -> notificationSettings.copy(marketingNotifications = action.enabled)
            is NotificationAction.ToggleEmail -> notificationSettings.copy(emailNotifications = action.enabled)
            is NotificationAction.TogglePush -> notificationSettings.copy(pushNotifications = action.enabled)
            else -> notificationSettings
        }
    }

    // Observe Google Sign-In trigger
    LaunchedEffect(state.triggerGoogleSignIn) {
        if (state.triggerGoogleSignIn) {
            onPlatformAction(PlatformAction.GoogleSignIn)
            viewModel.resetGoogleSignInTrigger()
        }
    }

    // Observe Google Sign-Out trigger
    LaunchedEffect(state.triggerGoogleSignOut) {
        if (state.triggerGoogleSignOut) {
            onPlatformAction(PlatformAction.GoogleSignOut)
            viewModel.resetGoogleSignOutTrigger()
        }
    }

    // Observe Twitter Sign-In trigger
    LaunchedEffect(state.triggerTwitterSignIn) {
        if (state.triggerTwitterSignIn) {
            onPlatformAction(PlatformAction.TwitterSignIn)
            viewModel.resetTwitterSignInTrigger()
        }
    }

    // Observe snackbar state changes from ViewModel
    LaunchedEffect(state.ui.snackbar) {
        state.ui.snackbar?.let { snackbar ->
            snackbarHostState.showSnackbar(
                message = snackbar.message,
                actionLabel = snackbar.actionLabel,
                duration = when (snackbar.duration) {
                    SnackbarDuration.SHORT -> androidx.compose.material3.SnackbarDuration.Short
                    SnackbarDuration.LONG -> androidx.compose.material3.SnackbarDuration.Long
                    SnackbarDuration.INDEFINITE -> androidx.compose.material3.SnackbarDuration.Indefinite
                }
            )
            viewModel.dispatch(SellUiAction.HideSnackbar)
        }
    }

    // Check if app is still initializing
    // Only while startup actually runs — no minimum hold; see the buy scaffold.
    if (state.meta.isInitializing) {
        SplashScreen(
            initializationStep = state.meta.initializationStep
        )
        return
    }

    // Check if login is required (seller flavor without authentication)
    if (state.requiresLogin) {
        com.together.newverse.ui.screens.common.ForcedLoginScreen(
            authState = state.auth,
            onLogin = { email, pw -> viewModel.dispatch(SellUserAction.Login(email, pw)) },
            onLoginWithGoogle = { viewModel.dispatch(SellUserAction.LoginWithGoogle) },
            onRequestPasswordReset = { email -> viewModel.dispatch(SellUserAction.RequestPasswordReset(email)) },
            onShowPasswordResetDialog = { viewModel.dispatch(SellUiAction.ShowPasswordResetDialog) },
            onHidePasswordResetDialog = { viewModel.dispatch(SellUiAction.HidePasswordResetDialog) }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NavRoutes.Sell.Overview.route

    // Product search. It lives in SellAppViewModel because the field is in the top
    // bar here while the list it filters is a nav destination, and this is the one
    // view model both of them already share.
    //
    // One state per searchable list (see SearchScope), so the bar reads whichever
    // belongs to the screen the seller is on -- and the Lager's query is not the
    // Sortiment's. Off those two routes there is nothing to search: the bar is handed
    // a collapsed state, and CATALOGUE is only named to have something to read.
    val searchScope = when (currentRoute) {
        NavRoutes.Sell.Overview.route -> SearchScope.CATALOGUE
        NavRoutes.Sell.Stock.route -> SearchScope.STOCK
        else -> null
    }
    val search by viewModel.search(searchScope ?: SearchScope.CATALOGUE).collectAsState()
    val isSearchExpanded = searchScope != null && search.expanded

    // Create and edit are one route with an optional articleId, so the argument is the
    // only thing that says which of the two the seller is looking at.
    val isEditingArticle = currentRoute == NavRoutes.Sell.Create.route &&
        navBackStackEntry?.arguments?.read { getStringOrNull("articleId") } != null

    // Selection mode states for product management
    var isSelectionMode by remember { mutableStateOf(false) }
    var isAvailabilityMode by remember { mutableStateOf(false) }

    // Document picker for import
    val documentPicker = LocalDocumentPicker.current
    val coroutineScope = rememberCoroutineScope()

    // On Expanded windows (tablet landscape) the tabs render as a side rail instead
    val useNavRail = LocalWindowWidthClass.current == WindowWidthClass.Expanded

    val onNavigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            // Pop up to the start destination to avoid building up a large stack
            popUpTo(NavRoutes.Sell.Overview.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        // Tapping the page rather than something on it puts the keyboard away.
        // Listens on the Initial pass and decides on the Final one, which is what
        // makes it reach a scaffold at all -- see `clearFocusOnTap`.
        modifier = Modifier.clearFocusOnTap(),
        topBar = {
            SellerTopBar(
                currentRoute = currentRoute,
                isEditingArticle = isEditingArticle,
                isSelectionMode = isSelectionMode,
                isAvailabilityMode = isAvailabilityMode,
                isSearchExpanded = isSearchExpanded,
                searchQuery = search.query,
                onSearchQueryChange = { query ->
                    searchScope?.let { viewModel.setSearchQuery(it, query) }
                },
                onToggleSearch = { searchScope?.let(viewModel::toggleSearch) },
                onNavigateBack = {
                    navController.popBackStack()
                },
                onRefresh = {
                    // Recreate the screen to trigger refresh
                    navController.navigate(NavRoutes.Sell.Overview.route) {
                        popUpTo(NavRoutes.Sell.Overview.route) { inclusive = true }
                    }
                },
                // Entering either mode opens the search field, which the Sortiment
                // screen then draws under the bar (the bar's title is busy naming the
                // mode). Leaving closes it, which clears the query with it -- a
                // narrowed list left behind with nothing on screen to say why is the
                // seller's own articles appearing to be missing.
                onToggleSelectionMode = {
                    isAvailabilityMode = false
                    isSelectionMode = !isSelectionMode
                    // The selection modes are the Sortiment's, so the scope is named
                    // rather than taken from the route.
                    if (isSelectionMode) viewModel.expandSearch(SearchScope.CATALOGUE)
                    else viewModel.collapseSearch(SearchScope.CATALOGUE)
                },
                onToggleAvailabilityMode = {
                    isSelectionMode = false
                    isAvailabilityMode = !isAvailabilityMode
                    if (isAvailabilityMode) viewModel.expandSearch(SearchScope.CATALOGUE)
                    else viewModel.collapseSearch(SearchScope.CATALOGUE)
                },
                onImportProducts = {
                    documentPicker?.let { picker ->
                        coroutineScope.launch {
                            when (val result = picker.pickDocument()) {
                                is DocumentPickerResult.Success -> {
                                    viewModel.setPendingImportContent(result.content)
                                }
                                else -> {
                                    // Cancelled, an error, or a spreadsheet picked here
                                    // by mistake. A snackbar could say so.
                                }
                            }
                        }
                    }
                },
                onImportAllergens = {
                    documentPicker?.let { picker ->
                        coroutineScope.launch {
                            when (val result = picker.pickSpreadsheet()) {
                                is DocumentPickerResult.Spreadsheet -> {
                                    viewModel.setPendingAllergenSheet(result.parts)
                                }
                                else -> {
                                    // Cancelled, unsupported on this platform, or not a
                                    // workbook. A snackbar could say so.
                                }
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            val showsNav = currentRoute != NavRoutes.Sell.CustomerDetail.route &&
                currentRoute != NavRoutes.Sell.Create.route
            if (!useNavRail && showsNav) {
                SellerBottomNavigationBar(
                    currentRoute = currentRoute,
                    pendingOrdersCount = pendingOrdersCount,
                    pendingAccessRequestCount = state.pendingAccessRequestCount,
                    refillCount = refillCount,
                    onNavigate = onNavigateToTab
                )
            } else {
                // Every other route: the rail's half of the window at Expanded width,
                // and the screens that carry no bar at all. The band is what puts brown
                // behind the system navigation bar wherever no bottom bar does.
                SystemNavigationBarScrim()
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        // Navigation content, with side rail on Expanded windows
        Row(
            modifier = Modifier
                .padding(innerPadding)
                // The bars have already spent their insets above; saying so is
                // what stops keyboardPadding spending the bottom bar's height a
                // second time, so the content gives up exactly
                // max(bottom bar, keyboard) at the bottom. Without the keyboard
                // inset the window is not resized at all -- the app draws edge
                // to edge -- and every form's lower half sits behind the
                // keyboard with no scroll range left to reach it.
                .consumeWindowInsets(innerPadding)
                .keyboardPadding()
        ) {
            if (useNavRail &&
                currentRoute != NavRoutes.Sell.CustomerDetail.route &&
                currentRoute != NavRoutes.Sell.Create.route
            ) {
                SellerNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = onNavigateToTab,
                    pendingOrdersCount = pendingOrdersCount,
                    pendingAccessRequestCount = state.pendingAccessRequestCount,
                    refillCount = refillCount
                )
            }
            NavHost(
                navController = navController,
                startDestination = NavRoutes.Sell.Overview.route,
                modifier = Modifier.weight(1f)
            ) {
                navGraph(
                    navController = navController,
                    appState = state,
                    onAction = viewModel::dispatch,
                    sellAppViewModel = viewModel,
                    onNavigateToOrderDetail = { orderId ->
                        navController.navigate(NavRoutes.Sell.OrderDetail.createRoute(orderId))
                    },
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onNavigateToNotificationSettings = {
                        navController.navigate(NavRoutes.Sell.NotificationSettings.route)
                    },
                    onLogout = {
                        viewModel.dispatch(SellUserAction.Logout)
                    },
                    notificationSettings = notificationSettings,
                    onNotificationAction = onNotificationAction,
                    notificationPlatformContent = notificationPlatformContent,
                    getSelectionMode = { isSelectionMode },
                    // A mode can also end from a confirmed dialog, not only from the
                    // bar's Close. The field goes with it either way.
                    onSelectionModeChange = {
                        isSelectionMode = it
                        if (it) viewModel.expandSearch(SearchScope.CATALOGUE)
                        else viewModel.collapseSearch(SearchScope.CATALOGUE)
                    },
                    getAvailabilityMode = { isAvailabilityMode },
                    onAvailabilityModeChange = {
                        isAvailabilityMode = it
                        if (it) viewModel.expandSearch(SearchScope.CATALOGUE)
                        else viewModel.collapseSearch(SearchScope.CATALOGUE)
                    },
                    onNavigateToImportPreview = {
                        navController.navigate(NavRoutes.Sell.ImportPreview.route)
                    },
                    onNavigateBackFromImport = {
                        navController.popBackStack()
                    }
                )
            }
        }

        // Show dialog if present
        state.ui.dialog?.let { dialog ->
            AppDialog(
                dialog = dialog,
                onDismiss = {
                    viewModel.dispatch(SellUiAction.HideDialog)
                }
            )
        }
    }
}
