package com.together.newverse.ui.state

import androidx.lifecycle.viewModelScope
import com.together.newverse.data.config.AnnouncementDismissalStorage
import com.together.newverse.data.config.OrderReminderStorage
import com.together.newverse.data.config.PendingInviteTokenStorage
import com.together.newverse.domain.config.MutableSellerConfig
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.reminder.OrderReminderScheduler
import com.together.newverse.domain.repository.ArticleRepository
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.BasketRepository
import com.together.newverse.domain.repository.BuyerContactRepository
import com.together.newverse.domain.repository.InvitationRepository
import com.together.newverse.domain.repository.MarketRepository
import com.together.newverse.domain.repository.MessageRepository
import com.together.newverse.domain.repository.OrderRepository
import com.together.newverse.domain.repository.ProfileRepository
import com.together.newverse.domain.repository.SellerEventRepository
import com.together.newverse.domain.repository.SellerInboxRepository
import com.together.newverse.domain.repository.SellerUiActionRepository
import com.together.newverse.ui.state.buy.clearPendingNavigation
import com.together.newverse.ui.state.buy.clearPromptError
import com.together.newverse.ui.state.buy.closeDrawer
import com.together.newverse.ui.state.buy.collapseHomeAnnouncement
import com.together.newverse.ui.state.buy.collapsePrompt
import com.together.newverse.ui.state.buy.confirmDemoOrder
import com.together.newverse.ui.state.buy.confirmDraftOverwrite
import com.together.newverse.ui.state.buy.continueAsGuest
import com.together.newverse.ui.state.buy.discardAndLoadHistoryOrder
import com.together.newverse.ui.state.buy.discardDemoOrder
import com.together.newverse.ui.state.buy.dismissDraftOverwrite
import com.together.newverse.ui.state.buy.dismissRow
import com.together.newverse.ui.state.buy.expandRow
import com.together.newverse.ui.state.buy.handleAccountAction
import com.together.newverse.ui.state.buy.handleBasketScreenAction
import com.together.newverse.ui.state.buy.handleMainScreenAction
import com.together.newverse.ui.state.buy.handleReminderAction
import com.together.newverse.ui.state.buy.handleSellerAction
import com.together.newverse.ui.state.buy.hideBottomSheet
import com.together.newverse.ui.state.buy.hideDialogInState
import com.together.newverse.ui.state.buy.hideHistoryMergeDialog
import com.together.newverse.ui.state.buy.hidePasswordResetDialog
import com.together.newverse.ui.state.buy.hideSnackBar
import com.together.newverse.ui.state.buy.initializeApp
import com.together.newverse.ui.state.buy.initializeBasketScreen
import com.together.newverse.ui.state.buy.loadCustomerProfile
import com.together.newverse.ui.state.buy.loadDismissedAnnouncements
import com.together.newverse.ui.state.buy.loadOrderHistory
import com.together.newverse.ui.state.buy.loadProfile
import com.together.newverse.ui.state.buy.loadReminderSettings
import com.together.newverse.ui.state.buy.login
import com.together.newverse.ui.state.buy.loginWithApple
import com.together.newverse.ui.state.buy.loginWithGoogle
import com.together.newverse.ui.state.buy.loginWithTwitter
import com.together.newverse.ui.state.buy.logout
import com.together.newverse.ui.state.buy.mergeHistoryOrder
import com.together.newverse.ui.state.buy.navigateBack
import com.together.newverse.ui.state.buy.navigateTo
import com.together.newverse.ui.state.buy.notePublishedActionUsed
import com.together.newverse.ui.state.buy.notifyProfileFulfilmentDiffersFromOrder
import com.together.newverse.ui.state.buy.observeAppleSignInCompletion
import com.together.newverse.ui.state.buy.observeAuthStateChanges
import com.together.newverse.ui.state.buy.observeGoogleSignInCompletion
import com.together.newverse.ui.state.buy.observeMainScreenBasket
import com.together.newverse.ui.state.buy.observeMainScreenBuyerProfile
import com.together.newverse.ui.state.buy.observeOpenBasketRemotely
import com.together.newverse.ui.state.buy.observePendingInvitations
import com.together.newverse.ui.state.buy.observeReminderSchedule
import com.together.newverse.ui.state.buy.observeSellerContacts
import com.together.newverse.ui.state.buy.openDrawer
import com.together.newverse.ui.state.buy.refreshCustomerProfile
import com.together.newverse.ui.state.buy.register
import com.together.newverse.ui.state.buy.restoreRow
import com.together.newverse.ui.state.buy.reuseHistoryOrder
import com.together.newverse.ui.state.buy.saveBuyerProfile
import com.together.newverse.ui.state.buy.sendChoice
import com.together.newverse.ui.state.buy.sendPasswordResetEmail
import com.together.newverse.ui.state.buy.sendPrompt
import com.together.newverse.ui.state.buy.setAuthError
import com.together.newverse.ui.state.buy.setAuthMode
import com.together.newverse.ui.state.buy.setRefreshingInState
import com.together.newverse.ui.state.buy.showBottomSheet
import com.together.newverse.ui.state.buy.showDialogInState
import com.together.newverse.ui.state.buy.showPasswordResetDialog
import com.together.newverse.ui.state.buy.showSnackBar
import com.together.newverse.ui.state.core.AuthFlowCoordinator
import com.together.newverse.ui.state.core.BaseAppViewModel
import com.together.newverse.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.snackbar_added_to_basket
import org.jetbrains.compose.resources.getString

private const val TAG = "BuyVM"

/**
 * Buy flavor ViewModel - Extension-Based Architecture
 *
 * Core ViewModel for the buyer/customer app implementing a Redux-like pattern.
 * Uses BuyAppState (flattened, buyer-only state) instead of the legacy UnifiedAppState.
 * Extends BaseAppViewModel for auth-driven state management via AuthFlowCoordinator.
 *
 * Domain logic is organized using Kotlin extension functions in the buy/ package.
 */
class BuyAppViewModel(
    internal val articleRepository: ArticleRepository,
    internal val orderRepository: OrderRepository,
    internal val profileRepository: ProfileRepository,
    authRepository: AuthRepository,
    internal val basketRepository: BasketRepository,
    internal val sellerConfig: MutableSellerConfig,
    internal val pendingTokenStorage: PendingInviteTokenStorage? = null,
    internal val invitationRepository: InvitationRepository? = null,
    internal val messageRepository: MessageRepository? = null,
    internal val buyerContactRepository: BuyerContactRepository? = null,
    internal val sellerEventRepository: SellerEventRepository? = null,
    internal val orderReminderStorage: OrderReminderStorage? = null,
    internal val orderReminderScheduler: OrderReminderScheduler? = null,
    /** Optional so the existing tests, which do not care about markets, keep their shape. */
    internal val marketRepository: MarketRepository? = null,
    /** Optional for the same reason; absent simply means no published buttons. */
    internal val sellerUiActionRepository: SellerUiActionRepository? = null,
    /**
     * Optional like the rest; absent means nothing is remembered as dismissed, so a
     * published announcement simply keeps showing. A test that does not care about
     * announcements does not have to supply storage.
     */
    internal val announcementDismissalStorage: AnnouncementDismissalStorage? = null,
    /**
     * Where a message typed into a published box goes. Optional like the rest; absent
     * means a box the seller published cannot be sent from, which the field says
     * rather than failing silently.
     */
    internal val sellerInboxRepository: SellerInboxRepository? = null,
    /** The home the seller composed (Phase 5). Absent: the bundled home. */
    internal val homeScreenSource: com.together.newverse.data.ui.HomeScreenSource? = null
) : BaseAppViewModel<BuyAppState, BuyAction>(authRepository) {

    /**
     * Internal state exposed for extension functions.
     */
    override val _state = MutableStateFlow(BuyAppState(
        connectedSellerId = sellerConfig.sellerId
        // accessStatus defaults to NONE → isDemoMode = true until Firebase confirms APPROVED
    ))
    override val state: StateFlow<BuyAppState> = _state.asStateFlow()

    /**
     * Expose authCoordinator for extension functions.
     * Extension functions can use this to observe auth state changes.
     */
    internal val authFlowCoordinator: AuthFlowCoordinator
        get() = authCoordinator

    /**
     * Expose viewModelScope for extension functions.
     * Needed for Flow operators like stateIn().
     */
    internal val scope: kotlinx.coroutines.CoroutineScope
        get() = viewModelScope

    internal var draftSaveJob: Job? = null

    /** The catalogue listener; replaced, not added to, when the catalogue is loaded again. */
    internal var articlesJob: Job? = null

    init {
        Log.d(TAG) { "init: START" }

        // Initialize auth coordinator from base class
        Log.d(TAG) { "init: Calling initializeAuthCoordinator()..." }
        initializeAuthCoordinator()
        Log.d(TAG) { "init: initializeAuthCoordinator() returned" }

        // Observe auth state changes and sync to BuyAppState
        Log.d(TAG) { "init: Calling observeAuthStateChanges()..." }
        observeAuthStateChanges()
        Log.d(TAG) { "init: observeAuthStateChanges() returned" }

        // Observe Apple Sign-In completion to force-refresh auth state on iOS
        observeAppleSignInCompletion()

        // The seller's home, live: a reordered or hidden section shows while the
        // buyer looks, as a published button does.
        if (homeScreenSource == null) Log.w(TAG) { "no HomeScreenSource: the bundled home only" }
        homeScreenSource?.let { source ->
            source.start()
            viewModelScope.launch {
                source.spec.collect { spec ->
                    Log.d(TAG) { "homeSpec: ${spec?.sections?.size ?: "bundled"}" }
                    _state.update { it.copy(homeSpec = spec) }
                }
            }
        }

        // Keep the seller's contact channels current for as long as the app runs.
        // Keyed off the connected seller, so it needs no prompting on connect.
        observeSellerContacts()

        // Read the order-reminder settings and re-arm the background work. Done here
        // rather than when the profile screen opens: a buyer who never visits that
        // screen must still be reminded, and the system can drop pending work.
        loadReminderSettings()
        // ...and keep the reminder on the buyer's own market's week, not Thursday's.
        observeReminderSchedule()

        // Observe Google Sign-In completion (iOS path: token emitted by GoogleSignInState)
        observeGoogleSignInCompletion()

        // Initialize app on startup
        Log.d(TAG) { "init: Calling initializeApp()..." }
        initializeApp()
        Log.d(TAG) { "init: initializeApp() returned" }

        // Initialize MainScreen observers
        Log.d(TAG) { "init: Setting up MainScreen observers..." }
        observeMainScreenBasket()
        observeMainScreenBuyerProfile()

        // Initialize BasketScreen observers
        Log.d(TAG) { "init: Setting up BasketScreen observers..." }
        initializeBasketScreen()

        // The basket the buyer has open on their other device is the same basket.
        // Started here and left running: what it watches is keyed off the open
        // order, so opening, closing and switching one are all the same event.
        observeOpenBasketRemotely()

        // Observe pending invitations
        Log.d(TAG) { "init: Setting up invitation observer..." }
        observePendingInvitations()

        // Observe unread message count
        Log.d(TAG) { "init: Setting up unread messages observer..." }
        observeUnreadMessages()

        // Read once, here, rather than at render time: the home title must not touch
        // the disk on every recomposition, and an announcement the buyer closed on a
        // previous launch must not flash up before the read lands.
        loadDismissedAnnouncements()

        Log.d(TAG) { "init: END" }
        // Load MainScreen articles after auth is ready (handled by observeAuthStateChanges)
    }

    // ===== Public Action Handlers =====

    /**
     * Main action dispatcher - all UI actions go through here
     */
    override fun dispatch(action: BuyAction) {
        when (action) {
            // Navigation actions
            is BuyNavigationAction -> handleNavigationAction(action)

            // User actions
            is BuyUserAction -> handleUserAction(action)

            // Product actions
            is BuyProductAction -> handleProductAction(action)

            // Basket actions
            is BuyBasketAction -> handleBasketAction(action)

            // Order actions
            is BuyOrderAction -> handleOrderAction(action)

            // UI actions
            is BuyUiAction -> handleUiAction(action)

            // Profile actions
            is BuyProfileAction -> handleProfileAction(action)

            is BuyReminderAction -> handleReminderAction(action)

            // Main Screen actions
            is BuyMainScreenAction -> handleMainScreenAction(action)

            // Basket Screen actions (checkout/order workflow)
            is BuyBasketScreenAction -> handleBasketScreenAction(action)

            // Account management actions (guest linking, logout warning, etc.)
            is BuyAccountAction -> handleAccountAction(action)

            // Seller connection actions
            is BuySellerAction -> handleSellerAction(action)

            // Messaging actions
            is BuyMessagingAction -> handleMessagingAction(action)
        }
    }

    // ===== Action Handlers =====

    private fun handleNavigationAction(action: BuyNavigationAction) {
        when (action) {
            is BuyNavigationAction.NavigateTo -> navigateTo(action.route)
            is BuyNavigationAction.NavigateBack -> navigateBack()
            is BuyNavigationAction.OpenDrawer -> openDrawer()
            is BuyNavigationAction.CloseDrawer -> closeDrawer()
            is BuyNavigationAction.ClearPendingNavigation -> clearPendingNavigation()
            is BuyNavigationAction.NavigationToBasketHandled -> _state.update { it.copy(navigateToBasketAsTopLevel = false) }
            is BuyNavigationAction.TriggerScrollToAccessInProfile -> _state.update { it.copy(triggerScrollToAccessInProfile = true) }
            is BuyNavigationAction.ScrollToAccessInProfileHandled -> _state.update { it.copy(triggerScrollToAccessInProfile = false) }
        }
    }

    private fun handleUserAction(action: BuyUserAction) {
        when (action) {
            is BuyUserAction.Login -> login(action.email, action.password)
            is BuyUserAction.LoginWithGoogle -> loginWithGoogle()
            is BuyUserAction.LoginWithTwitter -> loginWithTwitter()
            is BuyUserAction.LoginWithApple -> loginWithApple()
            is BuyUserAction.Logout -> logout()
            is BuyUserAction.ContinueAsGuest -> continueAsGuest()
            is BuyUserAction.Register -> register(action.email, action.password, action.name)
            is BuyUserAction.UpdateProfile -> { /* Not implemented */ }
            is BuyUserAction.RequestPasswordReset -> sendPasswordResetEmail(action.email)
        }
    }

    private fun handleProductAction(action: BuyProductAction) {
        when (action) {
            is BuyProductAction.LoadProducts -> loadProducts()
            is BuyProductAction.RefreshProducts -> refreshProducts()
            is BuyProductAction.SelectProduct -> selectProduct(action.product)
            is BuyProductAction.ViewProductDetail -> { /* Not implemented */ }
        }
    }

    private fun handleBasketAction(action: BuyBasketAction) {
        when (action) {
            is BuyBasketAction.AddToBasket -> addToBasket(action.product, action.quantity)
            is BuyBasketAction.RemoveFromBasket -> removeFromBasket(action.productId)
            is BuyBasketAction.UpdateQuantity -> updateBasketQuantity(action.productId, action.quantity)
            is BuyBasketAction.ClearBasket -> clearBasket()
            is BuyBasketAction.ApplyPromoCode -> { /* Not implemented */ }
            is BuyBasketAction.StartCheckout -> { /* Use basketScreenCheckout() instead */ }
        }
    }

    private fun handleOrderAction(action: BuyOrderAction) {
        when (action) {
            is BuyOrderAction.LoadOrders -> { /* Use loadOrderHistory() instead */ }
            is BuyOrderAction.ViewOrderDetail -> { /* Not implemented */ }
            is BuyOrderAction.PlaceOrder -> { /* Use basketScreenCheckout() instead */ }
            is BuyOrderAction.CancelOrder -> { /* Use basketScreenCancelOrder() instead */ }
        }
    }

    private fun handleUiAction(action: BuyUiAction) {
        when (action) {
            is BuyUiAction.CollapseHomeAnnouncement -> collapseHomeAnnouncement()
            is BuyUiAction.CollapsePrompt -> collapsePrompt(action.location)
            is BuyUiAction.ExpandRow -> expandRow(action.location)
            is BuyUiAction.DismissRow -> dismissRow(action.location)
            is BuyUiAction.RestoreRow -> restoreRow(action.dismissalKey)
            is BuyUiAction.SendPrompt -> sendPrompt(action.location, action.text)
            is BuyUiAction.SendChoice -> sendChoice(action.location, action.selections)
            is BuyUiAction.ClearPromptError -> clearPromptError()
            is BuyUiAction.NotePublishedActionUsed -> notePublishedActionUsed(action.action)
            // The extensions on this class, which write `state.ui.snackbar` -- what
            // AppScaffold actually observes. The base class's helpers are spelled with
            // a small b and write `globalUiState`, which nothing in this flavor reads:
            // a snackbar shown through them never appeared, and a hide through them
            // never cleared the one on screen. A stuck snackbar then swallowed the
            // *next* identical message, because the scaffold's effect keys on the
            // value and SnackbarState is a data class -- which is how a second "thank
            // you" from the choice picker went missing.
            is BuyUiAction.ShowSnackbar -> showSnackBar(action.message, action.type)
            is BuyUiAction.HideSnackbar -> hideSnackBar()
            // `...InState` for the same reason, and renamed rather than imported: the
            // base class's `showDialog`, `hideDialog` and `setRefreshing` are members,
            // and a member beats an extension of the same name whatever is imported,
            // so these three wrote `globalUiState` however they were spelled here. A
            // dialog or a spinner asked for through an action never reached the UI,
            // and nothing could warn about it. The bottom-sheet pair has no namesake
            // on the base class, so it was always resolving to the extension.
            is BuyUiAction.ShowDialog -> showDialogInState(action.dialog)
            is BuyUiAction.HideDialog -> hideDialogInState()
            is BuyUiAction.ShowBottomSheet -> showBottomSheet(action.sheet)
            is BuyUiAction.HideBottomSheet -> hideBottomSheet()
            is BuyUiAction.SetRefreshing -> setRefreshingInState(action.isRefreshing)
            is BuyUiAction.ShowPasswordResetDialog -> showPasswordResetDialog()
            is BuyUiAction.HidePasswordResetDialog -> hidePasswordResetDialog()
            is BuyUiAction.SetAuthMode -> setAuthMode(action.mode)
            is BuyUiAction.SetAuthError -> setAuthError(action.error)
        }
    }

    private fun handleProfileAction(action: BuyProfileAction) {
        when (action) {
            is BuyProfileAction.LoadProfile -> loadProfile()
            is BuyProfileAction.UpdateProfileField -> { /* Not implemented */ }
            is BuyProfileAction.SaveProfile -> { /* Use saveBuyerProfile() instead */ }
            is BuyProfileAction.CancelProfileEdit -> { /* Not implemented */ }
            is BuyProfileAction.LoadCustomerProfile -> loadCustomerProfile()
            is BuyProfileAction.LoadOrderHistory -> loadOrderHistory()
            is BuyProfileAction.RefreshCustomerProfile -> refreshCustomerProfile()
                                                is BuyProfileAction.SaveBuyerProfile -> saveBuyerProfile(action.displayName, action.email, action.phone)
            is BuyProfileAction.ReuseHistoryOrder -> reuseHistoryOrder(action.order)
            is BuyProfileAction.ConfirmDraftOverwrite -> confirmDraftOverwrite()
            is BuyProfileAction.DismissDraftOverwrite -> dismissDraftOverwrite()
            is BuyProfileAction.ConfirmDemoOrder -> confirmDemoOrder(action.order)
            is BuyProfileAction.DiscardDemoOrder -> discardDemoOrder(action.order)
            is BuyProfileAction.MergeHistoryOrder -> mergeHistoryOrder()
            is BuyProfileAction.DiscardAndLoadHistoryOrder -> discardAndLoadHistoryOrder()
            is BuyProfileAction.FulfilmentPreferenceSaved ->
                notifyProfileFulfilmentDiffersFromOrder(
                    if (action.isSelfPickup) com.together.newverse.domain.model.Fulfilment.PICKUP
                    else com.together.newverse.domain.model.Fulfilment.DELIVERY
                )
            is BuyProfileAction.HideHistoryMergeDialog -> hideHistoryMergeDialog()
        }
    }

    internal fun loadProducts() {
        // Only load if authenticated
        if (!isAuthenticated()) {
            Log.d(TAG) { "loadProducts: Skipping - not authenticated" }
            return
        }

        viewModelScope.launch {
            Log.d(TAG) { "loadProducts: START" }

            // Update loading state
            _state.update { current ->
                current.copy(
                    products = current.products.copy(isLoading = true, error = null)
                )
            }

            Log.d(TAG) { "loadProducts: Set loading state to true" }

            val sellerId = sellerConfig.sellerId
            Log.d(TAG) { "loadProducts: Calling articleRepository.getArticles(sellerId='$sellerId')" }

            articleRepository.getArticles(sellerId)
                .catch { e ->
                    Log.e(TAG) { "loadProducts: ERROR - ${e.message}" }
                    e.printStackTrace()
                    _state.update { current ->
                        current.copy(
                            products = current.products.copy(
                                isLoading = false,
                                error = ErrorState(
                                    message = e.message ?: "Failed to load products",
                                    type = ErrorType.NETWORK
                                )
                            )
                        )
                    }
                }
                .collect { article ->
                    Log.d(TAG) { "loadProducts: Received article event - mode=${article.mode}, id=${article.id}, name=${article.productName}" }

                    _state.update { current ->
                        val currentProducts = current.products.items.toMutableList()
                        val beforeCount = currentProducts.size

                        when (article.mode) {
                            Article.MODE_ADDED -> {
                                val existingIndex = currentProducts.indexOfFirst { it.id == article.id }
                                if (existingIndex >= 0) {
                                    currentProducts[existingIndex] = article
                                    Log.d(TAG) { "loadProducts: UPDATED existing article '${article.productName}' at index $existingIndex" }
                                } else {
                                    currentProducts.add(article)
                                    Log.d(TAG) { "loadProducts: ADDED article '${article.productName}' (id=${article.id})" }
                                }
                            }
                            Article.MODE_CHANGED -> {
                                val index = currentProducts.indexOfFirst { it.id == article.id }
                                if (index >= 0) {
                                    currentProducts[index] = article
                                    Log.d(TAG) { "loadProducts: CHANGED article '${article.productName}' at index $index, available=${article.available}" }
                                } else {
                                    currentProducts.add(article)
                                    Log.d(TAG) { "loadProducts: CHANGED but not found, ADDED article '${article.productName}' (id=${article.id}), available=${article.available}" }
                                }
                            }
                            Article.MODE_REMOVED -> {
                                currentProducts.removeAll { it.id == article.id }
                                Log.d(TAG) { "loadProducts: REMOVED article '${article.productName}' (id=${article.id})" }
                            }
                        }

                        val afterCount = currentProducts.size
                        Log.d(TAG) { "loadProducts: Product count: $beforeCount → $afterCount" }

                        current.copy(
                            products = current.products.copy(
                                isLoading = false,
                                items = currentProducts,
                                error = null
                            )
                        )
                    }
                }
        }
    }

    private fun refreshProducts() {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(isRefreshing = true)
            )
        }
        loadProducts()
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(isRefreshing = false)
            )
        }
    }

    private fun selectProduct(product: Article) {
        _state.update { current ->
            current.copy(
                products = current.products.copy(selectedItem = product)
            )
        }
    }

    private fun addToBasket(product: Article, quantity: Double) {
        val resolved = _state.value.priceOf(product)
        _state.update { current ->
            val currentItems = current.basket.items.toMutableList()
            val existingIndex = currentItems.indexOfFirst { it.id == product.id || it.productId == product.id }

            if (existingIndex >= 0) {
                val existingItem = currentItems[existingIndex]
                currentItems[existingIndex] = existingItem.copy(
                    amountCount = existingItem.amountCount + quantity
                )
            } else {
                currentItems.add(
                    OrderedProduct(
                        productId = product.id,
                        productName = product.productName,
                        price = resolved.gross,
                        basePrice = resolved.base,
                        priceComponents = resolved.components,
                        amountCount = quantity,
                        piecesCount = quantity.toInt()
                    )
                )
            }

            val newTotal = currentItems.sumOf { it.price * it.amountCount }
            val newCount = currentItems.sumOf { it.piecesCount }

            current.copy(
                basket = current.basket.copy(
                    items = currentItems,
                    totalAmount = newTotal,
                    itemCount = newCount
                )
            )
        }

        viewModelScope.launch {
            showSnackbar(getString(Res.string.snackbar_added_to_basket), SnackbarType.SUCCESS)
        }
    }

    private fun removeFromBasket(productId: String) {
        _state.update { current ->
            val newItems = current.basket.items.filter { it.id != productId && it.productId != productId }
            val newTotal = newItems.sumOf { it.price * it.amountCount }
            val newCount = newItems.sumOf { it.piecesCount }

            current.copy(
                basket = current.basket.copy(
                    items = newItems,
                    totalAmount = newTotal,
                    itemCount = newCount
                )
            )
        }
    }

    private fun updateBasketQuantity(productId: String, quantity: Double) {
        _state.update { current ->
            val newItems = current.basket.items.map { item ->
                if (item.id == productId || item.productId == productId) {
                    item.copy(amountCount = quantity, piecesCount = quantity.toInt())
                } else item
            }
            val newTotal = newItems.sumOf { it.price * it.amountCount }
            val newCount = newItems.sumOf { it.piecesCount }

            current.copy(
                basket = current.basket.copy(
                    items = newItems,
                    totalAmount = newTotal,
                    itemCount = newCount
                )
            )
        }
    }

    private fun clearBasket() {
        _state.update { current ->
            current.copy(
                basket = BasketState()
            )
        }
    }

    // Override interface methods - kept in core ViewModel (not extracted)
    fun resetGoogleSignInTrigger() {
        Log.d(TAG) { "resetGoogleSignInTrigger: Resetting trigger" }
        _state.update { current ->
            current.copy(triggerGoogleSignIn = false)
        }
    }

    fun resetTwitterSignInTrigger() {
        Log.d(TAG) { "resetTwitterSignInTrigger: Resetting trigger" }
        _state.update { current ->
            current.copy(triggerTwitterSignIn = false)
        }
    }

    fun resetAppleSignInTrigger() {
        Log.d(TAG) { "resetAppleSignInTrigger: Resetting trigger" }
        _state.update { current ->
            current.copy(triggerAppleSignIn = false)
        }
    }

    fun resetGoogleSignOutTrigger() {
        _state.update { current ->
            current.copy(triggerGoogleSignOut = false)
        }
    }

    // ===== Messaging =====

    private fun handleMessagingAction(action: BuyMessagingAction) {
        when (action) {
            is BuyMessagingAction.LoadConversations -> { /* handled by screen-level VM */ }
            is BuyMessagingAction.OpenConversation -> { /* handled by navigation */ }
            is BuyMessagingAction.AddBuyerContact -> addBuyerContact(action.buyerId, action.name)
        }
    }

    private fun addBuyerContact(buyerId: String, name: String) {
        val repo = buyerContactRepository ?: return
        val currentUserId = (state.value.user as? UserState.LoggedIn)?.id ?: return

        viewModelScope.launch {
            repo.addContact(
                buyerId = currentUserId,
                contact = com.together.newverse.domain.model.BuyerContact(
                    userId = buyerId,
                    displayName = name,
                    addedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
                )
            )
        }
    }

    private fun observeUnreadMessages() {
        val repo = messageRepository ?: return
        viewModelScope.launch {
            // Wait for auth before observing
            authFlowCoordinator.authState.collect { authState ->
                if (authState is com.together.newverse.ui.state.core.AuthState.Authenticated) {
                    repo.observeUnreadCount(authState.userId)
                        .catch { e -> Log.e(TAG) { "Failed to observe unread count: ${e.message}" } }
                        .collect { count ->
                            _state.update { it.copy(unreadMessageCount = count) }
                        }
                }
            }
        }
    }

}
