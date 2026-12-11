package com.together.newverse.data.fake

import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.Article
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeBackendTest {

    private val seller = "seller-under-test"

    @Test
    fun coldStartHasTheCatalogueAndNobodySignedIn() = runTest {
        val backend = FakeBackend.build(FakeScenario.COLD_START, seller, asSeller = false)

        assertNull(backend.auth.getCurrentUserId())
        val replayed = backend.articles.observeArticles(seller).take(TestData.sampleArticles.size).toList()
        assertEquals(TestData.sampleArticles.map { it.id }, replayed.map { it.id })
        assertTrue(replayed.all { it.mode == Article.MODE_ADDED })
        assertEquals(TestData.sampleMarkets.size, backend.markets.observeMarkets(seller).first().size)
        assertEquals(seller, backend.profiles.getSellerProfile(seller).getOrThrow().id)
    }

    @Test
    fun sampleSignsInAnApprovedBuyerWhoseOrdersResolve() = runTest {
        val backend = FakeBackend.build(FakeScenario.SAMPLE, seller, asSeller = false)

        assertEquals(FakeBackend.BUYER_ID, backend.auth.getCurrentUserId())
        assertEquals(AccessStatus.APPROVED, backend.profiles.getAccessStatus(seller))
        val profile = backend.profiles.getBuyerProfile().getOrThrow()
        assertTrue(profile.placedOrderIds.keys.all { it.length == 8 && it.all(Char::isDigit) }, "keys are yyyyMMdd")
        val orders = backend.orders.getBuyerOrders(seller, profile.placedOrderIds, isDemo = false).getOrThrow()
        assertTrue(orders.isNotEmpty())
        assertTrue(orders.all { it.sellerId == seller && it.buyerProfile.id == FakeBackend.BUYER_ID })
    }

    @Test
    fun sampleSignsInTheSellerInTheSellApp() = runTest {
        val backend = FakeBackend.build(FakeScenario.SAMPLE, seller, asSeller = true)

        assertEquals(seller, backend.auth.getCurrentUserId())
        assertEquals(TestData.sampleOrders.size, backend.orders.observeSellerOrders(seller).first().size)
        assertEquals(TestData.sampleArticles.size, backend.sellerArticles.observeSellerArticles(seller).first().size)
    }

    @Test
    fun unknownScenarioFallsBackToTheDefault() {
        assertEquals(FakeScenario.DEFAULT, FakeScenario.of("no-such-scenario"))
        assertEquals(FakeScenario.COLD_START, FakeScenario.of("cold-start"))
    }

    @Test
    fun themedStoresASecondBrand() = runTest {
        val backend = FakeBackend.build(FakeScenario.THEMED, seller, asSeller = false)
        val theme = backend.brand.theme.value
        val identity = backend.brand.identity.value
        kotlin.test.assertIs<com.together.newverse.domain.repository.StoredDocument.Found<com.together.newverse.ui.theme.spec.ThemeSpec>>(theme)
        kotlin.test.assertIs<com.together.newverse.domain.repository.StoredDocument.Found<com.together.newverse.ui.brand.BrandIdentity>>(identity)
        assertEquals(FakeBackend.THEMED_PRIMARY, theme.value.palette.getValue("primary").getValue("t40"))
        assertEquals(FakeBackend.THEMED_NAME, identity.value.displayName)
        assertEquals(FakeBackend.BUYER_ID, backend.auth.getCurrentUserId())
    }

    @Test
    fun publishedScenarioPutsTheSellerRowsInTheBar() = kotlinx.coroutines.test.runTest {
        val backend = FakeBackend.build(FakeScenario.PUBLISHED, seller, asSeller = false)
        assertEquals(FakeBackend.PUBLISHED_ROWS, backend.uiActions.observeActions(seller).first())
        assertEquals(FakeScenario.PUBLISHED, FakeScenario.of("published"))
    }
}
