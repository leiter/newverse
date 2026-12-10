package com.together.newverse.di

import com.together.newverse.data.config.defaultSellerId
import com.together.newverse.data.fake.FakeBackend
import com.together.newverse.data.fake.FakeBackendSession
import com.together.newverse.data.fake.FakeScenario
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
    single<AuthRepository> { backend.auth }
    single<ArticleRepository> { backend.articles }
    single<SellerArticleRepository> { backend.sellerArticles }
    single<SaleRepository> { backend.sales }
    single<StockRepository> { backend.stock }
    single<OrderRepository> { backend.orders }
    single<MarketRepository> { backend.markets }
    single<SellerUiActionRepository> { backend.uiActions }
    single<SellerInboxRepository> { backend.inbox }
    single<ProfileRepository> { backend.profiles }
    single<StorageRepository> { backend.storage }
    single<InvitationRepository> { backend.invitations }
    single<SellerEventRepository> { backend.events }
    single<MessageRepository> { backend.messages }
    single<BuyerContactRepository> { backend.contacts }
    single<BrandRepository> { backend.brand }
    // In memory: a fake brand must never reach the device's real cache.
    single<BrandCache> { InMemoryBrandCache() }
}

/**
 * Reads the launch choice and, in fake mode, returns the module to load last.
 * Null means the real backend: always in a release build, whatever was passed.
 *
 * @param backend the `backend` launch value; only `fake` changes anything.
 * @param scenario the `scenario` launch value, a [FakeScenario.key].
 */
fun selectFakeBackend(backend: String?, scenario: String?): Module? {
    if (!isDebugBuild || backend != "fake") return null
    val fake = FakeBackend.build(
        scenario = FakeScenario.of(scenario),
        sellerId = defaultSellerId,
        asSeller = BuildKonfig.IS_SELL_APP,
    )
    FakeBackendSession.start(fake)
    Log.w("FakeBackend") { "Running on ${fake.label}: no Firebase reads or writes" }
    return fakeBackendModule(fake)
}
