package com.together.newverse.ui.state

import app.cash.turbine.test
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.Article.Companion.MODE_ADDED
import com.together.newverse.domain.model.Article.Companion.MODE_CHANGED
import com.together.newverse.domain.model.Article.Companion.MODE_REMOVED
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.config.MutableSellerConfig
import com.together.newverse.data.fake.FakeArticleRepository
import com.together.newverse.data.fake.FakeAuthRepository
import com.together.newverse.data.fake.FakeBasketRepository
import com.together.newverse.data.fake.FakeOrderRepository
import com.together.newverse.data.fake.FakeProfileRepository
import com.together.newverse.data.fake.FakeSellerConfig
import com.together.newverse.test.MainDispatcherRule
import com.together.newverse.ui.navigation.NavRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Unit tests for BuyAppViewModel.
 *
 * Tests cover:
 * - Initial state
 * - Navigation actions
 * - Product loading and management
 * - Basket operations (add, remove, update quantity, clear)
 * - UI actions (snackbar, dialog, refreshing)
 * - Sign-in triggers
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BuyAppViewModelTest {

    private val dispatcherRule = MainDispatcherRule()
    private lateinit var articleRepository: FakeArticleRepository
    private lateinit var orderRepository: FakeOrderRepository
    private lateinit var profileRepository: FakeProfileRepository
    private lateinit var authRepository: FakeAuthRepository
    private lateinit var basketRepository: FakeBasketRepository

    @BeforeTest
    fun setup() {
        dispatcherRule.setup()
        articleRepository = FakeArticleRepository()
        orderRepository = FakeOrderRepository()
        profileRepository = FakeProfileRepository()
        authRepository = FakeAuthRepository()
        basketRepository = FakeBasketRepository()
    }

    @AfterTest
    fun tearDown() {
        articleRepository.reset()
        orderRepository.reset()
        profileRepository.reset()
        authRepository.reset()
        basketRepository.reset()
        dispatcherRule.tearDown()
    }

    private fun createViewModel() = BuyAppViewModel(
        articleRepository = articleRepository,
        orderRepository = orderRepository,
        profileRepository = profileRepository,
        authRepository = authRepository,
        basketRepository = basketRepository,
        sellerConfig = FakeSellerConfig()
    )

    // ===== Test Helpers =====

    private fun createArticle(
        id: String,
        name: String = "Product $id",
        price: Double = 9.99,
        mode: Int = MODE_ADDED
    ): Article {
        return Article(
            id = id,
            productId = "prod_$id",
            productName = name,
            price = price,
            mode = mode
        )
    }

    // ===== A. Initial State (6 tests) =====

    // The user starts Loading on purpose and settles once auth answers. The default
    // matters: a real account holder must not be shown the guest branch, with its
    // account-wiping button, while the answer is still in flight. This test used to
    // assert the settled value against the state one line after construction, and had
    // been failing since Loading became the initial value.
    @Test
    fun `user starts out loading`() = runTest {
        val viewModel = createViewModel()

        assertEquals(UserState.Loading, viewModel.state.value.user)
    }

    @Test
    fun `user settles to an unauthenticated state once auth answers`() = runTest {
        val viewModel = createViewModel()

        advanceUntilIdle()

        val user = viewModel.state.value.user
        assertTrue(
            user == UserState.Guest || user == UserState.NotAuthenticated,
            "Expected Guest or NotAuthenticated, got $user"
        )
    }

    @Test
    fun `initial state has empty basket`() = runTest {
        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.basket.items.isEmpty())
        assertEquals(0.0, viewModel.state.value.basket.totalAmount)
        assertEquals(0, viewModel.state.value.basket.itemCount)
    }

    @Test
    fun `initial state has empty products`() = runTest {
        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.products.items.isEmpty())
    }

    @Test
    fun `initial state has closed drawer`() = runTest {
        val viewModel = createViewModel()

        assertFalse(viewModel.state.value.navigation.isDrawerOpen)
    }

    @Test
    fun `initial state has Home as current route`() = runTest {
        val viewModel = createViewModel()

        assertEquals(NavRoutes.Home, viewModel.state.value.navigation.currentRoute)
    }

    // ===== B. Navigation Actions (5 tests) =====

    // The buy app does not model its own back stack: Compose Navigation owns routing,
    // and the ViewModel only *requests* a destination through pendingRoute, which
    // NavGraph consumes and then clears. These tests used to assert a currentRoute and
    // backStack the ViewModel no longer maintains, and had been failing since.

    @Test
    fun `NavigateTo requests the route`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyNavigationAction.NavigateTo(NavRoutes.Buy.Basket))

        assertEquals(NavRoutes.Buy.Basket, viewModel.state.value.navigation.pendingRoute)
    }

    @Test
    fun `the latest request wins`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyNavigationAction.NavigateTo(NavRoutes.Buy.Profile))
        viewModel.dispatch(BuyNavigationAction.NavigateTo(NavRoutes.Buy.OrderHistory))

        assertEquals(NavRoutes.Buy.OrderHistory, viewModel.state.value.navigation.pendingRoute)
    }

    @Test
    fun `a handled request is cleared so it cannot fire twice`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyNavigationAction.NavigateTo(NavRoutes.Buy.Basket))
        viewModel.dispatch(BuyNavigationAction.ClearPendingNavigation)

        assertNull(viewModel.state.value.navigation.pendingRoute)
    }

    @Test
    fun `OpenDrawer sets isDrawerOpen to true`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyNavigationAction.OpenDrawer)

        assertTrue(viewModel.state.value.navigation.isDrawerOpen)
    }

    @Test
    fun `CloseDrawer sets isDrawerOpen to false`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyNavigationAction.OpenDrawer)
        assertTrue(viewModel.state.value.navigation.isDrawerOpen)

        viewModel.dispatch(BuyNavigationAction.CloseDrawer)

        assertFalse(viewModel.state.value.navigation.isDrawerOpen)
    }

    // ===== C. Product State (3 tests) =====
    // Note: BuyAppViewModel init{} loads products which may use getString().
    // We test basic product state properties.

    @Test
    fun `initial products state is empty`() = runTest {
        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.products.items.isEmpty())
    }

    @Test
    fun `initial products state has no selected item`() = runTest {
        val viewModel = createViewModel()

        assertNull(viewModel.state.value.products.selectedItem)
    }

    @Test
    fun `SelectProduct sets selectedItem`() = runTest {
        val viewModel = createViewModel()
        val article = createArticle("1")

        viewModel.dispatch(BuyProductAction.SelectProduct(article))

        assertNotNull(viewModel.state.value.products.selectedItem)
        assertEquals("1", viewModel.state.value.products.selectedItem?.id)
    }

    // ===== D. Basket Operations (5 tests) =====
    // Note: AddToBasket calls getString() for snackbar which isn't available in unit tests.
    // We skip AddToBasket-specific tests and focus on other basket operations.

    @Test
    fun `initial basket state is empty`() = runTest {
        val viewModel = createViewModel()

        val basket = viewModel.state.value.basket
        assertTrue(basket.items.isEmpty())
        assertEquals(0.0, basket.totalAmount)
        assertEquals(0, basket.itemCount)
        assertFalse(basket.isCheckingOut)
        assertNull(basket.currentOrderId)
    }

    @Test
    fun `RemoveFromBasket handles empty basket gracefully`() = runTest {
        val viewModel = createViewModel()

        // Remove from empty basket should not crash
        viewModel.dispatch(BuyBasketAction.RemoveFromBasket("nonexistent"))

        assertTrue(viewModel.state.value.basket.items.isEmpty())
    }

    @Test
    fun `UpdateQuantity handles nonexistent item gracefully`() = runTest {
        val viewModel = createViewModel()

        // Update nonexistent item should not crash
        viewModel.dispatch(BuyBasketAction.UpdateQuantity("nonexistent", 5.0))

        assertTrue(viewModel.state.value.basket.items.isEmpty())
    }

    @Test
    fun `ClearBasket on empty basket works`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyBasketAction.ClearBasket)

        assertTrue(viewModel.state.value.basket.items.isEmpty())
        assertEquals(0.0, viewModel.state.value.basket.totalAmount)
        assertEquals(0, viewModel.state.value.basket.itemCount)
    }

    @Test
    fun `basket state has correct default values`() = runTest {
        val viewModel = createViewModel()

        val basket = viewModel.state.value.basket
        assertFalse(basket.isCheckingOut)
        assertNull(basket.currentOrderId)
        assertNull(basket.currentOrderDate)
    }

    // ===== E. UI Actions (3 tests) =====
    // Note: BuyAppViewModel uses extension functions for UI state that may have
    // initialization dependencies. We test basic state properties.

    @Test
    fun `initial ui state has no snackbar`() = runTest {
        val viewModel = createViewModel()

        assertNull(viewModel.state.value.ui.snackbar)
    }

    @Test
    fun `ShowSnackbar reaches the state the scaffold reads`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUiAction.ShowSnackbar("Danke", SnackbarType.SUCCESS))

        // `state.ui`, not `globalUiState`: the base class has same-named helpers that
        // write a flow nothing in this flavor collects, and dispatch used to call
        // those -- so an action-shown snackbar never appeared at all.
        assertEquals("Danke", viewModel.state.value.ui.snackbar?.message)
        assertEquals(SnackbarType.SUCCESS, viewModel.state.value.ui.snackbar?.type)
    }

    @Test
    fun `HideSnackbar clears it, so the same message can be shown again`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUiAction.ShowSnackbar("Danke", SnackbarType.SUCCESS))
        viewModel.dispatch(BuyUiAction.HideSnackbar)
        assertNull(viewModel.state.value.ui.snackbar)

        // The point of clearing: the scaffold's effect keys on the SnackbarState, and
        // a stuck one is equal to the next identical message -- which is how a second
        // "thank you" from the choice picker went missing.
        viewModel.dispatch(BuyUiAction.ShowSnackbar("Danke", SnackbarType.SUCCESS))

        assertEquals("Danke", viewModel.state.value.ui.snackbar?.message)
    }

    @Test
    fun `ShowDialog reaches the state the UI reads`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(
            BuyUiAction.ShowDialog(DialogState.Information(title = "T", message = "M"))
        )

        // It did not, until the helper was renamed: the base class's `showDialog` is a
        // member and beat the extension of the same name, so the dialog went into
        // `globalUiState`, which nothing here collects.
        assertNotNull(viewModel.state.value.ui.dialog)
    }

    @Test
    fun `HideDialog clears the state the UI reads`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(
            BuyUiAction.ShowDialog(DialogState.Information(title = "T", message = "M"))
        )
        viewModel.dispatch(BuyUiAction.HideDialog)

        assertNull(viewModel.state.value.ui.dialog)
    }

    @Test
    fun `SetRefreshing reaches the state the UI reads`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUiAction.SetRefreshing(true))

        assertTrue(viewModel.state.value.ui.isRefreshing)
    }

    @Test
    fun `initial ui state has no dialog`() = runTest {
        val viewModel = createViewModel()

        assertNull(viewModel.state.value.ui.dialog)
    }

    @Test
    fun `initial ui state is not refreshing`() = runTest {
        val viewModel = createViewModel()

        assertFalse(viewModel.state.value.ui.isRefreshing)
    }

    // ===== F. Sign-In Triggers (6 tests) =====

    @Test
    fun `LoginWithGoogle triggers Google sign-in`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithGoogle)

        assertTrue(viewModel.state.value.triggerGoogleSignIn)
    }

    @Test
    fun `resetGoogleSignInTrigger clears trigger`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithGoogle)
        assertTrue(viewModel.state.value.triggerGoogleSignIn)

        viewModel.resetGoogleSignInTrigger()

        assertFalse(viewModel.state.value.triggerGoogleSignIn)
    }

    @Test
    fun `LoginWithTwitter triggers Twitter sign-in`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithTwitter)

        assertTrue(viewModel.state.value.triggerTwitterSignIn)
    }

    @Test
    fun `resetTwitterSignInTrigger clears trigger`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithTwitter)
        assertTrue(viewModel.state.value.triggerTwitterSignIn)

        viewModel.resetTwitterSignInTrigger()

        assertFalse(viewModel.state.value.triggerTwitterSignIn)
    }

    @Test
    fun `LoginWithApple triggers Apple sign-in`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithApple)

        assertTrue(viewModel.state.value.triggerAppleSignIn)
    }

    @Test
    fun `resetAppleSignInTrigger clears trigger`() = runTest {
        val viewModel = createViewModel()

        viewModel.dispatch(BuyUserAction.LoginWithApple)
        assertTrue(viewModel.state.value.triggerAppleSignIn)

        viewModel.resetAppleSignInTrigger()

        assertFalse(viewModel.state.value.triggerAppleSignIn)
    }

    // ===== G. Edge Cases (3 tests) =====

    @Test
    fun `no route is requested until something asks for one`() = runTest {
        val viewModel = createViewModel()

        assertNull(viewModel.state.value.navigation.pendingRoute)
    }

    @Test
    fun `globalUiState starts with no snackbar or dialog`() = runTest {
        val viewModel = createViewModel()

        val uiState = viewModel.globalUiState.value
        assertNull(uiState.snackbar)
        assertNull(uiState.dialog)
        assertFalse(uiState.isRefreshing)
    }

    @Test
    fun `auth loading state is false initially`() = runTest {
        val viewModel = createViewModel()

        assertFalse(viewModel.state.value.auth.isLoading)
        assertFalse(viewModel.state.value.auth.isSuccess)
        assertNull(viewModel.state.value.auth.error)
    }
}
