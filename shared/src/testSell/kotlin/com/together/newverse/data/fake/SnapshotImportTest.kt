package com.together.newverse.data.fake

import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.OrderOrigin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replays the `firebase/fixtures/` trees through [SnapshotImport], the way fake mode
 * does with `-snapshot`. The counts are the fixtures' own, so a reader that drops
 * rows shows up here.
 */
class SnapshotImportTest {

    private val seller = "cPkcZSiF3LMXjWoqW6AqpA9paoO2"

    private fun fixture(name: String) = File(repoRoot(), "firebase/fixtures/$name.json").readText()

    @Test
    fun theBusyWeekArrivesWhole() = runTest {
        val backend = FakeBackend.fromSnapshot(fixture("fixture-2-busy-week"), "busy-week", seller, asSeller = true)
        assertEquals(seller, backend.auth.getCurrentUserId())
        assertEquals(8, backend.sellerArticles.observeSellerArticles(seller).first().size)
        assertEquals(4, backend.markets.getMarkets(seller, includeInactive = true).getOrThrow().size)
        val orders = backend.orders.observeSellerOrders(seller).first()
        assertEquals(8, orders.size)
        assertEquals(2, orders.count { it.origin == OrderOrigin.DEMO })
        assertEquals("FAKE · busy-week", backend.label)
    }

    @Test
    fun theLegacyEdgesAllRead() = runTest {
        val backend = FakeBackend.fromSnapshot(fixture("fixture-3-legacy-edges"), "legacy", seller, asSeller = true)
        assertEquals(11, backend.sellerArticles.observeSellerArticles(seller).first().size)
        assertEquals(7, backend.orders.observeSellerOrders(seller).first().size)
    }

    @Test
    fun theBuyAppSignsInAnApprovedBuyerWithTheirProfile() = runTest {
        val backend = FakeBackend.fromSnapshot(fixture("fixture-2-busy-week"), "busy-week", seller, asSeller = false)
        val buyer = backend.auth.getCurrentUserId()!!
        assertEquals(AccessStatus.APPROVED, backend.profiles.getAccessStatus(seller))
        assertEquals(buyer, backend.profiles.getBuyerProfile().getOrThrow().id)
    }

    @Test
    fun aWholeDevExportIsReadFromItsHumusCopy() = runTest {
        val wrapped = """{"orders":{},"humus":${fixture("fixture-1-cold-start")}}"""
        val backend = FakeBackend.fromSnapshot(wrapped, "dev", seller, asSeller = true)
        assertEquals(8, backend.sellerArticles.observeSellerArticles(seller).first().size)
        assertTrue(backend.orders.observeSellerOrders(seller).first().isEmpty())
    }

    private fun repoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("repository root not found")
    }
}
