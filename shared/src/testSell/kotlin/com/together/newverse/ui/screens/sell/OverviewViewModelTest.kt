package com.together.newverse.ui.screens.sell

import app.cash.turbine.test
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.Article.Companion.MODE_ADDED
import com.together.newverse.domain.model.Article.Companion.MODE_CHANGED
import com.together.newverse.domain.model.Article.Companion.MODE_REMOVED
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.Product
import com.together.newverse.domain.model.SellerArticle
import com.together.newverse.domain.service.ProductImportService
import com.together.newverse.data.fake.FakeAuthRepository
import com.together.newverse.data.fake.FakeOrderRepository
import com.together.newverse.data.fake.FakeSellerArticleRepository
import com.together.newverse.test.MainDispatcherRule
import com.together.newverse.ui.state.core.AsyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * Unit tests for OverviewViewModel.
 *
 * Tests cover:
 * - Initial state and loading
 * - Article management (add, change, remove)
 * - Product filtering (ALL, AVAILABLE, NOT_AVAILABLE)
 * - Order statistics and revenue calculation
 * - Article deletion
 * - Article availability updates
 * - Product import workflow (parse, preview, import)
 * - Authentication handling
 * - Refresh functionality
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelTest {

    private val dispatcherRule = MainDispatcherRule()
    private lateinit var articleRepository: FakeSellerArticleRepository
    private lateinit var orderRepository: FakeOrderRepository
    private lateinit var authRepository: FakeAuthRepository
    private lateinit var productImportService: FakeProductImportService

    @BeforeTest
    fun setup() {
        dispatcherRule.setup()
        articleRepository = FakeSellerArticleRepository()
        orderRepository = FakeOrderRepository()
        authRepository = FakeAuthRepository()
        productImportService = FakeProductImportService()
    }

    @AfterTest
    fun tearDown() {
        // Reset repositories BEFORE dispatcher teardown to avoid StateFlow issues
        articleRepository.reset()
        orderRepository.reset()
        authRepository.reset()
        productImportService.reset()
        dispatcherRule.tearDown()
    }

    private fun createViewModel() = OverviewViewModel(
        sellerArticleRepository = articleRepository,
        orderRepository = orderRepository,
        authRepository = authRepository,
        productImportService = productImportService
    )

    // ===== Test Helpers =====

    private fun createArticle(
        id: String,
        name: String = "Test Product",
        available: Boolean = true,
        price: Double = 10.0,
        mode: Int = MODE_ADDED,
        category: String = "",
        searchTerms: String = "",
        productId: String = "prod_$id"
    ): Article {
        return Article(
            id = id,
            productId = productId,
            productName = name,
            available = available,
            price = price,
            mode = mode,
            category = category,
            searchTerms = searchTerms
        )
    }

    /**
     * Applies an add/change/remove event to the fake's catalog, which the view
     * model observes as whole snapshots.
     */
    private fun emitArticle(article: Article) {
        val current = articleRepository.articles
        articleRepository.setArticles(
            when {
                article.mode == MODE_REMOVED -> current.filterNot { it.id == article.id }
                current.any { it.id == article.id } ->
                    current.map { if (it.id == article.id) SellerArticle(article) else it }
                else -> current + SellerArticle(article)
            }
        )
    }

    private fun createOrder(
        id: String,
        status: OrderStatus = OrderStatus.COMPLETED,
        articles: List<OrderedProduct> = emptyList(),
        pickUpDate: Long = Clock.System.now().toEpochMilliseconds() + 86400000
    ): Order {
        return Order(
            id = id,
            sellerId = "seller_123",
            status = status,
            articles = articles,
            pickUpDate = pickUpDate
        )
    }

    private fun createOrderedProduct(
        id: String,
        price: Double = 5.0,
        amount: Double = 2.0
    ): OrderedProduct {
        return OrderedProduct(
            id = id,
            productId = "prod_$id",
            productName = "Product $id",
            price = price,
            amountCount = amount
        )
    }

    // ===== A. Initial State and Loading (3 tests) =====

    @Test
    fun `initial state is Loading`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")

        // When creating ViewModel
        val viewModel = createViewModel()

        // Then initial state starts as Loading (may quickly transition to Success)
        viewModel.overviewState.test {
            val state = awaitItem()
            assertTrue(
                state is AsyncState.Loading || state is AsyncState.Success,
                "Expected Loading or Success, got $state"
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial filter is AVAILABLE`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")

        // When creating ViewModel
        val viewModel = createViewModel()

        // Then the Sortiment opens on the live shop, not the whole catalogue
        viewModel.currentFilter.test {
            val filter = awaitItem()
            assertEquals(ProductFilter.AVAILABLE, filter)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial import state is Idle`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")

        // When creating ViewModel
        val viewModel = createViewModel()

        // Then import state is Idle
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Idle>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== B. Authentication (2 tests) =====

    @Test
    fun `error when user not authenticated`() = runTest {
        // Given user is NOT authenticated
        authRepository.setCurrentUserId(null)

        // When creating ViewModel
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then state is Error
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Error>(state)
            assertEquals("Not authenticated", state.message)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loads data when user is authenticated`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")

        // When creating ViewModel
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then state eventually becomes Success
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== C. Article Management (4 tests) =====

    @Test
    fun `shows the articles of the catalog`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When emitting articles with MODE_ADDED
        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        emitArticle(createArticle("2", "Banana", mode = MODE_ADDED))
        advanceUntilIdle()

        // Then articles are added to overview
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(2, state.data.totalProducts)
            assertEquals(2, state.data.recentArticles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reflects a changed article`() = runTest {
        // Given authenticated user and existing article
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Add initial article
        emitArticle(createArticle("1", "Apple", price = 10.0, mode = MODE_ADDED))
        advanceUntilIdle()

        // When updating article with MODE_CHANGED
        emitArticle(createArticle("1", "Apple Updated", price = 15.0, mode = MODE_CHANGED))
        advanceUntilIdle()

        // Then article is updated (not duplicated)
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            assertEquals("Apple Updated", state.data.recentArticles[0].productName)
            assertEquals(15.0, state.data.recentArticles[0].price, 0.001)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `drops a removed article`() = runTest {
        // Given authenticated user and existing articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Add initial articles
        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        emitArticle(createArticle("2", "Banana", mode = MODE_ADDED))
        advanceUntilIdle()

        // When removing article with MODE_REMOVED
        emitArticle(createArticle("1", mode = MODE_REMOVED))
        advanceUntilIdle()

        // Then article is removed
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            assertEquals("Banana", state.data.recentArticles[0].productName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `does not duplicate an article emitted twice`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When emitting same article ID twice with MODE_ADDED
        emitArticle(createArticle("1", "Apple v1", mode = MODE_ADDED))
        advanceUntilIdle()
        emitArticle(createArticle("1", "Apple v2", mode = MODE_ADDED))
        advanceUntilIdle()

        // Then article is updated, not duplicated
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            assertEquals("Apple v2", state.data.recentArticles[0].productName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== D. Product Filtering (4 tests) =====

    @Test
    fun `ALL filter shows all products`() = runTest {
        // Given authenticated user and mixed availability articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Available", available = true, mode = MODE_ADDED))
        emitArticle(createArticle("2", "Not Available", available = false, mode = MODE_ADDED))
        advanceUntilIdle()

        // When filter is widened to ALL
        viewModel.setFilter(ProductFilter.ALL)
        advanceUntilIdle()

        // Then all products are shown
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(2, state.data.recentArticles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `AVAILABLE filter shows only available products`() = runTest {
        // Given authenticated user and mixed availability articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Available 1", available = true, mode = MODE_ADDED))
        emitArticle(createArticle("2", "Not Available", available = false, mode = MODE_ADDED))
        emitArticle(createArticle("3", "Available 2", available = true, mode = MODE_ADDED))
        advanceUntilIdle()

        // When filter is AVAILABLE
        viewModel.setFilter(ProductFilter.AVAILABLE)
        advanceUntilIdle()

        // Then only available products are shown
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(2, state.data.recentArticles.size)
            assertTrue(state.data.recentArticles.all { it.available })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `NOT_AVAILABLE filter shows only unavailable products`() = runTest {
        // Given authenticated user and mixed availability articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Available", available = true, mode = MODE_ADDED))
        emitArticle(createArticle("2", "Not Available 1", available = false, mode = MODE_ADDED))
        emitArticle(createArticle("3", "Not Available 2", available = false, mode = MODE_ADDED))
        advanceUntilIdle()

        // When filter is NOT_AVAILABLE
        viewModel.setFilter(ProductFilter.NOT_AVAILABLE)
        advanceUntilIdle()

        // Then only unavailable products are shown
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(2, state.data.recentArticles.size)
            assertTrue(state.data.recentArticles.none { it.available })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setFilter updates currentFilter state`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()

        // When setting different filters
        viewModel.setFilter(ProductFilter.AVAILABLE)

        // Then currentFilter is updated
        viewModel.currentFilter.test {
            assertEquals(ProductFilter.AVAILABLE, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== E. Order Statistics (3 tests) =====

    @Test
    fun `counts active orders correctly`() = runTest {
        // Given authenticated user and orders
        authRepository.setCurrentUserId("seller_123")

        // Active orders have future pickup date and active status
        val futureDate = Clock.System.now().toEpochMilliseconds() + 86400000 * 7 // 7 days
        val pastDate = Clock.System.now().toEpochMilliseconds() - 86400000 // Yesterday

        orderRepository.setOrders(listOf(
            createOrder("1", OrderStatus.PLACED, pickUpDate = futureDate),  // Active
            createOrder("2", OrderStatus.LOCKED, pickUpDate = futureDate),  // Active
            createOrder("3", OrderStatus.COMPLETED, pickUpDate = pastDate), // Not active
            createOrder("4", OrderStatus.CANCELLED, pickUpDate = futureDate) // Not active
        ))

        // When creating ViewModel
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then active orders are counted correctly
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            // PLACED and LOCKED with future date are active
            assertEquals(2, state.data.activeOrders)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `revenue sums upcoming placed and locked orders`() = runTest {
        // Given authenticated user and orders with products
        authRepository.setCurrentUserId("seller_123")

        val completedOrder = createOrder(
            "1",
            OrderStatus.COMPLETED,
            articles = listOf(
                createOrderedProduct("p1", price = 10.0, amount = 2.0), // 20.0
                createOrderedProduct("p2", price = 5.0, amount = 3.0)   // 15.0
            )
        )
        val lockedOrder = createOrder(
            "2",
            OrderStatus.LOCKED,
            articles = listOf(
                createOrderedProduct("p3", price = 8.0, amount = 1.0)   // 8.0
            )
        )
        val placedOrder = createOrder(
            "3",
            OrderStatus.PLACED,
            articles = listOf(
                createOrderedProduct("p4", price = 100.0, amount = 1.0) // Should NOT count
            )
        )

        orderRepository.setOrders(listOf(completedOrder, lockedOrder, placedOrder))

        // When creating ViewModel
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then revenue = 8 + 100 = 108.0: open orders only, the completed one is past
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(108.0, state.data.totalRevenue, 0.001)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `revenue ignores cancelled and past orders`() = runTest {
        // Given authenticated user, a past order and a cancelled one
        authRepository.setCurrentUserId("seller_123")
        val yesterday = Clock.System.now().toEpochMilliseconds() - 86400000
        orderRepository.setOrders(listOf(
            createOrder("1", OrderStatus.PLACED, pickUpDate = yesterday, articles = listOf(
                createOrderedProduct("p1", price = 100.0, amount = 1.0)
            )),
            createOrder("2", OrderStatus.CANCELLED, articles = listOf(
                createOrderedProduct("p2", price = 50.0, amount = 1.0)
            ))
        ))

        // When creating ViewModel
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then revenue is zero
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(0.0, state.data.totalRevenue, 0.001)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== F. Delete Articles (3 tests) =====

    @Test
    fun `deleteArticles removes articles from repository`() = runTest {
        // Given authenticated user and articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        emitArticle(createArticle("2", "Banana", mode = MODE_ADDED))
        advanceUntilIdle()

        // When deleting articles
        viewModel.deleteArticles(setOf("1", "2"))
        advanceUntilIdle()

        // Then articles are deleted via repository
        assertEquals(2, articleRepository.deletedArticles.size)
        assertTrue(articleRepository.deletedArticles.any { it.second == "1" })
        assertTrue(articleRepository.deletedArticles.any { it.second == "2" })
    }

    @Test
    fun `deleteArticles updates UI state`() = runTest {
        // Given authenticated user and articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        emitArticle(createArticle("2", "Banana", mode = MODE_ADDED))
        advanceUntilIdle()

        // When deleting one article
        viewModel.deleteArticles(setOf("1"))
        advanceUntilIdle()

        // Then UI shows remaining article
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteArticles requires authentication`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Add article
        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        advanceUntilIdle()

        // When user becomes unauthenticated and tries to delete
        authRepository.setCurrentUserId(null)
        viewModel.deleteArticles(setOf("1"))
        advanceUntilIdle()

        // Then error state is set
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Error>(state)
            assertTrue(state.message.contains("Authentication") || state.message.contains("required"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== G. Update Availability (3 tests) =====

    @Test
    fun `updateArticlesAvailability updates articles`() = runTest {
        // Given authenticated user and articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", available = true, mode = MODE_ADDED))
        emitArticle(createArticle("2", "Banana", available = true, mode = MODE_ADDED))
        advanceUntilIdle()

        // When updating availability to false
        viewModel.updateArticlesAvailability(setOf("1", "2"), available = false)
        advanceUntilIdle()

        // Then articles are saved with new availability
        assertEquals(2, articleRepository.savedArticles.size)
        assertTrue(articleRepository.savedArticles.all { !it.second.article.available })
    }

    @Test
    fun `updateArticlesAvailability records the intent and keeps the purchase data`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        articleRepository.setArticles(listOf(
            SellerArticle(
                createArticle("1", "Apple"),
                com.together.newverse.domain.model.SellerArticleData(acquirePrice = 1.96, supplier = "BOA")
            )
        ))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.updateArticlesAvailability(setOf("1"), available = false)
        advanceUntilIdle()

        // The seller's intent belongs on the private half, because the public flag
        // is derived from it and the stock ledger (StockAvailability.kt).
        val saved = articleRepository.savedArticles.single().second
        assertEquals(false, saved.sellerData?.sellerAvailable)
        // The private half is still the loaded one, so the purchase data survives —
        // which is what this test has always been about.
        assertEquals(1.96, saved.sellerData?.acquirePrice)
        assertEquals("BOA", saved.sellerData?.supplier)
        assertEquals(1.96, articleRepository.articles.single().sellerData?.acquirePrice)
        // Switching off is published straight away; narrowing is always safe.
        assertEquals(false, articleRepository.articles.single().article.available)
    }

    @Test
    fun `updateArticlesAvailability updates UI state`() = runTest {
        // Given authenticated user and available article
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", available = true, mode = MODE_ADDED))
        advanceUntilIdle()

        // Set filter to AVAILABLE
        viewModel.setFilter(ProductFilter.AVAILABLE)
        advanceUntilIdle()

        // Verify article is shown
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.recentArticles.size)
            cancelAndIgnoreRemainingEvents()
        }

        // When updating availability to false
        viewModel.updateArticlesAvailability(setOf("1"), available = false)
        advanceUntilIdle()

        // Then article is no longer shown in AVAILABLE filter
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(0, state.data.recentArticles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `updateArticlesAvailability requires authentication`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        advanceUntilIdle()

        // When user becomes unauthenticated
        authRepository.setCurrentUserId(null)
        viewModel.updateArticlesAvailability(setOf("1"), available = false)
        advanceUntilIdle()

        // Then error state is set
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Error>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== H. Product Import - Parse (4 tests) =====

    @Test
    fun `parseProducts transitions to Preview state`() = runTest {
        // Given authenticated user and valid BNN content
        authRepository.setCurrentUserId("seller_123")
        productImportService.setProducts(listOf(
            Product(productId = "1", productName = "Apple"),
            Product(productId = "2", productName = "Banana")
        ))
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When parsing
        viewModel.parseProducts("BNN content")
        advanceUntilIdle()

        // Then import state is Preview with products
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Preview>(state)
            assertEquals(2, state.products.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `parseProducts shows error when no products found`() = runTest {
        // Given authenticated user and empty parse result
        authRepository.setCurrentUserId("seller_123")
        productImportService.setProducts(emptyList())
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When parsing
        viewModel.parseProducts("Empty content")
        advanceUntilIdle()

        // Then import state is Error
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Error>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `parseProducts handles parse exception`() = runTest {
        // Given authenticated user and parse will fail
        authRepository.setCurrentUserId("seller_123")
        productImportService.shouldFailParse = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When parsing
        viewModel.parseProducts("Invalid content")
        advanceUntilIdle()

        // Then import state is Error
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Error>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `parseProducts transitions through Parsing state`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        productImportService.setProducts(listOf(Product(productId = "1", productName = "Test")))
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Verify initial state
        assertEquals(ImportState.Idle, viewModel.importState.value)

        // When parsing
        viewModel.parseProducts("Content")
        advanceUntilIdle()

        // Eventually reaches Preview (may skip Parsing with UnconfinedTestDispatcher)
        viewModel.importState.test {
            val state = awaitItem()
            assertTrue(state is ImportState.Preview || state is ImportState.Parsing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== I. Product Import - Import (4 tests) =====

    @Test
    fun `importSelectedProducts saves products to repository`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        val products = listOf(
            Product(productId = "1", productName = "Apple"),
            Product(productId = "2", productName = "Banana")
        )

        // When importing products
        viewModel.importSelectedProducts(products)
        advanceUntilIdle()

        // Then products are saved via repository
        assertEquals(2, articleRepository.savedArticles.size)
    }

    @Test
    fun `importSelectedProducts keeps purchase and sourcing data`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.importSelectedProducts(listOf(
            Product(
                productId = "112108", productName = "Apfel Topaz",
                acquirePrice = 1.96, supplier = "BOA", origin = "DE", certification = "DB"
            )
        ))
        advanceUntilIdle()

        val sellerData = articleRepository.savedArticles.single().second.sellerData
        assertEquals(1.96, sellerData?.acquirePrice)
        assertEquals("BOA", sellerData?.supplier)
        assertEquals("DE", sellerData?.origin)
        assertEquals("DB", sellerData?.certification)
    }

    @Test
    fun `importSelectedProducts transitions to Success state`() = runTest {
        // Given authenticated user
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        val products = listOf(Product(productId = "1", productName = "Apple"))

        // When importing products
        viewModel.importSelectedProducts(products)
        advanceUntilIdle()

        // Then import state is Success
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Success>(state)
            assertEquals(1, state.importedCount)
            assertEquals(0, state.errorCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importSelectedProducts counts errors`() = runTest {
        // Given authenticated user and save will fail
        authRepository.setCurrentUserId("seller_123")
        articleRepository.shouldFailSave = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        val products = listOf(
            Product(productId = "1", productName = "Apple"),
            Product(productId = "2", productName = "Banana")
        )

        // When importing products
        viewModel.importSelectedProducts(products)
        advanceUntilIdle()

        // Then error count is tracked
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Success>(state)
            assertEquals(0, state.importedCount)
            assertEquals(2, state.errorCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importSelectedProducts requires authentication`() = runTest {
        // Given user NOT authenticated
        authRepository.setCurrentUserId(null)
        val viewModel = createViewModel()
        advanceUntilIdle()

        val products = listOf(Product(productId = "1", productName = "Apple"))

        // When importing
        viewModel.importSelectedProducts(products)
        advanceUntilIdle()

        // Then import state is Error
        viewModel.importState.test {
            val state = awaitItem()
            assertIs<ImportState.Error>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== J. Reset Import State (1 test) =====

    @Test
    fun `resetImportState returns to Idle`() = runTest {
        // Given authenticated user with import in progress
        authRepository.setCurrentUserId("seller_123")
        productImportService.setProducts(listOf(Product(productId = "1", productName = "Test")))
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Parse to get Preview state
        viewModel.parseProducts("Content")
        advanceUntilIdle()

        // When resetting
        viewModel.resetImportState()

        // Then state is Idle
        viewModel.importState.test {
            assertEquals(ImportState.Idle, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== K. Refresh (2 tests) =====

    @Test
    fun `refresh reloads the catalog`() = runTest {
        // Given authenticated user and articles
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        emitArticle(createArticle("1", "Apple", mode = MODE_ADDED))
        advanceUntilIdle()

        // Verify initial data
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            cancelAndIgnoreRemainingEvents()
        }

        // When refreshing
        viewModel.refresh()
        advanceUntilIdle()

        // Then the catalog is observed afresh and shown again
        viewModel.overviewState.test {
            val state = awaitItem()
            assertIs<AsyncState.Success<OverviewData>>(state)
            assertEquals(1, state.data.totalProducts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `refresh maintains filter setting`() = runTest {
        // Given authenticated user with filter set
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.setFilter(ProductFilter.AVAILABLE)

        // When refreshing
        viewModel.refresh()
        advanceUntilIdle()

        // Then filter is maintained
        viewModel.currentFilter.test {
            assertEquals(ProductFilter.AVAILABLE, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ===== Search and category, and how they compose with availability =====

    /**
     * Four articles spanning both categories and both availabilities.
     *
     * Opens the availability dropdown to ALL, because these tests are about how the
     * query and the chip compose and two of the four articles would otherwise be
     * filtered out before they were reached — the screen starts at AVAILABLE. The
     * tests that are about the dropdown set it themselves, after this.
     */
    private suspend fun seedCatalog(viewModel: OverviewViewModel) {
        viewModel.setFilter(ProductFilter.ALL)
        emitArticle(createArticle("1", "Topaz Apfel", available = true, category = "Obst"))
        emitArticle(createArticle("2", "Braeburn Apfel", available = false, category = "Obst"))
        emitArticle(createArticle("3", "Möhren", available = true, category = "Gemüse",
            searchTerms = "karotte,wurzel"))
        emitArticle(createArticle("4", "Lauch", available = true, category = "Gemüse",
            productId = "124505"))
    }

    private suspend fun names(viewModel: OverviewViewModel): List<String> {
        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        return state.data.recentArticles.map { it.productName }
    }

    @Test
    fun `a query narrows the list the way the buyer list does`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()

        assertEquals(listOf("Topaz Apfel", "Braeburn Apfel"), names(viewModel))
    }

    @Test
    fun `a query matches the search terms as well as the name`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("karotte")
        advanceUntilIdle()

        assertEquals(listOf("Möhren"), names(viewModel))
    }

    @Test
    fun `a query matches the Terra article number, which the seller has on the invoice`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("124505")
        advanceUntilIdle()

        assertEquals(listOf("Lauch"), names(viewModel))
    }

    @Test
    fun `an unavailable article is still findable, because that is the one to fix`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("braeburn")
        advanceUntilIdle()

        assertEquals(listOf("Braeburn Apfel"), names(viewModel))
    }

    @Test
    fun `a category chip narrows to that category`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSelectedCategory("Gemüse")
        advanceUntilIdle()

        assertEquals(listOf("Möhren", "Lauch"), names(viewModel))
    }

    @Test
    fun `availability and category and query all have to hold at once`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        // Verfügbar + Obst + "apfel": Braeburn matches the other two but is not
        // available, so it must drop out.
        viewModel.setFilter(ProductFilter.AVAILABLE)
        viewModel.setSelectedCategory("Obst")
        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()

        assertEquals(listOf("Topaz Apfel"), names(viewModel))
    }

    @Test
    fun `NOT_AVAILABLE with a category and a query keeps only the unavailable one`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setFilter(ProductFilter.NOT_AVAILABLE)
        viewModel.setSelectedCategory("Obst")
        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()

        assertEquals(listOf("Braeburn Apfel"), names(viewModel))
    }

    @Test
    fun `a combination that matches nothing yields an empty list, not everything`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSelectedCategory("Obst")
        viewModel.setSearchQuery("lauch")
        advanceUntilIdle()

        assertEquals(emptyList(), names(viewModel))
    }

    @Test
    fun `clearing the query and the chip restores the full list`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSelectedCategory("Obst")
        viewModel.setSearchQuery("topaz")
        advanceUntilIdle()
        assertEquals(1, names(viewModel).size)

        viewModel.setSelectedCategory(null)
        viewModel.setSearchQuery("")
        advanceUntilIdle()

        assertEquals(4, names(viewModel).size)
    }

    @Test
    fun `the chip row lists the categories in use and survives a selection`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSelectedCategory("Obst")
        viewModel.setSearchQuery("topaz")
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        // Both chips stay offered even though the list is now one Obst article.
        assertEquals(listOf("Obst", "Gemüse"), state.data.categories)
        assertEquals("Obst", state.data.selectedCategory)
        assertTrue(state.data.isSearchNarrowed)
    }

    @Test
    fun `isSearchNarrowed is false when only the availability dropdown is set`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setFilter(ProductFilter.AVAILABLE)
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        // The dropdown has its own visible label, so it is not search narrowing;
        // the screen combines this with the dropdown when it needs both.
        assertTrue(!state.data.isSearchNarrowed)
    }

    // ===== Selection, and the order it puts the list in =====

    @Test
    fun `ticking a row does not move it`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()
        viewModel.beginSelection()
        advanceUntilIdle()

        // Lauch is last. Ticking it must not take it to the top under the finger.
        viewModel.toggleArticleSelection("4")
        advanceUntilIdle()

        assertEquals(
            listOf("Topaz Apfel", "Braeburn Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )
        assertEquals(setOf("4"), viewModel.selectedArticleIds.value)
    }

    @Test
    fun `clearing the query floats what was ticked to the top`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()
        viewModel.beginSelection()

        // Search, tick, clear: the two picks are at the top and the rest keeps the
        // catalogue order behind them.
        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()
        viewModel.toggleArticleSelection("2")
        viewModel.setSearchQuery("")
        advanceUntilIdle()

        assertEquals(
            listOf("Braeburn Apfel", "Topaz Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )
    }

    @Test
    fun `a tick after the query cleared waits for the next clear`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()
        viewModel.beginSelection()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()
        viewModel.toggleArticleSelection("2")
        viewModel.setSearchQuery("")
        advanceUntilIdle()

        // Lauch is ticked while the list is already unqueried, so it stays put ...
        viewModel.toggleArticleSelection("4")
        advanceUntilIdle()
        assertEquals(
            listOf("Braeburn Apfel", "Topaz Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )

        // ... until a query comes and goes again, which re-takes the ordering.
        viewModel.setSearchQuery("x")
        advanceUntilIdle()
        viewModel.setSearchQuery("")
        advanceUntilIdle()
        assertEquals(
            listOf("Braeburn Apfel", "Lauch", "Topaz Apfel", "Möhren"),
            names(viewModel)
        )
    }

    @Test
    fun `no selection mode means no reordering`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()
        viewModel.setSearchQuery("")
        advanceUntilIdle()

        assertEquals(
            listOf("Topaz Apfel", "Braeburn Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )
    }

    @Test
    fun `leaving selection mode gives the catalogue order back`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()
        viewModel.beginSelection()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()
        viewModel.toggleArticleSelection("2")
        viewModel.setSearchQuery("")
        advanceUntilIdle()
        assertEquals("Braeburn Apfel", names(viewModel).first())

        viewModel.clearSelection()
        advanceUntilIdle()

        assertEquals(
            listOf("Topaz Apfel", "Braeburn Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )
        assertEquals(emptySet(), viewModel.selectedArticleIds.value)
    }

    @Test
    fun `beginSelection drops a selection left over from the last mode`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.beginSelection()
        viewModel.toggleArticleSelection("1")
        assertEquals(setOf("1"), viewModel.selectedArticleIds.value)

        viewModel.beginSelection()
        advanceUntilIdle()

        assertEquals(emptySet(), viewModel.selectedArticleIds.value)
        assertEquals(
            listOf("Topaz Apfel", "Braeburn Apfel", "Möhren", "Lauch"),
            names(viewModel)
        )
    }

    // ===== What the dropdown is hiding =====

    @Test
    fun `an empty result counts the matches the dropdown is hiding`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        // Braeburn is withdrawn, so Verfügbar + "braeburn" is empty -- but the article
        // is there, and the screen has to be able to say so.
        viewModel.setFilter(ProductFilter.AVAILABLE)
        viewModel.setSearchQuery("braeburn")
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        assertEquals(emptyList(), state.data.recentArticles)
        assertEquals(1, state.data.matchesIgnoringAvailability)
    }

    @Test
    fun `the hidden count respects the category chip`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        // Braeburn is Obst, so a Gemüse chip must not count it as reachable.
        viewModel.setFilter(ProductFilter.AVAILABLE)
        viewModel.setSelectedCategory("Gemüse")
        viewModel.setSearchQuery("braeburn")
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        assertEquals(0, state.data.matchesIgnoringAvailability)
    }

    @Test
    fun `nothing is hidden when the dropdown is already open`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        // seedCatalog opens the dropdown to ALL, so the two counts agree and the
        // screen has nothing to offer.
        assertEquals(2, state.data.recentArticles.size)
        assertEquals(2, state.data.matchesIgnoringAvailability)
    }

    @Test
    fun `totalProducts stays the whole catalog while the list is filtered`() = runTest {
        authRepository.setCurrentUserId("seller_123")
        val viewModel = createViewModel()
        advanceUntilIdle()
        seedCatalog(viewModel)
        advanceUntilIdle()

        viewModel.setSearchQuery("apfel")
        advanceUntilIdle()

        val state = viewModel.overviewState.value
        assertIs<AsyncState.Success<OverviewData>>(state)
        assertEquals(4, state.data.totalProducts)
        assertEquals(2, state.data.recentArticles.size)
    }
}

// ===== Test Fakes =====

class FakeProductImportService : ProductImportService {
    private var products: List<Product> = emptyList()
    var shouldFailParse = false
    var failureMessage = "Parse failed"

    override val formatName: String = "Test"

    fun setProducts(products: List<Product>) {
        this.products = products
    }

    fun reset() {
        products = emptyList()
        shouldFailParse = false
        failureMessage = "Parse failed"
    }

    override fun parse(fileContent: String): List<Product> {
        if (shouldFailParse) {
            throw Exception(failureMessage)
        }
        return products
    }
}
