package com.together.newverse.di

import com.together.newverse.data.config.OrderReminderStorage
import com.together.newverse.data.config.StockReminderStorage
import com.together.newverse.data.config.AnnouncementDismissalStorage
import com.together.newverse.data.config.PendingInviteTokenStorage
import com.together.newverse.domain.reminder.AndroidOrderReminderScheduler
import com.together.newverse.domain.reminder.AndroidStockReminderScheduler
import com.together.newverse.domain.reminder.OrderReminderScheduler
import com.together.newverse.domain.reminder.StockReminderScheduler
import com.together.newverse.data.config.DefaultOrderScheduleConfig
import com.together.newverse.data.config.DefaultProductCatalogConfig
import com.together.newverse.data.config.DefaultSellerConfig
import com.together.newverse.data.config.DemoOrderStorage
import com.together.newverse.data.config.SellerIdStorage
import com.together.newverse.data.repository.GitLiveArticleRepository
import com.together.newverse.data.repository.GitLiveAuthRepository
import com.together.newverse.data.repository.GitLiveOrderRepository
import com.together.newverse.data.repository.GitLiveMarketRepository
import com.together.newverse.data.repository.GitLiveSellerInboxRepository
import com.together.newverse.data.repository.GitLiveSellerUiActionRepository
import com.together.newverse.data.repository.GitLiveProfileRepository
import com.together.newverse.data.repository.GitLiveSaleRepository
import com.together.newverse.data.repository.GitLiveStockRepository
import com.together.newverse.data.repository.GitLiveSellerArticleRepository
import com.together.newverse.data.repository.InMemoryBasketRepository
import com.together.newverse.data.repository.PlatformStorageRepository
import com.together.newverse.domain.config.OrderScheduleConfig
import com.together.newverse.domain.config.ProductCatalogConfig
import com.together.newverse.domain.config.SellerConfig
import com.together.newverse.domain.repository.ArticleRepository
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.BasketRepository
import com.together.newverse.domain.repository.OrderRepository
import com.together.newverse.domain.repository.MarketRepository
import com.together.newverse.domain.repository.SellerInboxRepository
import com.together.newverse.domain.repository.SellerUiActionRepository
import com.together.newverse.domain.repository.ProfileRepository
import com.together.newverse.domain.repository.SaleRepository
import com.together.newverse.domain.repository.StockRepository
import com.together.newverse.domain.repository.SellerArticleRepository
import com.together.newverse.domain.repository.StorageRepository
import com.together.newverse.util.FileSharer
import com.together.newverse.util.TextFileSharer
import org.koin.dsl.module

/**
 * Android-specific domain module that provides GitLive implementations
 * of repositories for production use (cross-platform Firebase support).
 */
val androidDomainModule = module {
    // Configs
    single { SellerIdStorage(get()) }
    single { DemoOrderStorage(get()) }
    single { PendingInviteTokenStorage(get()) }
    single { AnnouncementDismissalStorage(get()) }
    single { OrderReminderStorage(get()) }
    single<OrderReminderScheduler> { AndroidOrderReminderScheduler(get(), get()) }
    single { StockReminderStorage(get()) }
    single<StockReminderScheduler> { AndroidStockReminderScheduler(get(), get()) }
    single<SellerConfig> { DefaultSellerConfig() }
    single<OrderScheduleConfig> { DefaultOrderScheduleConfig() }
    single<ProductCatalogConfig> { DefaultProductCatalogConfig() }

    // Auth Repository - GitLive cross-platform implementation
    single<AuthRepository> { GitLiveAuthRepository() }

    // Basket Repository - Using in-memory implementation
    single<BasketRepository> { InMemoryBasketRepository() }

    // Article Repository - GitLive cross-platform implementation
    single<ArticleRepository> {
        GitLiveArticleRepository(get<AuthRepository>(), get<SellerConfig>())
    }

    // Seller view of articles: public and seller-only halves, written atomically
    single<SellerArticleRepository> {
        GitLiveSellerArticleRepository(get<AuthRepository>())
    }

    // Booked sales: seller-only, add-only
    single<SaleRepository> {
        GitLiveSaleRepository(get<AuthRepository>())
    }

    // Stock ledger: seller-only, add-only, with the derived level beside it
    single<StockRepository> {
        GitLiveStockRepository(get<AuthRepository>())
    }

    // Share sheet for exported files (CSV bookkeeping export)
    single<TextFileSharer> { FileSharer(get()) }

    // Order Repository - GitLive cross-platform implementation
    single<OrderRepository> {
        GitLiveOrderRepository(get<AuthRepository>(), get<ProfileRepository>(), get<SellerConfig>())
    }

    // Profile Repository - GitLive cross-platform implementation
    single<MarketRepository> { GitLiveMarketRepository() }

    // Buttons the seller publishes into the buy app. Both flavors: the seller edits
    // them, the buyer renders them.
    single<SellerUiActionRepository> { GitLiveSellerUiActionRepository() }

    // The answers coming back from a published message box. Both flavors for the same
    // reason: the buyer writes, the seller reads.
    single<SellerInboxRepository> { GitLiveSellerInboxRepository() }

    single<ProfileRepository> {
        GitLiveProfileRepository(get<AuthRepository>())
    }

    // Storage Repository - Native Firebase Storage (Android-specific, no GitLive equivalent)
    single<StorageRepository> { PlatformStorageRepository() }

    // The seller's brand documents (theme, identity), the last usable copies, and
    // the sync that keeps ActiveBrand on them. Started by the app at launch, after
    // the backend is chosen.
    single<com.together.newverse.domain.repository.BrandRepository> {
        com.together.newverse.data.repository.GitLiveBrandRepository()
    }
    single<com.together.newverse.domain.repository.BrandCache> {
        com.together.newverse.data.config.PlatformBrandCache(get())
    }
    single {
        com.together.newverse.data.brand.BrandSync(
            get(), get(), get(), sessions = get<AuthRepository>().observeAuthState(),
        )
    }
    // The screens the seller composes (Phase 5), read like the brand and cached with it.
    single<com.together.newverse.domain.repository.ScreenSpecRepository> {
        com.together.newverse.data.repository.GitLiveScreenSpecRepository()
    }
    single {
        com.together.newverse.data.ui.HomeScreenSource(
            get(), get(), get(), sessions = get<AuthRepository>().observeAuthState(),
        )
    }
}
