package com.together.newverse.data.fake

import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.BuyerProfile
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.SellerProfile
import com.together.newverse.domain.repository.ArticleRepository
import com.together.newverse.domain.repository.BrandDocument
import com.together.newverse.domain.repository.BrandRepository
import com.together.newverse.domain.repository.MarketRepository
import com.together.newverse.domain.repository.OrderRepository
import com.together.newverse.domain.repository.ProfileRepository
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow

/*
 * Decorators that put [Faults] on the fakes, one per faultable area. Each overrides
 * the reads a screen loads from and the writes a user triggers; everything else is
 * delegated untouched. Wired by `fakeBackendModule` only when a fault is given.
 */

class FaultyArticleRepository(private val inner: ArticleRepository, private val faults: Faults) :
    ArticleRepository by inner {
    private val area = FaultArea.ARTICLES
    override fun observeArticles(sellerId: String): Flow<Article> = faults.flow(area, inner.observeArticles(sellerId))
    override fun getArticles(sellerId: String): Flow<Article> = faults.flow(area, inner.getArticles(sellerId))
    override suspend fun getArticle(sellerId: String, articleId: String): Result<Article> =
        faults.call(area) { inner.getArticle(sellerId, articleId) }
    override suspend fun saveArticle(sellerId: String, article: Article): Result<Unit> =
        faults.call(area) { inner.saveArticle(sellerId, article) }
}

class FaultyOrderRepository(private val inner: OrderRepository, private val faults: Faults) :
    OrderRepository by inner {
    private val area = FaultArea.ORDERS
    override fun observeSellerOrders(sellerId: String): Flow<List<Order>> =
        faults.flow(area, inner.observeSellerOrders(sellerId))
    override fun observeBuyerOrders(sellerId: String, placedOrderIds: Map<String, String>, isDemo: Boolean): Flow<List<Order>> =
        faults.flow(area, inner.observeBuyerOrders(sellerId, placedOrderIds, isDemo))
    override suspend fun getBuyerOrders(sellerId: String, placedOrderIds: Map<String, String>, isDemo: Boolean): Result<List<Order>> =
        faults.call(area) { inner.getBuyerOrders(sellerId, placedOrderIds, isDemo) }
    override suspend fun placeOrder(order: Order): Result<Order> = faults.call(area) { inner.placeOrder(order) }
    override suspend fun updateOrder(order: Order): Result<Unit> = faults.call(area) { inner.updateOrder(order) }
    override suspend fun loadOrder(sellerId: String, orderId: String, orderPath: String): Result<Order> =
        faults.call(area) { inner.loadOrder(sellerId, orderId, orderPath) }
    override suspend fun getOpenEditableOrder(sellerId: String, placedOrderIds: Map<String, String>, isDemo: Boolean): Result<Order?> =
        faults.call(area) { inner.getOpenEditableOrder(sellerId, placedOrderIds, isDemo) }
    override suspend fun getUpcomingOrder(sellerId: String, placedOrderIds: Map<String, String>, isDemo: Boolean): Result<Order?> =
        faults.call(area) { inner.getUpcomingOrder(sellerId, placedOrderIds, isDemo) }
}

class FaultyProfileRepository(private val inner: ProfileRepository, private val faults: Faults) :
    ProfileRepository by inner {
    private val area = FaultArea.PROFILE
    override fun observeBuyerProfile(): Flow<BuyerProfile?> = faults.flow(area, inner.observeBuyerProfile())
    override suspend fun getBuyerProfile(): Result<BuyerProfile> = faults.call(area) { inner.getBuyerProfile() }
    override suspend fun saveBuyerProfile(profile: BuyerProfile): Result<BuyerProfile> =
        faults.call(area) { inner.saveBuyerProfile(profile) }
    override suspend fun getSellerProfile(sellerId: String): Result<SellerProfile> =
        faults.call(area) { inner.getSellerProfile(sellerId) }
    override suspend fun saveSellerProfile(profile: SellerProfile): Result<Unit> =
        faults.call(area) { inner.saveSellerProfile(profile) }
}

class FaultyMarketRepository(private val inner: MarketRepository, private val faults: Faults) :
    MarketRepository by inner {
    private val area = FaultArea.MARKETS
    override fun observeMarkets(sellerId: String): Flow<List<Market>> = faults.flow(area, inner.observeMarkets(sellerId))
    override suspend fun getMarkets(sellerId: String, includeInactive: Boolean): Result<List<Market>> =
        faults.call(area) { inner.getMarkets(sellerId, includeInactive) }
    override suspend fun saveMarket(sellerId: String, market: Market): Result<Unit> =
        faults.call(area) { inner.saveMarket(sellerId, market) }
}

class FaultyBrandRepository(private val inner: BrandRepository, private val faults: Faults) :
    BrandRepository by inner {
    private val area = FaultArea.BRAND
    override fun observeTheme(sellerId: String): Flow<StoredDocument<ThemeSpec>> = faults.flow(area, inner.observeTheme(sellerId))
    override fun observeIdentity(sellerId: String): Flow<StoredDocument<BrandIdentity>> =
        faults.flow(area, inner.observeIdentity(sellerId))
    override suspend fun saveTheme(sellerId: String, theme: ThemeSpec): Result<Unit> =
        faults.call(area) { inner.saveTheme(sellerId, theme) }
    override suspend fun saveIdentity(sellerId: String, identity: BrandIdentity): Result<Unit> =
        faults.call(area) { inner.saveIdentity(sellerId, identity) }
    override suspend fun remove(sellerId: String, document: BrandDocument): Result<Unit> =
        faults.call(area) { inner.remove(sellerId, document) }
}
