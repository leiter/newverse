package com.together.newverse.di

import com.together.newverse.data.brand.BundledBrands
import com.together.newverse.data.config.defaultSellerId
import com.together.newverse.data.fake.FakeBackend
import com.together.newverse.data.fake.FakeBackendSession
import com.together.newverse.data.fake.FakeScenario
import com.together.newverse.data.fake.FaultyArticleRepository
import com.together.newverse.data.fake.FaultyBrandRepository
import com.together.newverse.data.fake.FaultyMarketRepository
import com.together.newverse.data.fake.FaultyOrderRepository
import com.together.newverse.data.fake.FaultyProfileRepository
import com.together.newverse.data.fake.Faults
import com.together.newverse.data.fake.InMemoryBrandCache
import com.together.newverse.domain.repository.ArticleRepository
import com.together.newverse.domain.repository.BrandCache
import com.together.newverse.domain.repository.BrandRepository
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.BuyerContactRepository
import com.together.newverse.domain.repository.InvitationRepository
import com.together.newverse.domain.repository.MarketRepository
import com.together.newverse.domain.repository.MessageRepository
import com.together.newverse.domain.repository.OrderRepository
import com.together.newverse.domain.repository.ProfileRepository
import com.together.newverse.domain.repository.SaleRepository
import com.together.newverse.domain.repository.SellerArticleRepository
import com.together.newverse.domain.repository.SellerEventRepository
import com.together.newverse.domain.repository.SellerInboxRepository
import com.together.newverse.domain.repository.SellerUiActionRepository
import com.together.newverse.domain.repository.StockRepository
import com.together.newverse.domain.repository.StorageRepository
import com.together.newverse.shared.BuildKonfig
import com.together.newverse.util.Log
import com.together.newverse.util.isDebugBuild
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Replaces every Firebase-backed binding with the fakes of one [FakeBackend]. Loaded
 * after the platform and flavour modules, so its definitions win. The basket stays
 * the real in-memory one: it never talked to Firebase.
 */
fun fakeBackendModule(backend: FakeBackend): Module = module {
    val faults = backend.faults
    single<AuthRepository> { backend.auth }
    single<ArticleRepository> { if (faults.isEmpty) backend.articles else FaultyArticleRepository(backend.articles, faults) }
    single<SellerArticleRepository> { backend.sellerArticles }
    single<SaleRepository> { backend.sales }
    single<StockRepository> { backend.stock }
    single<OrderRepository> { if (faults.isEmpty) backend.orders else FaultyOrderRepository(backend.orders, faults) }
    single<MarketRepository> { if (faults.isEmpty) backend.markets else FaultyMarketRepository(backend.markets, faults) }
    single<SellerUiActionRepository> { backend.uiActions }
    single<SellerInboxRepository> { backend.inbox }
    single<ProfileRepository> { if (faults.isEmpty) backend.profiles else FaultyProfileRepository(backend.profiles, faults) }
    single<StorageRepository> { backend.storage }
    single<InvitationRepository> { backend.invitations }
    single<SellerEventRepository> { backend.events }
    single<MessageRepository> { backend.messages }
    single<BuyerContactRepository> { backend.contacts }
    single<BrandRepository> { if (faults.isEmpty) backend.brand else FaultyBrandRepository(backend.brand, faults) }
    // In memory: a fake brand must never reach the device's real cache.
    single<BrandCache> { InMemoryBrandCache() }
    single<com.together.newverse.domain.repository.ScreenSpecRepository> { backend.screens }
}

/**
 * Reads the launch choice and, in fake mode, returns the module to load last.
 * Null means the real backend: always in a release build, whatever was passed.
 *
 * @param backend the `backend` launch value; only `fake` changes anything.
 * @param scenario the `scenario` launch value, a [FakeScenario.key].
 * @param fault the `fault` launch value, e.g. `orders:denied,articles:slow` ([Faults.parse]).
 * @param snapshot an RTDB export to seed from instead of [scenario], as `name to json`;
 *   the launchers read it from the app's own files ([FakeScenario.SNAPSHOT]).
 * @param user who is signed in on a snapshot; null for the default.
 */
fun selectFakeBackend(
    backend: String?,
    scenario: String?,
    fault: String? = null,
    snapshot: Pair<String, String>? = null,
    user: String? = null,
    /** A brand pack to start with (`brands/<id>`), for the debug brand switcher. */
    brand: String? = null,
): Module? {
    if (!isDebugBuild || backend != "fake") return null
    if (brand != null && !BundledBrands.select(brand)) {
        Log.w("FakeBackend") { "brand '$brand' is not in this build (${BundledBrands.ids}); keeping ${BundledBrands.active.id}" }
    }
    val fake = if (snapshot != null) {
        FakeBackend.fromSnapshot(snapshot.second, snapshot.first, defaultSellerId, BuildKonfig.IS_SELL_APP, user)
    } else {
        FakeBackend.build(
            scenario = FakeScenario.of(scenario),
            sellerId = defaultSellerId,
            asSeller = BuildKonfig.IS_SELL_APP,
        )
    }.apply { faults = Faults.parse(fault) }
    FakeBackendSession.start(fake)
    Log.w("FakeBackend") { "Running on ${fake.label}: no Firebase reads or writes" }
    return fakeBackendModule(fake)
}
