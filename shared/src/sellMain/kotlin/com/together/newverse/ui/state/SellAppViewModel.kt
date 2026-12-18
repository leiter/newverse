package com.together.newverse.ui.state

import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.availability.AvailabilityPublisher
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.ProfileRepository
import com.together.newverse.ui.navigation.NavRoutes
import com.together.newverse.ui.state.core.AuthState
import com.together.newverse.ui.state.core.BaseAppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.getString
import com.together.newverse.util.Log


private const val TAG = "SellVM"

/**
 * Sell flavor ViewModel managing all app state for seller/vendor app.
 *
 * Uses SellAppState (flattened, seller-only state) with SellAction types.
 * Extends BaseAppViewModel for auth-driven state management via AuthFlowCoordinator.
 */
class SellAppViewModel(
    authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    /**
     * Started here because this is the longest-lived thing in the sell app that is
     * not a screen: the public catalogue has to be corrected whenever a buyer orders
     * against a gated article, which is not an event any screen is watching for. It
     * is given the whole app's life rather than a screen's. Null in tests that are
     * not about the catalogue.
     * See `doc/design/derived-price-and-availability.md` § 3.
     */
    private val availabilityPublisher: AvailabilityPublisher? = null
) : BaseAppViewModel<SellAppState, SellAction>(authRepository) {

    override val _state = MutableStateFlow(SellAppState())
    override val state: StateFlow<SellAppState> = _state.asStateFlow()

    // Pending import content - stored in ViewModel to survive configuration changes
    private val _pendingImportContent = MutableStateFlow<String?>(null)
    val pendingImportContent: StateFlow<String?> = _pendingImportContent.asStateFlow()

    fun setPendingImportContent(content: String?) {
        _pendingImportContent.value = content
    }

    // The XML parts of a picked price list spreadsheet, awaiting the allergen reader.
    // Held here for the same reason as the import content: the pick outlives a rotation.
    private val _pendingAllergenSheet = MutableStateFlow<Map<String, String>?>(null)
    val pendingAllergenSheet: StateFlow<Map<String, String>?> = _pendingAllergenSheet.asStateFlow()

    fun setPendingAllergenSheet(parts: Map<String, String>?) {
        _pendingAllergenSheet.value = parts
    }

    // Product search. The field lives in the top bar and the list it filters lives in
    // a nav destination, so neither owns this: a `viewModel { }` resolved inside a
    // composable(…) block is scoped to that back stack entry and would hand the two
    // of them different instances. It sits here, where both already share one, and
    // survives configuration changes for free.
    //
    // One state per searchable list, not one for the app. See [SearchScope].
    private val searchStates: Map<SearchScope, MutableStateFlow<SellerSearch>> =
        SearchScope.entries.associateWith { MutableStateFlow(SellerSearch()) }

    // Read-only views, built once: `asStateFlow()` makes a new wrapper per call, and
    // handing composition a different instance on every recomposition would restart
    // the collection each time.
    private val searchFlows: Map<SearchScope, StateFlow<SellerSearch>> =
        searchStates.mapValues { (_, state) -> state.asStateFlow() }

    /** The search state of one list. Stable across recompositions. */
    fun search(scope: SearchScope): StateFlow<SellerSearch> = searchFlows.getValue(scope)

    fun setSearchQuery(scope: SearchScope, query: String) {
        searchStates.getValue(scope).update { it.copy(query = query) }
    }

    fun setSelectedCategory(scope: SearchScope, category: String?) {
        searchStates.getValue(scope).update { it.copy(category = category) }
    }

    /**
     * Collapsing clears both the query and the category chip.
     *
     * Leaving them set would hide most of the catalog behind a magnifier icon with
     * nothing on screen to say why the list is short — the seller's own articles
     * simply appear to be missing. Expanding starts clean for the same reason.
     *
     * Only the scope being toggled is touched: the other list's query is its own and
     * is none of this one's business.
     */
    fun toggleSearch(scope: SearchScope) {
        searchStates.getValue(scope).update { current ->
            if (current.expanded) SellerSearch() else current.copy(expanded = true)
        }
    }

    /**
     * Expand without the toggle, for a selection mode starting.
     *
     * A selection mode is the seller going looking for particular articles, so the
     * field is offered rather than waited for -- in that mode it is drawn by the
     * screen, under the top bar, because the bar's title is busy saying which mode is
     * running. Starts clean for the same reason [toggleSearch] does.
     */
    fun expandSearch(scope: SearchScope) {
        searchStates.getValue(scope).update { current ->
            if (current.expanded) current else SellerSearch(expanded = true)
        }
    }

    /** Collapse without the toggle, for a back press or leaving the screen. */
    fun collapseSearch(scope: SearchScope) {
        searchStates.getValue(scope).update { current ->
            if (current.expanded) SellerSearch() else current
        }
    }

    init {
        Log.d(TAG) { "init: START" }

        // Initialize auth coordinator from base class
        Log.d(TAG) { "init: Calling initializeAuthCoordinator()..." }
        initializeAuthCoordinator()
        Log.d(TAG) { "init: initializeAuthCoordinator() returned" }

        // Observe auth state changes and sync to SellAppState
        Log.d(TAG) { "init: Calling observeAuthStateChanges()..." }
        observeAuthStateChanges()
        Log.d(TAG) { "init: observeAuthStateChanges() returned" }

        // Initialize app on startup
        Log.d(TAG) { "init: Calling initializeApp()..." }
        initializeApp()

        // Watches for itself which seller is signed in, so it needs no auth state
        // from here and survives a sign-out and a sign-in as someone else.
        availabilityPublisher?.start()
        Log.d(TAG) { "init: END" }
    }

    /**
     * Stopped, not released: this ViewModel is per Activity while the publisher is a
     * Koin `single` that outlives it, so the next Activity's ViewModel starts the same
     * instance again. Releasing it here left it unable to restart for the rest of the
     * process.
     */
    override fun onCleared() {
        availabilityPublisher?.stop()
        super.onCleared()
    }

    /**
     * Observes AuthFlowCoordinator's auth state and syncs to SellAppState.
     * This bridges the new AuthState to the existing UserState for backward compatibility.
     */
    private fun observeAuthStateChanges() {
        Log.d(TAG) { "observeAuthStateChanges: Setting up auth state collection" }
        viewModelScope.launch {
            Log.d(TAG) { "observeAuthStateChanges: Coroutine started, collecting authState..." }
            authCoordinator.authState.collect { authState ->
                Log.d(TAG) { "observeAuthStateChanges: Collected authState=$authState" }
                _state.update { current ->
                    current.copy(
                        user = authState.toUserState(),
                        requiresLogin = authState !is AuthState.Authenticated,
                        meta = when (authState) {
                            is AuthState.Initializing -> {
                                Log.d(TAG) { "observeAuthStateChanges: Setting meta to Initializing/CheckingAuth" }
                                current.meta.copy(
                                    isInitializing = true,
                                    initializationStep = InitializationStep.CheckingAuth
                                )
                            }
                            is AuthState.NotAuthenticated -> {
                                Log.d(TAG) { "observeAuthStateChanges: Setting meta to NotAuthenticated/Complete" }
                                current.meta.copy(
                                    isInitializing = false,
                                    isInitialized = true,
                                    initializationStep = InitializationStep.Complete
                                )
                            }
                            is AuthState.Authenticated -> {
                                Log.d(TAG) { "observeAuthStateChanges: Setting meta to Authenticated/Complete" }
                                observeAccessRequestCount(authState.userId)
                                refreshPasswordProvider()
                                current.meta.copy(
                                    isInitializing = false,
                                    isInitialized = true,
                                    initializationStep = InitializationStep.Complete
                                )
                            }
                        }
                    )
                }

            }
        }
    }

    /**
     * Converts AuthState to UserState for backward compatibility with existing UI.
     */
    private fun AuthState.toUserState(): UserState = when (this) {
        is AuthState.Initializing -> UserState.Loading
        is AuthState.NotAuthenticated -> UserState.Guest
        is AuthState.Authenticated -> UserState.LoggedIn(
            id = userId,
            name = displayName ?: "",
            email = email ?: "",
            role = UserRole.SELLER,
            profileImageUrl = photoUrl
        )
    }

    /**
     * Whether the signed-in seller has a password at all.
     *
     * `getProviderIds` returns an empty list when it cannot tell, which would
     * hide the button on a password account; so an empty reading is treated as
     * "offer it" and the repository refuses later if there really is no
     * password. Better a dialog that reports the truth than a button that
     * silently is not there.
     */
    private fun refreshPasswordProvider() {
        viewModelScope.launch {
            val providers = authRepository.getProviderIds()
            val hasPassword = providers.isEmpty() || providers.contains("password")
            _state.update { it.copy(canChangePassword = hasPassword) }
        }
    }

    private var accessRequestJob: kotlinx.coroutines.Job? = null

    private fun observeAccessRequestCount(sellerId: String) {
        accessRequestJob?.cancel()
        accessRequestJob = viewModelScope.launch {
            profileRepository.observeAccessRequests(sellerId)
                .catch { e -> Log.e(TAG) { "observeAccessRequestCount error: ${e.message}" } }
                .collect { requests ->
                    _state.update { it.copy(pendingAccessRequestCount = requests.size) }
                }
        }
    }

    // ===== Public Action Handlers =====

    override fun dispatch(action: SellAction) {
        when (action) {
            is SellNavigationAction -> handleNavigationAction(action)
            is SellUserAction -> handleUserAction(action)
            is SellOrderAction -> handleOrderAction(action)
            is SellUiAction -> handleUiAction(action)
            is SellProfileAction -> handleProfileAction(action)
            is SellCustomerAction -> { /* Handled by SellerProfileViewModel directly */ }
            is SellInvitationAction -> { /* Handled by SellerProfileViewModel directly */ }
            is SellMessagingAction -> { /* Handled by screen-level ViewModels */ }
        }
    }

    // ===== Action Handlers =====

    private fun handleNavigationAction(action: SellNavigationAction) {
        when (action) {
            is SellNavigationAction.NavigateTo -> navigateTo(action.route)
            is SellNavigationAction.NavigateBack -> navigateBack()
            is SellNavigationAction.OpenDrawer -> openDrawer()
            is SellNavigationAction.CloseDrawer -> closeDrawer()
        }
    }

    private fun handleUserAction(action: SellUserAction) {
        when (action) {
            is SellUserAction.Login -> login(action.email, action.password)
            is SellUserAction.LoginWithGoogle -> loginWithGoogle()
            is SellUserAction.LoginWithTwitter -> loginWithTwitter()
            is SellUserAction.LoginWithApple -> { /* Seller app doesn't support Apple Sign-In */ }
            is SellUserAction.Logout -> logout()
            is SellUserAction.ContinueAsGuest -> { /* Seller app requires login, guest not supported */ }
            is SellUserAction.Register -> register(action.email, action.password, action.name)
            is SellUserAction.UpdateProfile -> { /* Handled by SellerProfileViewModel.saveProfile() */ }
            is SellUserAction.RequestPasswordReset -> sendPasswordResetEmail(action.email)
            is SellUserAction.ShowChangePasswordDialog ->
                // Start clean rather than from whatever a cancelled attempt left.
                _state.update { it.copy(changePassword = ChangePasswordState(visible = true)) }
            is SellUserAction.DismissChangePasswordDialog ->
                _state.update { it.copy(changePassword = it.changePassword.cleared()) }
            is SellUserAction.UpdateChangePasswordCurrent ->
                updateChangePassword { it.copy(currentPassword = action.password, currentPasswordError = null) }
            is SellUserAction.UpdateChangePasswordNew ->
                updateChangePassword { it.copy(newPassword = action.password, newPasswordError = null) }
            is SellUserAction.UpdateChangePasswordConfirm ->
                updateChangePassword { it.copy(confirmPassword = action.password) }
            is SellUserAction.SubmitChangePassword -> submitChangePassword()
        }
    }

    private fun updateChangePassword(transform: (ChangePasswordState) -> ChangePasswordState) {
        _state.update { it.copy(changePassword = transform(it.changePassword)) }
    }

    /**
     * Re-authenticate with the current password, then set the new one.
     *
     * Firebase rejects a password change on a session older than a few minutes,
     * and the seller stays signed in for weeks, so the re-authentication is the
     * normal path rather than a fallback. Keeping the two calls apart also puts
     * a wrong current password under the field it was typed into.
     *
     * None of the three values is logged, at any level. They are secrets.
     */
    private fun submitChangePassword() {
        viewModelScope.launch {
            val fields = _state.value.changePassword

            updateChangePassword {
                it.copy(isSubmitting = true, currentPasswordError = null, newPasswordError = null)
            }

            val reauth = authRepository.reauthenticateWithPassword(fields.currentPassword)
            if (reauth.isFailure) {
                val message = changePasswordError(reauth.exceptionOrNull() ?: Exception())
                Log.w(TAG) { "submitChangePassword: Re-authentication rejected" }
                updateChangePassword { it.copy(isSubmitting = false, currentPasswordError = message) }
                return@launch
            }

            authRepository.updatePassword(fields.newPassword)
                .onSuccess {
                    Log.d(TAG) { "submitChangePassword: Password changed" }
                    // Clear the dialog so the typed passwords do not stay in state.
                    updateChangePassword { it.cleared() }
                    // The password is already changed at this point, so a
                    // confirmation label that cannot be resolved must not turn a
                    // success into a reported failure.
                    runCatching { getString(Res.string.change_password_success) }
                        .onSuccess { showSnackbarInState(it, SnackbarType.SUCCESS) }
                }
                .onFailure { error ->
                    val message = changePasswordError(error)
                    Log.e(TAG) { "submitChangePassword: Setting the new password failed" }
                    updateChangePassword { it.copy(isSubmitting = false, newPasswordError = message) }
                }
        }
    }

    private fun handleOrderAction(action: SellOrderAction) {
        when (action) {
            is SellOrderAction.LoadOrders -> { /* Handled by OrdersViewModel */ }
            is SellOrderAction.ViewOrderDetail -> { /* Handled by navigation */ }
            is SellOrderAction.PlaceOrder -> { /* Not used in seller app */ }
            is SellOrderAction.CancelOrder -> { /* TODO */ }
        }
    }

    private fun handleUiAction(action: SellUiAction) {
        when (action) {
            is SellUiAction.ShowSnackbar -> showSnackbarInState(action.message, action.type)
            is SellUiAction.HideSnackbar -> hideSnackbarInState()
            is SellUiAction.ShowDialog -> showDialogInState(action.dialog)
            is SellUiAction.HideDialog -> hideDialogInState()
            is SellUiAction.ShowBottomSheet -> {
                _state.update { it.copy(ui = it.ui.copy(bottomSheet = action.sheet)) }
            }
            is SellUiAction.HideBottomSheet -> {
                _state.update { it.copy(ui = it.ui.copy(bottomSheet = null)) }
            }
            is SellUiAction.SetRefreshing -> setRefreshingInState(action.isRefreshing)
            is SellUiAction.ShowPasswordResetDialog -> showPasswordResetDialog()
            is SellUiAction.HidePasswordResetDialog -> hidePasswordResetDialog()
            is SellUiAction.SetAuthMode -> { /* Not applicable to seller app - requires login */ }
        }
    }

    private fun handleProfileAction(action: SellProfileAction) {
        when (action) {
            is SellProfileAction.LoadProfile -> { /* Handled by SellerProfileScreen */ }
            is SellProfileAction.UpdateProfileField -> { /* Handled by SellerProfileViewModel */ }
            is SellProfileAction.SaveProfile -> { /* Handled by SellerProfileViewModel.saveProfile() */ }
            is SellProfileAction.CancelProfileEdit -> { /* Handled by SellerProfileViewModel */ }
        }
    }

    // ===== Initialization =====

    private fun initializeApp() {
        viewModelScope.launch {
            try {
                // Only set initializing state if auth hasn't already resolved
                // This prevents overwriting the state if observeAuthStateChanges already updated it
                val currentAuthState = authCoordinator.authState.value
                Log.d(TAG) { "initializeApp: Current auth state = $currentAuthState" }

                if (currentAuthState is AuthState.Initializing) {
                    Log.d(TAG) { "initializeApp: Auth still initializing, setting loading state" }
                    _state.update { it.copy(
                        meta = it.meta.copy(
                            isInitializing = true,
                            initializationStep = InitializationStep.CheckingAuth
                        )
                    )}
                } else {
                    Log.d(TAG) { "initializeApp: Auth already resolved, skipping loading state" }
                }

                // AuthFlowCoordinator handles auth checking automatically
                // observeAuthStateChanges will handle the state transitions
                Log.d(TAG) { "initializeApp: Waiting for auth state..." }

            } catch (e: Exception) {
                Log.e(TAG) { "initializeApp: ERROR - ${e.message}" }
                _state.update { it.copy(
                    meta = it.meta.copy(
                        isInitializing = false,
                        isInitialized = false,
                        initializationStep = InitializationStep.Failed(
                            step = "initialization",
                            message = e.message ?: "Unknown error"
                        )
                    )
                )}
            }
        }
    }

    // ===== Navigation =====

    private fun navigateTo(route: NavRoutes) {
        _state.update { current ->
            current.copy(
                navigation = current.navigation.copy(
                    previousRoute = current.navigation.currentRoute,
                    currentRoute = route,
                    backStack = current.navigation.backStack + route
                )
            )
        }
    }

    private fun navigateBack() {
        _state.update { current ->
            val backStack = current.navigation.backStack
            if (backStack.size > 1) {
                val newBackStack = backStack.dropLast(1)
                current.copy(
                    navigation = current.navigation.copy(
                        currentRoute = newBackStack.last(),
                        previousRoute = current.navigation.currentRoute,
                        backStack = newBackStack
                    )
                )
            } else current
        }
    }

    private fun openDrawer() {
        _state.update { current ->
            current.copy(
                navigation = current.navigation.copy(isDrawerOpen = true)
            )
        }
    }

    private fun closeDrawer() {
        _state.update { current ->
            current.copy(
                navigation = current.navigation.copy(isDrawerOpen = false)
            )
        }
    }

    // ===== UI (state-embedded for backward compatibility) =====

    private fun showSnackbarInState(message: String, type: SnackbarType) {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(
                    snackbar = SnackbarState(message = message, type = type)
                )
            )
        }
    }

    private fun hideSnackbarInState() {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(snackbar = null)
            )
        }
    }

    private fun showDialogInState(dialog: DialogState) {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(dialog = dialog)
            )
        }
    }

    private fun hideDialogInState() {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(dialog = null)
            )
        }
    }

    private fun setRefreshingInState(isRefreshing: Boolean) {
        _state.update { current ->
            current.copy(
                ui = current.ui.copy(isRefreshing = isRefreshing)
            )
        }
    }

    // ===== Authentication =====

    private fun login(email: String, password: String) {
        viewModelScope.launch {
            _state.update { current ->
                current.copy(
                    auth = current.auth.copy(
                        isLoading = true,
                        error = null,
                        isSuccess = false
                    )
                )
            }

            authRepository.signInWithEmail(email, password)
                .onSuccess { userId ->
                    Log.d(TAG) { "Seller Login Success: userId=$userId" }

                    // AuthFlowCoordinator will automatically update auth state
                    // which triggers observeAuthStateChanges() to update SellAppState

                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                isSuccess = true,
                                error = null
                            )
                        )
                    }

                    showSnackbarInState(getString(Res.string.snackbar_login_success), SnackbarType.SUCCESS)
                }
                .onFailure { error ->
                    val errorMessage = when {
                        error.message?.contains("No account found", true) == true ->
                            getString(Res.string.error_no_account)
                        error.message?.contains("Incorrect password", true) == true ->
                            getString(Res.string.error_wrong_password)
                        error.message?.contains("Invalid email", true) == true ->
                            getString(Res.string.error_email_invalid)
                        error.message?.contains("network", true) == true ||
                        error.message?.contains("Unable to resolve host", true) == true ||
                        error.message?.contains("No address associated", true) == true ||
                        error.message?.contains("failed to connect", true) == true ||
                        error.message?.contains("timeout", true) == true ||
                        error.message?.contains("UnknownHostException", true) == true ->
                            getString(Res.string.error_no_internet)
                        error.message?.contains("Too many", true) == true ->
                            getString(Res.string.error_too_many_attempts)
                        else -> error.message ?: getString(Res.string.error_login_failed)
                    }

                    showSnackbarInState(errorMessage, SnackbarType.ERROR)

                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                error = errorMessage,
                                isSuccess = false
                            )
                        )
                    }
                }
        }
    }

    private fun loginWithGoogle() {
        Log.d(TAG) { "loginWithGoogle: Triggering Google Sign-In" }
        _state.update { current ->
            current.copy(triggerGoogleSignIn = true)
        }
    }

    private fun loginWithTwitter() {
        Log.d(TAG) { "loginWithTwitter: Triggering Twitter Sign-In" }
        _state.update { current ->
            current.copy(triggerTwitterSignIn = true)
        }
    }

    /**
     * Send password reset email to the specified email address.
     */
    private fun sendPasswordResetEmail(email: String) {
        viewModelScope.launch {
            _state.update { current ->
                current.copy(
                    auth = current.auth.copy(
                        isLoading = true,
                        error = null,
                        passwordResetSent = false
                    )
                )
            }

            authRepository.sendPasswordResetEmail(email)
                .onSuccess {
                    Log.d(TAG) { "Password reset email sent to $email" }
                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                passwordResetSent = true,
                                showPasswordResetDialog = false,
                                error = null
                            )
                        )
                    }
                    showSnackbarInState(getString(Res.string.password_reset_sent), SnackbarType.SUCCESS)
                }
                .onFailure { error ->
                    Log.e(TAG) { "Password reset failed: ${error.message}" }
                    val errorMessage = when {
                        error.message?.contains("No account found", true) == true ->
                            getString(Res.string.error_no_account)
                        error.message?.contains("Invalid email", true) == true ->
                            getString(Res.string.error_email_invalid)
                        else -> error.message ?: getString(Res.string.password_reset_failed)
                    }
                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                error = errorMessage,
                                passwordResetSent = false
                            )
                        )
                    }
                    showSnackbarInState(errorMessage, SnackbarType.ERROR)
                }
        }
    }

    /**
     * Show password reset dialog
     */
    private fun showPasswordResetDialog() {
        _state.update { current ->
            current.copy(
                auth = current.auth.copy(
                    showPasswordResetDialog = true,
                    passwordResetSent = false,
                    error = null
                )
            )
        }
    }

    /**
     * Hide password reset dialog
     */
    private fun hidePasswordResetDialog() {
        _state.update { current ->
            current.copy(
                auth = current.auth.copy(
                    showPasswordResetDialog = false,
                    error = null
                )
            )
        }
    }

    fun resetGoogleSignInTrigger() {
        _state.update { current ->
            current.copy(triggerGoogleSignIn = false)
        }
    }

    /**
     * Set auth error message (called when Google Sign-In fails)
     */
    fun setAuthError(errorMessage: String?) {
        Log.e(TAG) { "setAuthError: Setting error to: $errorMessage" }
        _state.update { current ->
            Log.e(TAG) { "setAuthError: Current auth error was: ${current.auth.error}" }
            current.copy(
                auth = current.auth.copy(
                    isLoading = false,
                    error = errorMessage
                )
            )
        }
        Log.e(TAG) { "setAuthError: New auth error is: ${_state.value.auth.error}" }
    }

    fun resetTwitterSignInTrigger() {
        _state.update { current ->
            current.copy(triggerTwitterSignIn = false)
        }
    }

    private fun logout() {
        viewModelScope.launch {
            authRepository.signOut()
                .onSuccess {
                    // AuthFlowCoordinator will automatically update auth state
                    _state.update { current ->
                        current.copy(
                            triggerGoogleSignOut = true
                        )
                    }
                    showSnackbarInState(getString(Res.string.snackbar_logout_success), SnackbarType.SUCCESS)
                }
                .onFailure { error ->
                    showSnackbarInState(error.message ?: getString(Res.string.snackbar_logout_failed), SnackbarType.ERROR)
                }
        }
    }

    fun resetGoogleSignOutTrigger() {
        _state.update { current ->
            current.copy(triggerGoogleSignOut = false)
        }
    }

    fun resetAppleSignInTrigger() {
        _state.update { current ->
            current.copy(triggerAppleSignIn = false)
        }
    }

    private fun register(email: String, password: String, name: String) {
        viewModelScope.launch {
            _state.update { current ->
                current.copy(
                    auth = current.auth.copy(
                        isLoading = true,
                        error = null,
                        isSuccess = false
                    )
                )
            }

            authRepository.signUpWithEmail(email, password)
                .onSuccess { userId ->
                    // AuthFlowCoordinator will automatically update auth state
                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                error = null,
                                isSuccess = true
                            )
                        )
                    }

                    showSnackbarInState(getString(Res.string.snackbar_account_created), SnackbarType.SUCCESS)
                    delay(1500)
                    navigateTo(NavRoutes.Login)
                }
                .onFailure { error ->
                    val errorMessage = when {
                        error.message?.contains("email-already-in-use") == true ->
                            getString(Res.string.error_email_in_use)
                        error.message?.contains("weak-password") == true ->
                            getString(Res.string.error_weak_password)
                        else -> getString(Res.string.error_registration_failed)
                    }

                    _state.update { current ->
                        current.copy(
                            auth = current.auth.copy(
                                isLoading = false,
                                error = errorMessage,
                                isSuccess = false
                            )
                        )
                    }

                    showSnackbarInState(errorMessage, SnackbarType.ERROR)
                }
        }
    }
}

/**
 * Which list a search belongs to.
 *
 * The Sortiment and the Lager both have a searchable list and they are not the same
 * question: "which article do I want to change" against "what is on the shelf". With
 * one query behind both, walking from one screen to the other carried the query along
 * and narrowed a list the seller had not asked to narrow — and clearing it on one
 * screen threw away what they had typed on the other.
 *
 * A scope per list, so each remembers its own. Adding a third searchable screen means
 * adding a constant here and nothing else.
 */
enum class SearchScope {
    /** The Sortiment: the article catalogue. */
    CATALOGUE,

    /** The Lager: the stock standing. */
    STOCK
}

/**
 * One list's search, as the bar and the screen see it.
 *
 * [category] is the chip row's selection. Only the Sortiment draws one, so the Lager's
 * stays null — it is on the state rather than beside it because expanding, collapsing
 * and clearing have to treat the two as one thing.
 */
data class SellerSearch(
    val expanded: Boolean = false,
    val query: String = "",
    val category: String? = null
)
