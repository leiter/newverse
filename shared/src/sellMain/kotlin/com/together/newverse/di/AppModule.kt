package com.together.newverse.di

import com.together.newverse.data.service.BnnProductImportService
import com.together.newverse.domain.scale.NoWeightSource
import com.together.newverse.domain.scale.WeightSource
import com.together.newverse.domain.service.ProductImportService
import com.together.newverse.ui.screens.sell.CreateProductViewModel
import com.together.newverse.ui.screens.sell.OrdersViewModel
import com.together.newverse.ui.screens.sell.OverviewViewModel
import com.together.newverse.ui.screens.sell.PickupViewModel
import com.together.newverse.domain.availability.AvailabilityPublisher
import com.together.newverse.ui.screens.sell.StockViewModel
import com.together.newverse.ui.screens.sell.WalkInSaleViewModel
import com.together.newverse.data.repository.GitLiveInvitationRepository
import com.together.newverse.data.repository.GitLiveMessageRepository
import com.together.newverse.data.repository.GitLiveSellerEventRepository
import com.together.newverse.domain.repository.InvitationRepository
import com.together.newverse.domain.repository.MessageRepository
import com.together.newverse.domain.repository.SellerEventRepository
import com.together.newverse.ui.screens.sell.AbrechnungViewModel
import com.together.newverse.ui.screens.sell.ConversationListViewModel
import com.together.newverse.ui.screens.sell.SellerInboxViewModel
import com.together.newverse.domain.config.ProductCatalogConfig
import com.together.newverse.ui.screens.sell.BrandEditorViewModel
import com.together.newverse.ui.screens.sell.HomeEditorViewModel
import com.together.newverse.ui.screens.sell.CustomerDetailViewModel
import com.together.newverse.ui.screens.sell.SellerConversationDetailViewModel
import com.together.newverse.ui.screens.sell.SellerProfileViewModel
import com.together.newverse.ui.state.SellAppViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Koin module for Sell/Merchant app
 * Only includes Sell-specific ViewModels and dependencies
 *
 * This is in sellMain source set, so it's ONLY compiled for Sell flavor.
 */
val appModule = module {
    // No scale is connected: screens that can take a weight bind the no-op source
    // and hide the affordance. See doc/design/cas-scale-integration.md.
    single<WeightSource> { NoWeightSource }

    // Product import service
    single<ProductImportService> { BnnProductImportService(get()) }

    // Corrects the public catalogue against the shelf, for as long as the app runs
    // rather than for as long as one screen is open.
    single {
        AvailabilityPublisher(
            sellerArticleRepository = get(),
            stockRepository = get(),
            orderRepository = get(),
            authRepository = get()
        )
    }

    // Main Sell App ViewModel
    viewModel {
        SellAppViewModel(
            authRepository = get(),
            profileRepository = get(),
            availabilityPublisher = get()
        )
    }

    // Invitation repository
    single<InvitationRepository> { GitLiveInvitationRepository(get()) }

    // Message repository
    single<MessageRepository> { GitLiveMessageRepository() }

    // Seller book keeping event log
    single<SellerEventRepository> { GitLiveSellerEventRepository() }

    // Sell-specific ViewModels
    viewModel { OverviewViewModel(get(), get(), get(), get()) }
    viewModel { AbrechnungViewModel(get(), get(), get(), get(), get()) }
    viewModel { OrdersViewModel(get(), get()) }
    viewModel { PickupViewModel(get(), get(), get(), get(), get()) }
    viewModel { WalkInSaleViewModel(get(), get(), get(), get()) }
    viewModel { StockViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { CreateProductViewModel(get(), get(), get(), get()) }
    viewModel {
        SellerProfileViewModel(
            profileRepository = get(),
            authRepository = get(),
            articleRepository = get(),
            orderRepository = get(),
            marketRepository = get(),
            // getOrNull, not get: the parameter is nullable, and Koin would look for a
            // definition of the nullable type and not find one.
            sellerArticleRepository = getOrNull(),
            sellerUiActionRepository = getOrNull(),
            invitationRepository = get()
        )
    }

    // Messaging ViewModels
    viewModel { ConversationListViewModel(get(), get()) }

    // What customers sent through a published message box.
    viewModel { SellerInboxViewModel(get(), get()) }
    viewModel { BrandEditorViewModel(get(), get()) }
    viewModel { HomeEditorViewModel(get(), get(), get<ProductCatalogConfig>().categories) }
    viewModel { SellerConversationDetailViewModel(get(), get()) }
    viewModel { CustomerDetailViewModel(get(), get(), get()) }
}

/**
 * Provide the flavor-specific module to commonMain
 */
actual val flavorAppModule: org.koin.core.module.Module = appModule
