package com.together.newverse.ui.state

import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.data.fake.FakeArticleRepository
import com.together.newverse.data.fake.FakeAuthRepository
import com.together.newverse.data.fake.FakeBasketRepository
import com.together.newverse.data.fake.FakeOrderRepository
import com.together.newverse.data.fake.FakeProfileRepository
import com.together.newverse.data.fake.FakeSellerConfig
import com.together.newverse.test.MainDispatcherRule
import com.together.newverse.ui.state.buy.confirmDraftOverwrite
import com.together.newverse.ui.state.buy.dismissDraftOverwrite
import com.together.newverse.ui.state.buy.reuseHistoryOrder
import com.together.newverse.util.OrderDateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * Taking a history order up again — and what it costs the basket.
 *
 * Reusing an order replaces the basket, and which thing "reuse" means depends on the
 * order's own pickup day: ahead of us it is an edit of a live order, behind us it is a
 * fresh order of the same things. Both used to hang off a single tap on a history row,
 * and the edit path called `clearBasket()` with no question asked — a buyer with a
 * half-built draft lost it to one stray tap on a row that announced itself as "open
 * order details".
 *
 * So the row opens the order now, the reuse is a button, and the edit path asks first.
 * This pins the asking: who gets asked, what a yes does, and that a no leaves both the
 * draft and the order alone. The reorder path's merge dialog is unchanged and checked
 * here only to show it was not swallowed by the new one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BuyAppViewModelHistoryReuseTest {

    private val dispatcherRule = MainDispatcherRule()
    private lateinit var orderRepository: FakeOrderRepository
    private lateinit var profileRepository: FakeProfileRepository
    private lateinit var authRepository: FakeAuthRepository
    private lateinit var basketRepository: FakeBasketRepository
    private val sellerConfig = FakeSellerConfig()

    private val nextPickup = OrderDateUtils.calculateNextPickupDate().toEpochMilliseconds()

    /** A pickup day that has gone: there is nothing left to edit. */
    private val gonePickup = Clock.System.now().toEpochMilliseconds() - 14L * 86_400_000

    private fun order(id: String, pickUpDate: Long) = Order(
        id = id,
        sellerId = sellerConfig.sellerId,
        marketId = "market_1",
        createdDate = 1_000L,
        pickUpDate = pickUpDate,
        status = OrderStatus.PLACED,
        articles = listOf(
            OrderedProduct(
                productId = "apple", productName = "Apfel", price = 3.0, amountCount = 2.0
            )
        )
    )

    private val draftItem = OrderedProduct(
        productId = "pear", productName = "Birne", price = 2.0, amountCount = 1.0
    )

    @BeforeTest
    fun setup() {
        dispatcherRule.setup()
        orderRepository = FakeOrderRepository()
        profileRepository = FakeProfileRepository()
        authRepository = FakeAuthRepository()
        basketRepository = FakeBasketRepository()
        authRepository.setCurrentUserId("buyer_1")
        profileRepository.setAccessStatus(
            sellerConfig.sellerId,
            profileRepository.currentBuyerId,
            AccessStatus.APPROVED
        )
    }

    @AfterTest
    fun tearDown() {
        orderRepository.reset()
        profileRepository.reset()
        authRepository.reset()
        basketRepository.reset()
        sellerConfig.clearDemoOrders()
        dispatcherRule.tearDown()
    }

    private fun createViewModel() = BuyAppViewModel(
        articleRepository = FakeArticleRepository(),
        orderRepository = orderRepository,
        profileRepository = profileRepository,
        authRepository = authRepository,
        basketRepository = basketRepository,
        sellerConfig = sellerConfig
    )

    @Test
    fun `an upcoming order loads straight into an empty basket`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.reuseHistoryOrder(order("order_1", nextPickup))
        advanceUntilIdle()

        assertNull(
            viewModel.state.value.draftOverwriteOrder,
            "there was no draft to ask about"
        )
        assertEquals(
            listOf("apple"),
            basketRepository.observeBasket().value.map { it.productId }
        )
        assertTrue(viewModel.state.value.navigateToBasketAsTopLevel)
    }

    @Test
    fun `an upcoming order asks before overwriting a draft, and writes nothing yet`() = runTest {
        basketRepository.setBasketItems(listOf(draftItem))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.reuseHistoryOrder(order("order_1", nextPickup))
        advanceUntilIdle()

        assertEquals("order_1", viewModel.state.value.draftOverwriteOrder?.id)
        assertEquals(
            listOf("pear"),
            basketRepository.observeBasket().value.map { it.productId },
            "the draft survives the question"
        )
        assertFalse(
            basketRepository.clearBasketCalled,
            "nothing is cleared until the buyer answers"
        )
        assertFalse(
            viewModel.state.value.navigateToBasketAsTopLevel,
            "the buyer is still on the screen they asked from"
        )
    }

    @Test
    fun `confirming the overwrite loads the order over the draft`() = runTest {
        basketRepository.setBasketItems(listOf(draftItem))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.reuseHistoryOrder(order("order_1", nextPickup))
        advanceUntilIdle()
        viewModel.confirmDraftOverwrite()
        advanceUntilIdle()

        assertEquals(
            listOf("apple"),
            basketRepository.observeBasket().value.map { it.productId },
            "the order replaces the draft rather than merging with it"
        )
        assertNull(viewModel.state.value.draftOverwriteOrder, "the question is answered")
        assertTrue(viewModel.state.value.navigateToBasketAsTopLevel)
    }

    @Test
    fun `dismissing the overwrite keeps the draft and touches nothing`() = runTest {
        basketRepository.setBasketItems(listOf(draftItem))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.reuseHistoryOrder(order("order_1", nextPickup))
        advanceUntilIdle()
        viewModel.dismissDraftOverwrite()
        advanceUntilIdle()

        assertNull(viewModel.state.value.draftOverwriteOrder)
        assertEquals(
            listOf("pear"),
            basketRepository.observeBasket().value.map { it.productId }
        )
        assertFalse(basketRepository.clearBasketCalled)
        assertFalse(viewModel.state.value.navigateToBasketAsTopLevel)
        assertTrue(
            orderRepository.cancelCalls.isEmpty() && orderRepository.deleteCalls.isEmpty(),
            "the order itself is untouched"
        )
    }

    @Test
    fun `an order the basket already holds is just opened, not asked about`() = runTest {
        val open = order("order_1", nextPickup)
        basketRepository.setBasketItems(open.articles)
        val viewModel = createViewModel()
        advanceUntilIdle()
        // What startup does for a buyer with one editable order: it is already loaded.
        viewModel._state.update {
            it.copy(
                basketScreen = it.basketScreen.copy(
                    orderId = open.id,
                    orderDate = OrderDateUtils.formatDateKey(
                        OrderDateUtils.calculateNextPickupDate()
                    ),
                    items = open.articles
                )
            )
        }

        viewModel.reuseHistoryOrder(open)
        advanceUntilIdle()

        assertNull(
            viewModel.state.value.draftOverwriteOrder,
            "the basket is this order — there is no draft to lose"
        )
        assertFalse(
            basketRepository.clearBasketCalled,
            "clearing would forget the loaded order id and turn the edit into a second order"
        )
        assertEquals(open.id, viewModel.state.value.basketScreen.orderId)
        assertTrue(viewModel.state.value.navigateToBasketAsTopLevel)
    }

    @Test
    fun `editing a different order leaves no trace of the one the basket held`() = runTest {
        // Two upcoming orders at once: one slot per market, so a seller with two
        // stalls gives a buyer two live orders. The basket holds the one startup
        // adopted; the buyer goes to the history and edits the other.
        val held = order("order_held", nextPickup)
        val other = order("order_other", nextPickup + 2L * 86_400_000).copy(
            marketId = "market_2"
        )
        basketRepository.setBasketItems(held.articles)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel._state.update {
            it.copy(
                basketScreen = it.basketScreen.copy(
                    orderId = held.id,
                    orderDate = OrderDateUtils.formatDateKey(
                        OrderDateUtils.calculateNextPickupDate()
                    ),
                    pickupDate = held.pickUpDate,
                    createdDate = held.createdDate,
                    items = held.articles,
                    originalOrderItems = held.articles,
                    canEdit = true,
                    selectedPickupDate = held.pickUpDate,
                    selectedMarketId = held.marketId
                )
            )
        }

        viewModel.reuseHistoryOrder(other)
        advanceUntilIdle()
        viewModel.confirmDraftOverwrite()
        advanceUntilIdle()

        val basket = viewModel.state.value.basketScreen
        // The whole point. With order_held still named here, basketScreenUpdateOrder
        // would write these articles onto it, and autoSaveStandingOrder would do it
        // without asking the moment the buyer added anything from the home screen.
        assertNull(basket.orderId, "the basket is no longer the order it used to hold")
        assertNull(basket.orderDate)
        assertNull(basket.pickupDate)
        assertNull(basket.createdDate)
        assertTrue(
            basket.originalOrderItems.isEmpty(),
            "a baseline belonging to another order makes hasChanges mean nothing"
        )
        assertFalse(basket.hasChanges)
        assertFalse(basket.isEditMode)
        assertEquals(
            other.pickUpDate,
            basket.selectedPickupDate,
            "checkout should land on the edited order's own slot"
        )
        assertEquals("market_2", basket.selectedMarketId, "the slot carries its market")
        assertEquals(
            listOf("apple"),
            basketRepository.observeBasket().value.map { it.productId }
        )
        assertTrue(
            orderRepository.updatedOrders.isEmpty(),
            "loading an order for editing writes nothing by itself"
        )
    }

    @Test
    fun `a past order still goes through the reorder merge dialog`() = runTest {
        basketRepository.setBasketItems(listOf(draftItem))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.reuseHistoryOrder(order("order_old", gonePickup))
        advanceUntilIdle()

        assertTrue(
            viewModel.state.value.showHistoryMergeDialog,
            "a reorder can be merged into the draft; an edit cannot"
        )
        assertEquals("order_old", viewModel.state.value.tappedHistoryOrder?.id)
        assertNull(
            viewModel.state.value.draftOverwriteOrder,
            "the new question belongs to the edit path only"
        )
    }
}
