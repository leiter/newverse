package com.together.newverse.ui.navigation

import com.together.newverse.ui.brand.brandWordmark
import com.together.newverse.ui.brand.brandedString
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animate
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.together.newverse.domain.model.ActionLocation
import com.together.newverse.domain.model.SellerContact
import com.together.newverse.domain.model.SellerUiAction
import com.together.newverse.domain.repository.BasketRepository
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.ProvideWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.ui.components.ChoicePickerIcon
import com.together.newverse.ui.components.ChoicePickerPanel
import com.together.newverse.ui.components.ChoiceSelections
import com.together.newverse.ui.components.QuickMessageDrafts
import com.together.newverse.ui.components.QuickMessageInput
import com.together.newverse.ui.components.SellerAnnouncementTitle
import com.together.newverse.ui.components.vector
import com.together.newverse.ui.screens.SplashScreen
import com.together.newverse.ui.state.BuyAppViewModel
import com.together.newverse.ui.state.BuySellerAction
import com.together.newverse.ui.state.BuyUiAction
import com.together.newverse.ui.state.DeepLinkRouter
import com.together.newverse.ui.theme.LocalBarColors
import com.together.newverse.ui.theme.NewverseTheme
import com.together.newverse.ui.theme.SystemBarIcons
import com.together.newverse.ui.theme.SystemNavigationBarScrim
import com.together.newverse.util.Log
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import com.together.newverse.util.isKeyboardHidingBottomBar
import com.together.newverse.util.keyboardPadding
import com.together.newverse.ui.modifier.clearFocusOnTap
import newverse.shared.generated.resources.nav_messages
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_basket_item_count
import newverse.shared.generated.resources.a11y_hero_total
import newverse.shared.generated.resources.a11y_seller_actions
import newverse.shared.generated.resources.action_orders
import newverse.shared.generated.resources.back
import newverse.shared.generated.resources.collapsed_row_dismissed
import newverse.shared.generated.resources.collapsed_row_expand
import newverse.shared.generated.resources.collapsed_row_hint
import newverse.shared.generated.resources.contacts_title
import newverse.shared.generated.resources.nav_shopping_basket
import newverse.shared.generated.resources.order_detail_title
import newverse.shared.generated.resources.pickup_undo
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private const val TAG = "AppScaffold"

/**
 * Main App Scaffold with Navigation Drawer
 *
 * Provides the overall app structure with:
 * - Navigation drawer
 * - Top app bar with menu button
 * - Navigation graph
 */
@Composable
fun AppScaffold(
    onPlatformAction: (PlatformAction) -> Unit = {}
) {
    ProvideWindowWidthClass {
        AppScaffoldContent(onPlatformAction)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppScaffoldContent(
    onPlatformAction: (PlatformAction) -> Unit
) {
    // Get the app ViewModel (BuyAppViewModel in buy flavor, SellAppViewModel in sell flavor)
    val viewModel = koinViewModel<BuyAppViewModel>()
    val appState by viewModel.state.collectAsState()

    // Observe Google Sign-In trigger
    LaunchedEffect(appState.triggerGoogleSignIn) {
        Log.d(TAG) { "AppScaffold: LaunchedEffect triggered, triggerGoogleSignIn=${appState.triggerGoogleSignIn}" }
        if (appState.triggerGoogleSignIn) {
            Log.d(TAG) { "AppScaffold: Calling onPlatformAction(GoogleSignIn)" }
            onPlatformAction(PlatformAction.GoogleSignIn)
            viewModel.resetGoogleSignInTrigger()
        }
    }

    // Observe Twitter Sign-In trigger
    LaunchedEffect(appState.triggerTwitterSignIn) {
        if (appState.triggerTwitterSignIn) {
            Log.d(TAG) { "AppScaffold: Calling onPlatformAction(TwitterSignIn)" }
            onPlatformAction(PlatformAction.TwitterSignIn)
            viewModel.resetTwitterSignInTrigger()
        }
    }

    // Observe Apple Sign-In trigger
    LaunchedEffect(appState.triggerAppleSignIn) {
        if (appState.triggerAppleSignIn) {
            Log.d(TAG) { "AppScaffold: Calling onPlatformAction(AppleSignIn)" }
            onPlatformAction(PlatformAction.AppleSignIn)
            viewModel.resetAppleSignInTrigger()
        }
    }

    // Observe incoming deep link URLs (iOS: forwarded from Swift .onOpenURL via DeepLinkRouter)
    val pendingDeepLink by DeepLinkRouter.pendingUrl.collectAsState()
    LaunchedEffect(pendingDeepLink) {
        val url = pendingDeepLink ?: return@LaunchedEffect
        DeepLinkRouter.consume()
        Log.d(TAG) { "AppScaffold: handling deep link: $url" }

        try {
            // Parse query string using Kotlin stdlib only (KMP-compatible)
            val queryStart = url.indexOf('?')
            val queryMap: Map<String, String> = if (queryStart >= 0) {
                url.substring(queryStart + 1).split("&").mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx < 0) null else part.substring(0, idx) to part.substring(idx + 1)
                }.toMap()
            } else emptyMap()

            val seller   = queryMap["seller"]   ?: queryMap["sellerId"]
            val token    = queryMap["token"]
            val inviteId = queryMap["inviteId"]
            val expires  = queryMap["expires"]?.toLongOrNull()

            when {
                seller != null && token != null ->
                    viewModel.dispatch(BuySellerAction.ConnectWithToken(seller, token))
                seller != null && inviteId != null && expires != null ->
                    viewModel.dispatch(BuySellerAction.ConnectWithInvitation(seller, inviteId, expires))
                seller != null ->
                    Log.d(TAG) { "AppScaffold: deep link with bare seller ID (no token/invite) ignored: $seller" }
                else ->
                    Log.d(TAG) { "AppScaffold: deep link has no recognised seller param: $url" }
            }
        } catch (e: Exception) {
            Log.e(TAG) { "AppScaffold: failed to parse deep link '$url': ${e.message}" }
        }
    }

    // Observe Google Sign-Out trigger
    LaunchedEffect(appState.triggerGoogleSignOut) {
        if (appState.triggerGoogleSignOut) {
            Log.d(TAG) { "AppScaffold: Calling onPlatformAction(GoogleSignOut)" }
            onPlatformAction(PlatformAction.GoogleSignOut)
            viewModel.resetGoogleSignOutTrigger()
        }
    }

    // Get BasketRepository to observe cart count (actual basket items)
    val basketRepository = koinInject<BasketRepository>()
    val basketItems by basketRepository.observeBasket().collectAsState()

    // How dark the page itself is, for the screens that have no bar behind a
    // system bar. Read from the scheme rather than isSystemInDarkTheme() so a
    // forced NewverseLightTheme/NewverseDarkTheme is still obeyed.
    val darkPage = MaterialTheme.colorScheme.background.luminance() < 0.5f

    // Up for exactly as long as startup actually takes, and no longer: a warm
    // start with a cached session resolves in a few frames and goes straight to
    // content. There is no minimum hold — the system splash screen already shows
    // the mark on a cold start, and a floor here only taxed every launch.
    val showSplash = appState.meta.isInitializing
    val showAuth = appState.user is com.together.newverse.ui.state.UserState.NotAuthenticated
    val showForcedLogin = appState.requiresLogin

    // Splash and the login screens render outside the Scaffold, so neither the
    // brown top bar nor the bottom bar is behind a system bar there: the icons
    // have to read against the page.
    if (showSplash || showAuth || showForcedLogin) {
        SystemBarIcons(lightStatusIcons = darkPage, lightNavIcons = darkPage)
    }

    // Check if app is still initializing
    if (showSplash) {
        // Show splash screen during initialization
        SplashScreen(
            initializationStep = appState.meta.initializationStep
        )
        return // Exit early, don't show main UI yet
    }

    // Check if user needs to authenticate (no session, show login/register screen)
    if (showAuth) {
        when (appState.auth.mode) {
            com.together.newverse.ui.state.AuthMode.REGISTER -> {
                // Show register screen
                com.together.newverse.ui.screens.common.RegisterScreen(
                    authState = appState.auth,
                    onRegister = { email, pw, name -> viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.Register(email, pw, name)) },
                    onNavigateToLogin = { viewModel.dispatch(com.together.newverse.ui.state.BuyUiAction.SetAuthMode(com.together.newverse.ui.state.AuthMode.LOGIN)) }
                )
            }
            else -> {
                // Default to login screen (LOGIN, FORGOT_PASSWORD, etc.)
                com.together.newverse.ui.screens.common.LoginScreen(
                    authState = appState.auth,
                    onLogin = { email, pw -> viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.Login(email, pw)) },
                    onLoginWithGoogle = { viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.LoginWithGoogle) },
                    onLoginWithTwitter = { viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.LoginWithTwitter) },
                    onLoginWithApple = { viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.LoginWithApple) },
                    onContinueAsGuest = { viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.ContinueAsGuest) },
                    onNavigateToRegister = { viewModel.dispatch(com.together.newverse.ui.state.BuyUiAction.SetAuthMode(com.together.newverse.ui.state.AuthMode.REGISTER)) },
                    onRequestPasswordReset = { email -> viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.RequestPasswordReset(email)) },
                    onShowPasswordResetDialog = { viewModel.dispatch(com.together.newverse.ui.state.BuyUiAction.ShowPasswordResetDialog) },
                    onHidePasswordResetDialog = { viewModel.dispatch(com.together.newverse.ui.state.BuyUiAction.HidePasswordResetDialog) }
                )
            }
        }
        return // Exit early, don't show main UI yet
    }

    // Check if login is required (seller flavor without authentication)
    if (showForcedLogin) {
        // Show forced login screen
        com.together.newverse.ui.screens.common.ForcedLoginScreen(
            authState = appState.auth,
            onLogin = { email, pw -> viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.Login(email, pw)) },
            onLoginWithGoogle = { viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.LoginWithGoogle) },
            onRequestPasswordReset = { email -> viewModel.dispatch(com.together.newverse.ui.state.BuyUserAction.RequestPasswordReset(email)) }
        )
        return // Exit early, don't show main UI yet
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    // Observe trigger to navigate to Profile and scroll to the access card
    LaunchedEffect(appState.triggerScrollToAccessInProfile) {
        if (appState.triggerScrollToAccessInProfile) {
            // Perform top-level navigation to profile
            navController.navigate(NavRoutes.Buy.Profile.route) {
                popUpTo(NavRoutes.Home.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            // The reset is now handled by the CustomerProfileScreenModern
        }
    }

    // Observe top-level navigation trigger for the basket
    LaunchedEffect(appState.navigateToBasketAsTopLevel) {
        if (appState.navigateToBasketAsTopLevel) {
            // Pop back stack to remove OrderHistoryScreen entirely before navigating
            while (navController.previousBackStackEntry != null &&
                   navController.currentBackStackEntry?.destination?.route != NavRoutes.Home.route) {
                navController.popBackStack()
            }
            navController.navigate(NavRoutes.Buy.Basket.route) {
                launchSingleTop = true
            }
            viewModel.dispatch(com.together.newverse.ui.state.BuyNavigationAction.NavigationToBasketHandled)
        }
    }

    // A refused message, said once.
    //
    // Resolved here because the ViewModel holds it as a StringResource: it has no
    // resource environment to resolve one in, and `getString` throws in a plain JVM
    // test. Cleared after showing, so a recomposition does not announce it again.
    // Which choice picker is open, or null. Held here because the two halves are
    // drawn in different places -- the question mark among the top bar's actions, the
    // panel over the content below -- so neither can own it. The *slot* rather than a
    // boolean: home and profile can each publish a picker, and opening one must not
    // open the other.
    var openChoice by remember { mutableStateOf<ActionLocation?>(null) }

    // The key of a row just hidden for good, until its snackbar resolves. Held here
    // rather than in app state because the undo needs the snackbar's *result*, and the
    // shared snackbar path discards it -- an actionLabel passed through state renders
    // a button whose press goes nowhere.
    var pendingRowUndo by remember { mutableStateOf<String?>(null) }

    val quickMessageError = appState.quickMessage.error
    val quickMessageErrorText = quickMessageError?.let { stringResource(it) }
    LaunchedEffect(quickMessageError) {
        if (quickMessageErrorText != null) {
            snackbarHostState.showSnackbar(quickMessageErrorText)
            viewModel.dispatch(BuyUiAction.ClearPromptError)
        }
    }

    // A row hidden for good, with one chance to take it back.
    //
    // The offer is the whole reason a long-press is allowed to be destructive at all:
    // the gesture is deliberate, and if it was not, this is the way back.
    val rowDismissedText = stringResource(Res.string.collapsed_row_dismissed)
    val undoText = stringResource(Res.string.pickup_undo)
    LaunchedEffect(pendingRowUndo) {
        val key = pendingRowUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = rowDismissedText,
            actionLabel = undoText
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.dispatch(BuyUiAction.RestoreRow(key))
        }
        pendingRowUndo = null
    }

    // Observe snackbar state changes from ViewModel
    LaunchedEffect(appState.ui.snackbar) {
        appState.ui.snackbar?.let { snackbar ->
            snackbarHostState.showSnackbar(
                message = snackbar.message,
                actionLabel = snackbar.actionLabel,
                duration = when (snackbar.duration) {
                    com.together.newverse.ui.state.SnackbarDuration.SHORT -> androidx.compose.material3.SnackbarDuration.Short
                    com.together.newverse.ui.state.SnackbarDuration.LONG -> androidx.compose.material3.SnackbarDuration.Long
                    com.together.newverse.ui.state.SnackbarDuration.INDEFINITE -> androidx.compose.material3.SnackbarDuration.Indefinite
                }
            )
            // Auto-hide snackbar after showing
            viewModel.dispatch(com.together.newverse.ui.state.BuyUiAction.HideSnackbar)
        }
    }

    // Observe navigation state changes from ViewModel
    // DISABLED: This was causing navigation conflicts on iOS when using bottom bar
    // The ViewModel state wasn't syncing with direct navController navigation,
    // causing this LaunchedEffect to re-navigate back to the previous screen
    /*
    LaunchedEffect(appState.navigation.currentRoute) {
        val targetRoute = appState.navigation.currentRoute
        val currentDestination = navController.currentBackStackEntry?.destination?.route

        // Only navigate if we're not already at the target route
        if (targetRoute.route != currentDestination) {
            navController.navigate(targetRoute.route) {
                // Pop up to the start destination to avoid building up a large stack
                popUpTo(NavRoutes.Home.route) {
                    saveState = true
                }
                // Avoid multiple copies of the same destination
                launchSingleTop = true
                // Restore state when reselecting a previously selected item
                restoreState = true
            }
        }
    }
    */

    // Get current route for highlighting in drawer
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NavRoutes.Home.route

    // Container and content for the top bar. Soil brown in both themes; the
    // pair travels together so the title and every tint stay readable on it.
    val topBarColors = LocalBarColors.current

    // Get screen title based on current route
    val defaultAppName = brandWordmark()
    val screenTitle = remember(currentRoute, appState.basketScreen.total) {
        NavRoutes.getAllRoutes()
            .find { route ->
                // Match routes with or without query parameters
                currentRoute == route.route || currentRoute.startsWith(route.route + "?")
            }
    }
    val isBasketScreen = screenTitle?.route?.startsWith(NavRoutes.Buy.Basket.route) ?: false
    // Resolved by hand because the order detail route is deliberately absent from
    // getAllRoutes(), which also feeds the drawer and cannot fill an {orderId}.
    val isOrderDetailScreen = currentRoute.startsWith(
        NavRoutes.Buy.OrderDetail.route.substringBefore("{")
    )
    val orderDetailTitle = stringResource(Res.string.order_detail_title)
    val displayTitle = if (isOrderDetailScreen) orderDetailTitle else screenTitle?.let {
        val baseTitle = brandedString(NavRoutes.getDisplayNameRes(it))
        // For basket screen, title is handled separately in TopAppBar with custom Row layout
        baseTitle
    } ?: defaultAppName

    // The seller's published announcement for the home title, if there is one this
    // buyer has not already closed. Resolved here rather than in the title slot so
    // the check reads beside the title it replaces.
    val homeAnnouncement = if (currentRoute == NavRoutes.Home.route) {
        appState.homeTitleAnnouncement
    } else {
        null
    }

    // The seller's message box for this screen, if there is one this buyer has not
    // closed. Resolved beside the announcement because the two compete for the same
    // slot on the home screen, and the tie has to be broken somewhere visible:
    // **the announcement wins.** A sentence the seller is telling every buyer is
    // worth more than a question only some will answer, and the box comes back the
    // moment the announcement is read and closed.
    val titlePrompt = when (currentRoute) {
        NavRoutes.Home.route ->
            if (homeAnnouncement != null) null
            else appState.titlePromptFor(ActionLocation.TOPBAR_HOME_INPUT)
        NavRoutes.Buy.Profile.route ->
            appState.titlePromptFor(ActionLocation.TOPBAR_PROFILE_INPUT)
        else -> null
    }

    // Answers ticked but not sent, parked outside the panel that opens and closes
    // over them. The picker's half of the problem the drafts below solve: a buyer who
    // closed the panel to re-read the question lost everything they had picked.
    val choiceSelections = remember { ChoiceSelections() }

    // Unsent wishes, parked outside the title slot. Remembered here rather than in
    // the field because collapsing the row takes the field out of the tree, and a
    // buyer who collapsed a box mid-sentence and reopened it found it empty.
    val quickMessageDrafts = remember { QuickMessageDrafts() }

    // Scroll behavior for collapsing toolbar (only for Home screen).
    //
    // enterAlways, not exitUntilCollapsed: exitUntilCollapsed only expands the bar
    // when the list could not consume a downward scroll, i.e. once the list already
    // sits at its very top, so mid-list a pull downwards could never bring the bar
    // back. enterAlways intercepts in both directions in onPreScroll and consumes
    // the delta while the bar is moving, so a pull downwards brings the bar in
    // first and the content only follows once the bar is fully in view.
    //
    // While the hero card's amount field has focus the bar is held open: it is
    // carrying the stand-in basket button the number pad has covered up (see
    // standInForCoveredBasket below), and a button nobody can see stands in for
    // nothing. canScroll keeps a scroll from taking it away for as long as the
    // field is open; the effect underneath brings it back if the field took focus
    // while the bar was already gone.
    val amountFieldFocused = appState.mainScreen.isQuantityInputFocused
    val scrollBehavior = if (currentRoute == NavRoutes.Home.route) {
        TopAppBarDefaults.enterAlwaysScrollBehavior(
            canScroll = { !amountFieldFocused },
        )
    } else {
        null
    }

    // Keyed on the flag alone: enterAlwaysScrollBehavior() hands back a fresh
    // behaviour object every recomposition, but its state is remembered, so the
    // instance captured here keeps pointing at the right offset.
    LaunchedEffect(amountFieldFocused) {
        val state = scrollBehavior?.state
        if (amountFieldFocused && state != null && state.heightOffset != 0f) {
            animate(
                initialValue = state.heightOffset,
                targetValue = 0f,
            ) { value, _ -> state.heightOffset = value }
        }
    }

    // Determine if bottom bar should be shown (main screens only)
    val showBottomBar = currentRoute == NavRoutes.Home.route ||
        currentRoute.startsWith(NavRoutes.Buy.Basket.route) ||
        currentRoute == NavRoutes.Buy.Profile.route

    // On Expanded windows (tablet landscape) the tabs render as a side rail instead
    val useNavRail = LocalWindowWidthClass.current == WindowWidthClass.Expanded

    // The rail stands under the left end of the top bar, which runs the full width
    // of the window. A title left at the default inset therefore starts over the
    // rail's column rather than where the page beside it starts -- most visibly with
    // the seller's quick-message prompt, whose hint is long enough to read as part of
    // the rail. Shifted by the rail's width on exactly the routes that show one.
    val titleStartInset = if (showBottomBar && useNavRail) BuyerNavRailWidth else 0.dp

    // The brown top bar is behind the status bar on every route in here, and the
    // bottom bar or SystemNavigationBarScrim puts the same brown behind the
    // navigation bar. Both bars are dark in both schemes, so the icons are light
    // throughout and no longer need to follow the page.
    SystemBarIcons(
        lightStatusIcons = true,
        lightNavIcons = true,
    )

    val onNavigateToTab: (String) -> Unit = { route ->
        Log.d(TAG) { "AppScaffold: onNavigate called, route=$route" }
        if (route == NavRoutes.Home.route) {
            // For home (start destination), don't use saveState/restoreState
            // This avoids iOS state restoration issues with the start destination
            Log.d(TAG) { "AppScaffold: Navigating to HOME with inclusive popUpTo" }
            navController.navigate(route) {
                popUpTo(NavRoutes.Home.route) { inclusive = true }
                launchSingleTop = true
            }
            Log.d(TAG) { "AppScaffold: Navigation to HOME completed" }
        } else {
            Log.d(TAG) { "AppScaffold: Navigating to $route with saveState/restoreState" }
            navController.navigate(route) {
                popUpTo(NavRoutes.Home.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            Log.d(TAG) { "AppScaffold: Navigation to $route completed" }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar && !useNavRail) {
                BuyerBottomNavigationBar(
                    currentRoute = currentRoute,
                    basketItemCount = basketItems.size,
                    showProfileBadge = appState.showProfileAttentionBadge,
                    onNavigate = onNavigateToTab
                )
            } else {
                // Every other route: the rail's half of the window at Expanded width,
                // and detail screens at any width. The band is what puts brown behind
                // the system navigation bar wherever no bottom bar does, so the app is
                // framed top and bottom on every screen inside the scaffold rather
                // than only on the three that carry tabs.
                SystemNavigationBarScrim()
            }
        },
        modifier = Modifier
            // Tapping the page rather than something on it puts the keyboard away.
            // Listens on the Initial pass and decides on the Final one, which is
            // what makes it reach a scaffold at all -- see `clearFocusOnTap`.
            .clearFocusOnTap()
            .then(
                if (scrollBehavior != null) {
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                } else {
                    Modifier
                }
            ),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            TopAppBar(
                title = {
                    // Which of the four things the slot is showing. Computed as a
                    // value so AnimatedContent can tell one from another; the bodies
                    // below read it rather than the outer `titlePrompt` and
                    // `homeAnnouncement`, so the outgoing half of a transition keeps
                    // drawing what it was drawing instead of the thing replacing it.
                    val titleSlot: TopBarTitleSlot = when {
                        isBasketScreen -> TopBarTitleSlot.Basket
                        titlePrompt != null ->
                            TopBarTitleSlot.Prompt(
                                location = titlePrompt.location,
                                question = titlePrompt.value,
                                draftKey = titlePrompt.dismissalKey
                            )
                        homeAnnouncement != null ->
                            TopBarTitleSlot.Announcement(homeAnnouncement.value)
                        else -> TopBarTitleSlot.Plain(displayTitle)
                    }

                    AnimatedContent(
                        targetState = titleSlot,
                        transitionSpec = { topBarTitleTransition() },
                        label = "topBarTitle",
                        modifier = Modifier.padding(start = titleStartInset),
                    ) { slot ->
                        if (slot is TopBarTitleSlot.Basket) {
                            val basketCount = appState.basketScreen.items.size
                            // Fragments ("Warenkorb (3)" + "7,50 €") read as one heading.
                            val basketTitleDescription = listOf(
                                stringResource(Res.string.nav_shopping_basket),
                                pluralStringResource(
                                    Res.plurals.a11y_basket_item_count,
                                    basketCount,
                                    basketCount
                                ),
                                formatString(
                                    stringResource(Res.string.a11y_hero_total),
                                    appState.basketScreen.total.formatPrice()
                                )
                            ).joinToString(", ")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {
                                        heading()
                                        contentDescription = basketTitleDescription
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(Res.string.nav_shopping_basket) +  " ($basketCount) ",
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(style = SpanStyle(
                                            fontWeight = FontWeight.Bold,
                                            color = topBarColors.content,
                                            fontSize = 16.sp
                                        )) {
                                            append("${appState.basketScreen.total.formatPrice()} €")
                                        }
                                    },
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                        } else if (slot is TopBarTitleSlot.Prompt) {
                            // The seller's question takes the title slot and gives it
                            // back when the buyer closes it. Checked before the
                            // announcement only because the announcement already won the
                            // contest for this slot above, where the reasoning sits.
                            QuickMessageInput(
                                prompt = slot.question,
                                onSend = { text ->
                                    viewModel.dispatch(
                                        BuyUiAction.SendPrompt(slot.location, text)
                                    )
                                },
                                onDismiss = {
                                    viewModel.dispatch(
                                        BuyUiAction.CollapsePrompt(slot.location)
                                    )
                                },
                                isSending = appState.quickMessage.isSending,
                                sentCount = appState.quickMessage.sentCount,
                                initialDraft = quickMessageDrafts.of(slot.draftKey),
                                onDraftChange = { text ->
                                    quickMessageDrafts.put(slot.draftKey, text)
                                }
                            )
                        } else if (slot is TopBarTitleSlot.Announcement) {
                            // The seller's announcement takes the whole title slot on the
                            // home screen, and gives it back the moment the buyer closes
                            // it. Only home: the basket and profile titles carry numbers
                            // the buyer is acting on, which an announcement must not hide.
                            SellerAnnouncementTitle(
                                text = slot.text,
                                onDismiss = { viewModel.dispatch(BuyUiAction.CollapseHomeAnnouncement) }
                            )
                        } else if (slot is TopBarTitleSlot.Plain) {
                            Text(
                                text = slot.text,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                    }
                },
                navigationIcon = {
                    // Show back arrow for detail screens that aren't main bottom nav tabs
                    val isDetailScreen = currentRoute == NavRoutes.Buy.OrderHistory.route ||
                        currentRoute == NavRoutes.About.route ||
                        currentRoute == NavRoutes.Register.route ||
                        currentRoute == NavRoutes.Login.route ||
                        currentRoute.startsWith(NavRoutes.Buy.Messages.route) ||
                        currentRoute.startsWith(NavRoutes.Buy.ProductDetail.route) ||
                        isOrderDetailScreen ||
                        currentRoute == NavRoutes.Buy.BuyerContacts.route ||
                        currentRoute == NavRoutes.Buy.AddBuyerContact.route ||
                        currentRoute.startsWith(NavRoutes.Buy.ConversationDetail.route.substringBefore("{")) ||
                        currentRoute == NavRoutes.Buy.Favorites.route

                    if (isDetailScreen) {
                        IconButton(
                            onClick = {
                                viewModel.dispatch(com.together.newverse.ui.state.BuyNavigationAction.NavigateBack)
                                navController.navigateUp()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back)
                            )
                        }
                    }
                },
                actions = {
                    // Show history icon on Basket screen
                    if (isBasketScreen) {
                        IconButton(onClick = {
                            navController.navigate(NavRoutes.Buy.OrderHistory.route) {
                                launchSingleTop = true
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Default.List,
                                contentDescription = stringResource(Res.string.action_orders),
                                tint = topBarColors.content
                            )
                        }
                    }
                    // Show contacts icon on Messages screen
                    if (currentRoute == NavRoutes.Buy.Messages.route) {
                        IconButton(onClick = {
                            navController.navigate(NavRoutes.Buy.BuyerContacts.route) {
                                launchSingleTop = true
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Contacts,
                                contentDescription = stringResource(Res.string.contacts_title),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    // Rows this buyer has collapsed, as the icons they left behind.
                    //
                    // The reason closing is worth having at all now: it used to be
                    // permanent, so a × caught by accident lost that announcement
                    // until the seller reworded it. The icon is the way back.
                    //
                    // Drawn for the slots this screen owns, which on home is both the
                    // announcement and the wishbox -- they contend for one title, so
                    // collapsing the announcement is also how a buyer reaches the
                    // question underneath it.
                    val collapsibleSlots = when (currentRoute) {
                        NavRoutes.Home.route -> listOf(
                            ActionLocation.TOPBAR_HOME_TITLE,
                            ActionLocation.TOPBAR_HOME_INPUT
                        )
                        NavRoutes.Buy.Profile.route -> listOf(ActionLocation.TOPBAR_PROFILE_INPUT)
                        else -> emptyList()
                    }
                    collapsibleSlots.forEach { slot ->
                        val collapsed = appState.collapsedRowFor(slot)
                        if (collapsed != null) {
                            val expandLabel = stringResource(Res.string.collapsed_row_expand)
                            val dismissLabel = stringResource(Res.string.collapsed_row_hint)
                            // A Box with combinedClickable rather than an IconButton,
                            // which has no long-press. Sized and shaped to match the
                            // bar's other icons so the odd one out is not the one with
                            // the extra gesture.
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = {
                                            viewModel.dispatch(BuyUiAction.ExpandRow(slot))
                                        },
                                        onLongClick = {
                                            // Captured before the dispatch: once the
                                            // row is hidden the slot resolves to
                                            // nothing, and the undo needs the key.
                                            pendingRowUndo = collapsed.dismissalKey
                                            viewModel.dispatch(BuyUiAction.DismissRow(slot))
                                        },
                                        // Both gestures named, because an icon with a
                                        // second meaning a reader cannot hear has one
                                        // meaning.
                                        onClickLabel = expandLabel,
                                        onLongClickLabel = dismissLabel
                                    )
                                    .semantics {
                                        contentDescription = expandLabel
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = collapsed.effectiveIcon.vector(),
                                    // What tapping it does, not what it depicts: the
                                    // seller may have chosen the drawing, and a
                                    // reader needs the behaviour.
                                    contentDescription = null,
                                    tint = topBarColors.content
                                )
                            }
                        }
                    }

                    // The seller's choice picker for this screen: a question mark
                    // that opens a panel over the content.
                    //
                    // An icon rather than the title slot, which is what lets a picker
                    // and an announcement both be published -- they are not competing
                    // for the same row. Drawn inboard of the app's own icons for the
                    // reason the published buttons below are.
                    val choiceSlot = when (currentRoute) {
                        NavRoutes.Home.route -> ActionLocation.TOPBAR_HOME_CHOICE
                        NavRoutes.Buy.Profile.route -> ActionLocation.TOPBAR_PROFILE_CHOICE
                        else -> null
                    }
                    val choicePicker = choiceSlot?.let { appState.choicePickerFor(it) }
                    if (choiceSlot != null && choicePicker != null) {
                        ChoicePickerIcon(
                            onClick = { openChoice = choiceSlot },
                            // The seller's icon, or the kind's. An icon this version
                            // does not know has already become the default by here,
                            // rather than taking the picker away.
                            icon = choicePicker.effectiveIcon.vector()
                        )
                    }

                    // Buttons the seller published for this screen.
                    //
                    // Drawn before the fixed actions so the app's own affordances keep
                    // the outer edge: a seller adding a link must not shift the icons a
                    // buyer has learned the position of.
                    //
                    // A single action is its own labelled button, because the label is
                    // the whole point — "Wünsche" says what an icon could not. More
                    // than one collapses into a menu rather than eating the title.
                    // `doc/guides/seller-ui-actions.md`.
                    val publishedActions = when (currentRoute) {
                        NavRoutes.Home.route -> appState.topBarActionsFor(ActionLocation.TOPBAR_HOME)
                        NavRoutes.Buy.Profile.route -> appState.topBarActionsFor(ActionLocation.TOPBAR_PROFILE)
                        else -> emptyList()
                    }
                    // Animated rather than simply present: a seller publishes while
                    // the buyer is looking at the screen, and a button that blinks into
                    // existence under a moving finger is a tap on something that was not
                    // there. The empty case is a state of its own so withdrawal animates
                    // too -- the list the body reads is the one that state carries, so
                    // the outgoing half keeps drawing the button being taken away.
                    val actionUriHandler = LocalUriHandler.current
                    AnimatedContent(
                        targetState = publishedActions,
                        transitionSpec = { topBarActionTransition() },
                        label = "publishedActions"
                    ) { actions ->
                        when {
                            // Nothing published, or the last row withdrawn: an empty
                            // body so the outgoing button still has something to
                            // animate out of.
                            actions.isEmpty() -> Unit

                            actions.size == 1 -> {
                                val action = actions.first()
                                TextButton(onClick = {
                                    actionUriHandler.openUri(action.toUri())
                                    // Every tap is reported; only a row the seller marked
                                    // hide-on-action actually goes.
                                    viewModel.dispatch(
                                        BuyUiAction.NotePublishedActionUsed(action)
                                    )
                                }) {
                                    Text(
                                        text = action.label,
                                        color = topBarColors.content
                                    )
                                }
                            }

                            else -> {
                                var showActionMenu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { showActionMenu = true }) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(Res.string.a11y_seller_actions),
                                            tint = topBarColors.content
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showActionMenu,
                                        onDismissRequest = { showActionMenu = false }
                                    ) {
                                        actions.forEach { action ->
                                            DropdownMenuItem(
                                                text = { Text(action.label) },
                                                onClick = {
                                                    actionUriHandler.openUri(action.toUri())
                                                    viewModel.dispatch(
                                                        BuyUiAction.NotePublishedActionUsed(action)
                                                    )
                                                    showActionMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // The seller's own contact channels used to sit here as a second
                    // icon — a person glyph beside the brand mark, both of them meaning
                    // "about this seller". They are now one seat: the mark holds the
                    // contacts, and About with them. See [BrandAction], and the seat
                    // itself further down beside the stand-in basket.

                    // Hidden 2026-12-02, on request: the top-bar way into the buyer's
                    // message list (Buy.Messages), second from the right on Home and
                    // Profile. The seller is reached through the "in app message"
                    // contact row (brand menu, About, the access card), which opens the
                    // same thread. To restore, uncomment the block below; the route, the
                    // screen and the unread count it badges are all intact.
                    //
                    // // The way into the conversation with the seller, on Profile and
                    // // Home beside the contact shortcut.
                    // //
                    // // Restored because the seller can now start a conversation the
                    // // buyer did not ask for — "part of your order is short" — and a
                    // // message with no visible way in is a message the seller believes
                    // // was read. `doc/guides/stock-driven-availability-design.md` § "Telling a buyer their order is short".
                    // //
                    // // Gated on approval like the contact shortcut: an unapproved buyer
                    // // has no real orders, so nothing to be told about, and a free
                    // // channel into a small business from every anonymous installer is
                    // // the same inbound noise problem.
                    // if (appState.canContactSeller &&
                    //     (currentRoute == NavRoutes.Buy.Profile.route || currentRoute == NavRoutes.Home.route)
                    // ) {
                    //     Box(modifier = Modifier.padding(end = 8.dp)) {
                    //         IconButton(onClick = {
                    //             navController.navigate(NavRoutes.Buy.Messages.route) {
                    //                 launchSingleTop = true
                    //             }
                    //         }) {
                    //             Icon(
                    //                 imageVector = Icons.AutoMirrored.Filled.Message,
                    //                 contentDescription = stringResource(Res.string.nav_messages),
                    //                 tint = topBarColors.content
                    //             )
                    //         }
                    //         if (appState.unreadMessageCount > 0) {
                    //             Badge(
                    //                 containerColor = MaterialTheme.colorScheme.tertiary,
                    //                 contentColor = MaterialTheme.colorScheme.onTertiary,
                    //                 modifier = Modifier.align(Alignment.TopEnd)
                    //             ) {
                    //                 Text(
                    //                     text = appState.unreadMessageCount.toString(),
                    //                     style = MaterialTheme.typography.labelSmall
                    //                 )
                    //             }
                    //         }
                    //     }
                    // }

                    // The basket, last and therefore outermost -- and it stays last.
                    // Everything above it either comes and goes with the route or is
                    // published by the seller mid-session, so any other position would
                    // let the one affordance a buyer reaches for by muscle memory slide
                    // sideways under their thumb. Same icon, count and way in as the
                    // basket tab, via the same onNavigateToTab, so the two cannot
                    // disagree about where the basket is.
                    //
                    // Shown for one situation only: the buyer has the hero card's
                    // amount field open, so the number pad is over the bottom bar and
                    // the basket tab underneath it cannot be reached -- at the moment
                    // they have just decided how much of something they want and may
                    // well want to go and look at the rest. The field is asked
                    // directly rather than the keyboard, because the search field
                    // raises the same keyboard and a buyer searching has not asked to
                    // be shown their basket. The bar already holds a basket whenever
                    // it is visible, so this is a stand-in, never a second copy.
                    //
                    // isKeyboardHidingBottomBar is still part of it: on iOS the scene
                    // pans and carries the bar up with it, so nothing is ever covered
                    // and nothing needs standing in for.
                    val standInForCoveredBasket = currentRoute == NavRoutes.Home.route &&
                        showBottomBar && !useNavRail &&
                        appState.mainScreen.isQuantityInputFocused &&
                        isKeyboardHidingBottomBar()
                    // The brand seat, on the two screens a buyer looks for the seller
                    // on. Everything it needs is built inside this branch: topBarContacts
                    // resolves the directory against the buyer's market on every read,
                    // and no other route spends that.
                    if (currentRoute == NavRoutes.Home.route ||
                        currentRoute == NavRoutes.Buy.Profile.route
                    ) {
                    // The contacts the mark offers, and the one route into About the
                    // bar has. topBarContacts is already empty for a buyer in demo mode
                    // or awaiting approval — it gates on canContactSeller — so the
                    // "no menu, tap goes to About" case needs no condition of its own
                    // here. A one-tap call button handed to every anonymous installer
                    // is unvetted inbound noise for a small business; everyone still
                    // reaches the same numbers through About, which is in the menu too.
                    val brandContacts = appState.topBarContacts
                    val onOpenAbout: () -> Unit = {
                        navController.navigate(NavRoutes.About.route) {
                            launchSingleTop = true
                        }
                    }
                    val onOpenContact: (SellerContact) -> Unit = { contact ->
                        // A channel the app answers itself never reaches the platform's
                        // URI handler -- see ContactChannel.IN_APP_MESSAGE. A null route
                        // means there is no thread to address yet (no buyer id, or the
                        // seller config has not loaded), and the row does nothing rather
                        // than navigating into a conversation keyed on an empty uid.
                        if (contact.channel.opensInApp) {
                            appState.sellerConversationRoute()?.let { navController.navigate(it) }
                        } else {
                            actionUriHandler.openUri(contact.toUri())
                        }
                    }
                    val onOpenBrandOverride: (SellerUiAction) -> Unit = { action ->
                        actionUriHandler.openUri(action.toUri())
                        // Reported like every other published tap. Nothing hides on it
                        // — the seat has to stay for the basket to appear in — but the
                        // seller's own counting should not have a hole in it where this
                        // slot is.
                        viewModel.dispatch(BuyUiAction.NotePublishedActionUsed(action))
                    }

                    if (currentRoute == NavRoutes.Home.route) {
                        // The seat is held open whether or not the button is sitting
                        // in it. The button arrives exactly as the buyer reaches for
                        // the number pad, which is the worst possible moment for the
                        // bar to shuffle sideways under their finger -- so the width
                        // is spent either way and only the icon fades.
                        AnimatedContent(
                            targetState = standInForCoveredBasket,
                            transitionSpec = { topBarBasketTransition() },
                            label = "topBarBasket"
                        ) { show ->
                            if (show) {
                                BuyerBasketAction(
                                    basketItemCount = basketItems.size,
                                    tint = topBarColors.content,
                                    onClick = { onNavigateToTab(NavRoutes.Buy.Basket.route) }
                                )
                            } else {
                                // One IconButton's worth either way, the size
                                // BuyerBasketAction takes. It held a blank spacer of
                                // that width; it now holds the brand mark — the one
                                // place that says whose shop this is and how to reach
                                // them, and which the bar otherwise offered no way to.
                                //
                                // The seller can point the tap somewhere else; null is
                                // the ordinary case and means the app's own mark and
                                // the app's own action. See
                                // ActionLocation.TOPBAR_HOME_BRAND_ICON.
                                BrandAction(
                                    override = appState.homeBrandIconOverride,
                                    contacts = brandContacts,
                                    tint = topBarColors.content,
                                    onOpenAbout = onOpenAbout,
                                    onOpenContact = onOpenContact,
                                    onOpenOverride = onOpenBrandOverride
                                )
                            }
                        }
                    } else {
                        // The same seat, the same mark, the same rule — so the bar
                        // reads the same on the two screens a buyer looks for the
                        // seller on. No stand-in basket here: Profile has no number
                        // pad to cover the bottom bar, so the seat is never claimed.
                        //
                        // No override: TOPBAR_HOME_BRAND_ICON is a Home location, and
                        // a seller who pointed the home mark at their Instagram did not
                        // thereby ask for it on the profile page. Giving Profile its
                        // own location is part of the parked ActionKind.MENU work.
                        BrandAction(
                            override = null,
                            contacts = brandContacts,
                            tint = topBarColors.content,
                            onOpenAbout = onOpenAbout,
                            onOpenContact = onOpenContact,
                            onOpenOverride = onOpenBrandOverride
                        )
                    }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topBarColors.container,
                    scrolledContainerColor = topBarColors.container,
                    titleContentColor = topBarColors.content,
                    navigationIconContentColor = topBarColors.content,
                    actionIconContentColor = topBarColors.content
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
      Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .padding(paddingValues)
                // The bars have already spent their insets above; saying so is
                // what stops keyboardPadding spending the bottom bar's height a
                // second time, so the content gives up exactly
                // max(bottom bar, keyboard) at the bottom. Without the keyboard
                // inset the window is not resized at all -- the app draws edge
                // to edge -- and every form's lower half sits behind the
                // keyboard with no scroll range left to reach it.
                .consumeWindowInsets(paddingValues)
                .keyboardPadding()
        ) {
            if (showBottomBar && useNavRail) {
                BuyerNavigationRail(
                    currentRoute = currentRoute,
                    basketItemCount = basketItems.size,
                    showProfileBadge = appState.showProfileAttentionBadge,
                    onNavigate = onNavigateToTab
                )
            }
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                color = MaterialTheme.colorScheme.background
            ) {
                NavGraph(
                    navController = navController,
                    appState = appState,
                    onAction = { action -> viewModel.dispatch(action) },
                    onPlatformAction = onPlatformAction,
                )
            }
        }

        // The open picker's panel, over the content and under the bars.
        //
        // Inside the Scaffold's content rather than over the whole window, so the
        // question mark the buyer just tapped stays visible above it: a panel that
        // covered its own opener would leave no sign of where it came from.
        //
        // Resolved from state on every frame, not captured when the icon was tapped.
        // The seller can switch the row off while the panel is open, and the panel
        // must go with it rather than collect an answer to a question that has been
        // withdrawn.
        val openPicker = openChoice?.let { appState.choicePickerFor(it) }
        if (openChoice != null && openPicker != null) {
            // A landed send closes the panel. Driven by the count for the reason the
            // selection is cleared by it: a *refused* send must leave the panel open
            // with the buyer's answers still in it.
            //
            // Against the count as it stood when this panel opened, not against zero:
            // once anything had been sent this session, a panel opening with the count
            // already past zero closed itself on its first frame, and the picker could
            // not be opened again at all.
            val sentCountAtOpen = remember(openChoice) { appState.quickMessage.sentCount }
            LaunchedEffect(appState.quickMessage.sentCount) {
                if (appState.quickMessage.sentCount > sentCountAtOpen) openChoice = null
            }
            ChoicePickerPanel(
                prompt = openPicker.value,
                options = openPicker.options,
                selectionMode = openPicker.selectionMode,
                onSend = { selections ->
                    viewModel.dispatch(
                        BuyUiAction.SendChoice(openChoice!!, selections)
                    )
                },
                // Closes the panel and nothing more. A picker is opened rather than
                // put in the buyer's way, so there is nothing to dismiss: the icon
                // stays and they can open it again.
                onDismiss = { openChoice = null },
                isSending = appState.quickMessage.isSending,
                sentCount = appState.quickMessage.sentCount,
                initialSelection = choiceSelections.of(openPicker.dismissalKey),
                onSelectionChange = { selected ->
                    choiceSelections.put(openPicker.dismissalKey, selected)
                },
                modifier = Modifier.padding(paddingValues)
            )
        }
      }
    }

    // Asked at the scaffold, not on a screen: where the buyer collects decides the
    // prices on the catalogue and in the basket alike, so the question has to reach
    // them wherever onboarding left them rather than waiting for a visit to the
    // profile. `needsMarketChoice` is false for a single-market seller and once the
    // question is answered or deferred, so this is quiet for every seller today.
    // See `doc/guides/market-pricing-and-access-design.md` §2a.
    if (appState.showMarketPicker || appState.needsMarketChoice) {
        com.together.newverse.ui.screens.buy.components.MarketChoiceDialog(
            markets = appState.eligibleMarkets,
            currentMarketId = appState.chosenDefaultMarket?.id.orEmpty(),
            isDemoMode = appState.isDemoMode,
            onChoose = { marketId ->
                viewModel.dispatch(
                    com.together.newverse.ui.state.BuySellerAction.ChooseDefaultMarket(marketId)
                )
            },
            onDismiss = {
                viewModel.dispatch(
                    com.together.newverse.ui.state.BuySellerAction.DismissMarketPicker
                )
            }
        )
    }
}

/**
 * Format order date key (yyyyMMdd) into a readable format for subtitle
 * e.g., "20251127" -> "Do. 27.11."
 * Uses kotlinx.datetime which works on all Android API levels.
 */
private fun formatOrderDateForSubtitle(dateKey: String): String {
    return try {
        if (dateKey.length != 8) return dateKey

        val year = dateKey.substring(0, 4).toInt()
        val month = dateKey.substring(4, 6).toInt()
        val day = dateKey.substring(6, 8).toInt()

        // Calculate day of week manually (no external library needed)
        // Using Zeller's congruence algorithm
        val adjustedMonth = if (month < 3) month + 12 else month
        val adjustedYear = if (month < 3) year - 1 else year
        val q = day
        val k = adjustedYear % 100
        val j = adjustedYear / 100
        val h = (q + (13 * (adjustedMonth + 1)) / 5 + k + k / 4 + j / 4 - 2 * j) % 7
        val dayOfWeekIndex = ((h + 5) % 7) // 0 = Monday, 6 = Sunday

        val dayOfWeek = when (dayOfWeekIndex) {
            0 -> "Mo"
            1 -> "Di"
            2 -> "Mi"
            3 -> "Do"
            4 -> "Fr"
            5 -> "Sa"
            6 -> "So"
            else -> ""
        }

        "$dayOfWeek. $day.$month."
    } catch (e: Exception) {
        dateKey
    }
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
fun PreviewCompose(){
    NewverseTheme {
        QuickMessageInput(
            prompt = "",
            onSend = {},
            onDismiss = {}
        )
    }
}
