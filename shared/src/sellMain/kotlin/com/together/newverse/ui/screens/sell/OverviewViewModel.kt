package com.together.newverse.ui.screens.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.service.ProductImportService
import com.together.newverse.data.parser.TerraAllergenSheet
import com.together.newverse.data.service.AllergenMerge
import com.together.newverse.domain.model.AllergenProfile
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import kotlin.time.Clock
import com.together.newverse.domain.model.Product
import com.together.newverse.domain.model.SellerArticle
import com.together.newverse.domain.model.filterByQuery
import com.together.newverse.domain.model.presentCategories
import com.together.newverse.domain.model.toSellerArticle
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.OrderRepository
import com.together.newverse.domain.repository.SellerArticleRepository
import com.together.newverse.util.SpreadsheetParts
import com.together.newverse.ui.state.core.AsyncState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.getString
import com.together.newverse.util.Log


private const val TAG = "OverviewVM"

/**
 * ViewModel for Seller Overview/Dashboard screen
 */
class OverviewViewModel(
    private val sellerArticleRepository: SellerArticleRepository,
    private val orderRepository: OrderRepository,
    private val authRepository: AuthRepository,
    private val productImportService: ProductImportService
) : ViewModel() {

    private val _overviewState = MutableStateFlow<AsyncState<OverviewData>>(AsyncState.Loading)
    val overviewState: StateFlow<AsyncState<OverviewData>> = _overviewState.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    // Verfügbar, not Alle. What the seller is looking at the Sortiment for is the shop
    // as the buyer sees it; a withdrawn article is one they have already decided about,
    // and during a tryout phase the withdrawn rows outnumber the live ones several to
    // one (25 of 99 at the time of writing). The dropdown still reaches all three, and
    // "Zurücksetzen" in the empty state widens to ALL rather than back to this default,
    // so the button cannot land the seller on a second empty list.
    private val _currentFilter = MutableStateFlow(ProductFilter.AVAILABLE)
    val currentFilter: StateFlow<ProductFilter> = _currentFilter.asStateFlow()

    // Driven from the UI exactly as [setFilter] is: the search field sits in the top
    // bar and the chip row in the screen, and both forward to here so that all three
    // filters are applied in one place and can be tested without a composition.
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<String?>(null)

    // Which rows are ticked in selection mode. It lives here rather than in the screen
    // because the list's order depends on it, and the order is worked out in
    // [updateUiState] with everything else.
    private val _selectedArticleIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedArticleIds: StateFlow<Set<String>> = _selectedArticleIds.asStateFlow()

    // The selection as it was when the current unqueried list was built -- *not* the
    // live one. With an empty query the ticked rows are floated to the top, which is
    // what makes "search, tick, clear, see what you picked" work; doing it live would
    // mean a row leaping from position 40 to the top the instant it was tapped, taking
    // thirty-nine others down with it under the seller's finger. So it is re-taken at
    // the moments the ordering is worth re-doing -- a mode starting, a query being
    // cleared -- and is otherwise left alone while the seller keeps ticking.
    private var pinnedArticleIds: Set<String> = emptySet()

    private var articles = listOf<SellerArticle>()
    private var activeOrdersCount = 0
    private var allOrders = listOf<Order>()
    private var loadJob: Job? = null

    init {
        loadOverview()
    }

    private fun loadOverview() {
        // A refresh replaces the listeners instead of stacking another pair.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _overviewState.value = AsyncState.Loading

            // Verify user is authenticated
            val currentUserId = authRepository.getCurrentUserId()
            if (currentUserId == null) {
                _overviewState.value = AsyncState.Error("Not authenticated")
                return@launch
            }

            val sellerId = currentUserId

            // Observe both articles and orders
            launch {
                sellerArticleRepository.observeSellerArticles(sellerId)
                    .catch { e ->
                        _overviewState.value = AsyncState.Error("Failed to load articles: ${e.message}", e)
                    }
                    .collect { catalog ->
                        articles = catalog
                        updateUiState()
                    }
            }

            launch {
                // Observe orders for current seller
                orderRepository.observeSellerOrders(sellerId)
                    .catch { e ->
                        Log.w(TAG) { "Failed to load orders: ${e.message}" }
                        // Don't fail the whole screen, just show 0 orders
                    }
                    .collect { orders ->
                        allOrders = orders
                        activeOrdersCount = orders.count { isUpcomingPlacedOrder(it) }
                        Log.d(TAG) { "Active orders count: $activeOrdersCount (total: ${orders.size})" }

                        // Update UI state with current data
                        updateUiState()
                    }
            }
        }
    }

    private fun updateUiState() {
        val publicArticles = articles.map { it.article }

        // The three filters narrow, they do not override: the availability dropdown,
        // the category chip and the search query all have to hold at once, so
        // Verfügbar + Obst + "apfel" is the available apples and nothing else.
        val byAvailability = when (_currentFilter.value) {
            ProductFilter.ALL -> publicArticles
            ProductFilter.AVAILABLE -> publicArticles.filter { it.available }
            ProductFilter.NOT_AVAILABLE -> publicArticles.filter { !it.available }
        }
        val category = _selectedCategory.value
        val byCategory =
            if (category == null) byAvailability
            else byAvailability.filter { it.category.equals(category, ignoreCase = true) }
        // includeProductId: the seller has the Terra article number on the invoice in
        // front of them, so it is a search key here even though it is not for buyers.
        val filteredArticles = byCategory.filterByQuery(_searchQuery.value, includeProductId = true)

        // Ticked rows first while there is no query. sortedBy is stable, so within
        // each of the two groups the catalogue order is untouched. See
        // [pinnedArticleIds] for why this reads a snapshot and not the live selection.
        val ordered =
            if (_searchQuery.value.isBlank() && pinnedArticleIds.isNotEmpty()) {
                filteredArticles.sortedBy { if (it.id in pinnedArticleIds) 0 else 1 }
            } else {
                filteredArticles
            }

        // The same query and chip with the availability step left out: how many
        // articles the seller would reach by widening the dropdown. The screen says so
        // instead of reporting a bare "nothing found" for an article that exists and is
        // merely withdrawn -- which, since the dropdown opens on Verfügbar, is the most
        // likely one to be searched for.
        val categoryOnly =
            if (category == null) publicArticles
            else publicArticles.filter { it.category.equals(category, ignoreCase = true) }
        val matchesIgnoringAvailability =
            categoryOnly.filterByQuery(_searchQuery.value, includeProductId = true).size

        _overviewState.value = AsyncState.Success(
            OverviewData(
                totalProducts = articles.size,
                activeOrders = activeOrdersCount,
                totalRevenue = calculateTotalRevenue(),
                recentArticles = ordered,
                matchesIgnoringAvailability = matchesIgnoringAvailability,
                // From the whole catalog on purpose: derived from the filtered list,
                // picking a chip would leave that chip as the only one on screen.
                categories = publicArticles.presentCategories(),
                selectedCategory = category,
                searchQuery = _searchQuery.value,
                recentOrders = allOrders
                    .filter { isUpcomingPlacedOrder(it) }
                    .sortedByDescending { it.pickUpDate }
                    .take(5)
            )
        )
    }

    private fun isUpcomingPlacedOrder(order: Order): Boolean {
        if (order.origin.isDemo) return false
        if (order.status != OrderStatus.PLACED && order.status != OrderStatus.LOCKED) return false
        return order.pickUpDate > Clock.System.now().toEpochMilliseconds()
    }

    private fun calculateTotalRevenue(): Double {
        return allOrders
            .filter { isUpcomingPlacedOrder(it) }
            .flatMap { it.articles }
            .sumOf { it.getTotalPrice() }
    }

    fun setFilter(filter: ProductFilter) {
        _currentFilter.value = filter
        updateUiState()
    }

    fun setSearchQuery(query: String) {
        if (_searchQuery.value == query) return
        // Going from a query to none is the moment the seller wants to see what they
        // picked, so that is when the ordering is re-taken.
        if (query.isBlank() && _searchQuery.value.isNotBlank()) {
            pinnedArticleIds = _selectedArticleIds.value
        }
        _searchQuery.value = query
        updateUiState()
    }

    /**
     * A selection mode has started: nothing is ticked and nothing is pinned.
     *
     * Called instead of [clearSelection] so that entering a mode and leaving one are
     * two readable things at the call site rather than the same one twice.
     */
    fun beginSelection() {
        pinnedArticleIds = emptySet()
        if (_selectedArticleIds.value.isNotEmpty()) {
            _selectedArticleIds.value = emptySet()
        }
        updateUiState()
    }

    /** Tick or untick one row. Deliberately does not re-order the list -- see
     * [pinnedArticleIds]. */
    fun toggleArticleSelection(articleId: String) {
        val current = _selectedArticleIds.value
        _selectedArticleIds.value =
            if (articleId in current) current - articleId else current + articleId
    }

    /** Selection mode is over: the ticks go, and so does the ordering they caused. */
    fun clearSelection() {
        val hadPins = pinnedArticleIds.isNotEmpty()
        pinnedArticleIds = emptySet()
        _selectedArticleIds.value = emptySet()
        if (hadPins) updateUiState()
    }

    /** null clears the chip, showing every category the other two filters allow. */
    fun setSelectedCategory(category: String?) {
        if (_selectedCategory.value == category) return
        _selectedCategory.value = category
        updateUiState()
    }

    fun refresh() {
        articles = emptyList()
        activeOrdersCount = 0
        allOrders = emptyList()
        loadOverview()
    }

    fun deleteArticles(articleIds: Set<String>) {
        viewModelScope.launch {
            // Get current seller ID
            val sellerId = authRepository.getCurrentUserId()
            if (sellerId == null) {
                Log.e(TAG) { "Cannot delete articles: User not authenticated" }
                _overviewState.value = AsyncState.Error("Authentication required to delete products")
                return@launch
            }

            // Delete each article from Firebase
            articleIds.forEach { articleId ->
                try {
                    Log.d(TAG) { "Deleting article from Firebase: $articleId" }
                    val result = sellerArticleRepository.deleteSellerArticle(sellerId, articleId)
                    result.onSuccess {
                        Log.d(TAG) { "Successfully deleted article: $articleId" }
                        // Remove from local list
                        articles = articles.filterNot { it.id == articleId }
                    }.onFailure { error ->
                        Log.e(TAG) { "Failed to delete article $articleId: ${error.message}" }
                    }
                } catch (e: Exception) {
                    Log.e(TAG) { "Exception deleting article $articleId: ${e.message}" }
                    e.printStackTrace()
                }
            }

            // Update UI state after all deletions
            updateUiState()
        }
    }

    fun updateArticlesAvailability(articleIds: Set<String>, available: Boolean) {
        viewModelScope.launch {
            // Get current seller ID
            val sellerId = authRepository.getCurrentUserId()
            if (sellerId == null) {
                Log.e(TAG) { "Cannot update articles: User not authenticated" }
                _overviewState.value = AsyncState.Error("Authentication required to update products")
                return@launch
            }

            Log.d(TAG) { "Updating ${articleIds.size} articles to available=$available" }

            // Update each article's availability in Firebase
            articleIds.forEach { articleId ->
                try {
                    // Find the article in local list
                    val stored = articles.find { it.id == articleId }
                    val article = stored?.article
                    if (stored != null && article != null) {
                        // What the seller edits here is their *intent*. The public
                        // flag is derived from it and the stock ledger
                        // (`StockAvailability.kt`), so for a gated article it is left
                        // to the correction pass, which is the only place that knows
                        // what is on the shelf.
                        //
                        // Switching off is published at once either way: narrowing is
                        // always safe, and a seller who hides an article expects it
                        // gone now rather than once the stock screen catches up.
                        val publicAvailable = when {
                            !available -> false
                            stored.stockGated -> article.available
                            else -> true
                        }
                        val updatedArticle = article.copy(available = publicAvailable)
                        Log.d(TAG) {
                            "Updating article in Firebase: ${article.productName} (id=$articleId) -> " +
                                "intent=$available, public=$publicAvailable, gated=${stored.stockGated}"
                        }

                        // The private half is only written when it is known: the
                        // intent lives there beside the purchase price, and a save
                        // from a state where it was null would wipe it. Where it is
                        // unknown the public flag alone is written, as before.
                        val updatedData = stored.sellerData?.copy(sellerAvailable = available)
                        if (updatedData == null) {
                            Log.w(TAG) { "Article $articleId has no seller data loaded; intent not recorded" }
                        }
                        val result = sellerArticleRepository.saveSellerArticle(
                            sellerId,
                            SellerArticle(article = updatedArticle, sellerData = updatedData)
                        )
                        result.onSuccess {
                            Log.d(TAG) { "Successfully updated article: ${article.productName}" }
                            // Update local list
                            articles = articles.map {
                                if (it.id == articleId) {
                                    it.copy(article = updatedArticle, sellerData = updatedData ?: it.sellerData)
                                } else it
                            }
                        }.onFailure { error ->
                            Log.e(TAG) { "Failed to update article $articleId: ${error.message}" }
                        }
                    } else {
                        Log.w(TAG) { "Article $articleId not found in local list" }
                    }
                } catch (e: Exception) {
                    Log.e(TAG) { "Exception updating article $articleId: ${e.message}" }
                    e.printStackTrace()
                }
            }

            // Update UI state after all updates
            updateUiState()
        }
    }

    /**
     * Allergen declarations from the last price list spreadsheet read, by article
     * number. Kept across imports so the seller may pick the two files in either order.
     */
    private var allergenProfiles: Map<String, AllergenProfile> = emptyMap()

    /** How many articles the last spreadsheet actually declared anything for. */
    private val _allergenSheetSize = MutableStateFlow(0)
    val allergenSheetSize: StateFlow<Int> = _allergenSheetSize.asStateFlow()

    /**
     * Read the allergen columns out of a picked price list spreadsheet.
     *
     * The BNN edition of the same list carries no allergens, so this supplements it.
     * If a preview is already open the profiles are merged into it straight away,
     * which is what makes the order of the two picks not matter.
     */
    fun setAllergenSheet(parts: Map<String, String>) {
        viewModelScope.launch {
            try {
                val sheet = SpreadsheetParts.sheetOf(parts)
                if (sheet == null) {
                    Log.w(TAG) { "Spreadsheet has no worksheet part" }
                    return@launch
                }
                val profiles = TerraAllergenSheet()
                    .parse(sheet, SpreadsheetParts.sharedStringsOf(parts))
                Log.d(TAG) { "Read allergens for ${profiles.size} articles" }
                allergenProfiles = profiles
                _allergenSheetSize.value = profiles.size

                // Fill in a preview that is already on screen.
                val open = _importState.value
                if (open is ImportState.Preview) {
                    _importState.value =
                        ImportState.Preview(AllergenMerge.apply(open.products, profiles))
                }
            } catch (e: Exception) {
                Log.e(TAG) { "Failed to read allergens: ${e.message}" }
            }
        }
    }

    /**
     * Parse products from BNN file content and prepare for preview
     */
    fun parseProducts(fileContent: String) {
        viewModelScope.launch {
            _importState.value = ImportState.Parsing

            try {
                val parsed = productImportService.parse(fileContent)
                // A spreadsheet read before the price list still applies: it is keyed
                // by article number, not by the order the seller picked the files in.
                val products = AllergenMerge.apply(parsed, allergenProfiles)
                Log.d(TAG) {
                    "Parsed ${products.size} products from BNN file, " +
                        "${AllergenMerge.coverage(products, allergenProfiles)} with allergens"
                }

                if (products.isEmpty()) {
                    _importState.value = ImportState.Error(
                        getStringOrFallback(Res.string.import_no_products_found, "No products found")
                    )
                    return@launch
                }

                // Show preview with parsed products
                _importState.value = ImportState.Preview(products)

            } catch (e: Exception) {
                Log.e(TAG) { "Parse failed: ${e.message}" }
                _importState.value = ImportState.Error(
                    getStringOrFallback(Res.string.import_file_read_error, "File read error: ${e.message}", e.message ?: "")
                )
            }
        }
    }

    /**
     * Import selected products from preview
     */
    fun importSelectedProducts(products: List<Product>) {
        viewModelScope.launch {
            _importState.value = ImportState.Importing

            // Verify user is authenticated
            val currentUserId = authRepository.getCurrentUserId()
            if (currentUserId == null) {
                Log.e(TAG) { "Cannot import products: User not authenticated" }
                _importState.value = ImportState.Error(
                    getStringOrFallback(Res.string.import_auth_required, "Authentication required")
                )
                return@launch
            }

            val sellerId = currentUserId

            try {
                // One atomic update: the whole selection is imported, or none of it.
                val result = sellerArticleRepository.saveSellerArticles(
                    sellerId,
                    products.map { it.toSellerArticle() }
                )
                result.onSuccess { ids ->
                    Log.d(TAG) { "Imported ${ids.size} products" }
                    _importState.value = ImportState.Success(importedCount = ids.size, errorCount = 0)
                }.onFailure { error ->
                    Log.e(TAG) { "Import failed: ${error.message}" }
                    _importState.value = ImportState.Success(importedCount = 0, errorCount = products.size)
                }
            } catch (e: Exception) {
                Log.e(TAG) { "Import failed: ${e.message}" }
                _importState.value = ImportState.Error(
                    getStringOrFallback(Res.string.import_failed, "Import failed: ${e.message}", e.message ?: "")
                )
            }
        }
    }

    /**
     * Reset import state to idle
     */
    fun resetImportState() {
        _importState.value = ImportState.Idle
    }

    /**
     * Safely get a localized string, falling back to a default if resources are unavailable.
     */
    private suspend fun getStringOrFallback(
        resource: org.jetbrains.compose.resources.StringResource,
        fallback: String,
        vararg formatArgs: Any
    ): String {
        return try {
            if (formatArgs.isNotEmpty()) getString(resource, *formatArgs) else getString(resource)
        } catch (_: Exception) {
            fallback
        }
    }
}

/**
 * State for product import operation
 */
sealed interface ImportState {
    data object Idle : ImportState
    data object Parsing : ImportState
    data class Preview(val products: List<Product>) : ImportState
    data object Importing : ImportState
    data class Success(val importedCount: Int, val errorCount: Int) : ImportState
    data class Error(val message: String) : ImportState
}

/**
 * Data class containing overview/dashboard data
 */
data class OverviewData(
    val totalProducts: Int,
    val activeOrders: Int,
    val totalRevenue: Double,
    /** The list after availability, category and query have all been applied. */
    val recentArticles: List<Article>,
    /**
     * How many articles the query and the category chip match when the availability
     * dropdown is ignored. Equal to `recentArticles.size` while the dropdown is on
     * ALL; larger than it is the only interesting case, and it is what lets an empty
     * list offer to widen rather than claim there is nothing.
     */
    val matchesIgnoringAvailability: Int = 0,
    val recentOrders: List<Order>,
    /** Every category in use in the catalog, for the chip row. */
    val categories: List<String> = emptyList(),
    val selectedCategory: String? = null,
    val searchQuery: String = ""
) {
    /**
     * Whether the search is narrowing the list — the query or the category chip.
     *
     * The availability dropdown is deliberately not part of this: it carries its own
     * visible label, so the screen can say what it is doing without asking here. A
     * caller deciding whether an empty list means "no articles" has to consider the
     * dropdown as well.
     */
    val isSearchNarrowed: Boolean
        get() = selectedCategory != null || searchQuery.isNotBlank()
}

/**
 * Filter options for product list
 */
enum class ProductFilter {
    ALL,
    AVAILABLE,
    NOT_AVAILABLE
}
