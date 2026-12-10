package com.together.newverse.data.fake

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FaultsTest {

    @Test
    fun parsesTheLaunchValueAndDropsWhatItDoesNotKnow() {
        val faults = Faults.parse("orders:denied, Articles:SLOW,stock:offline,nonsense")
        assertEquals(mapOf(FaultArea.ORDERS to FaultKind.DENIED, FaultArea.ARTICLES to FaultKind.SLOW), faults.rules)
        assertEquals("orders:denied,articles:slow", faults.toString())
        assertTrue(Faults.parse(null).isEmpty)
        assertTrue(Faults.parse("").isEmpty)
    }

    @Test
    fun allCoversTheAreasNotNamed() {
        val faults = Faults.parse("all:offline,brand:slow")
        assertEquals(FaultKind.OFFLINE, faults.kindFor(FaultArea.ORDERS))
        assertEquals(FaultKind.SLOW, faults.kindFor(FaultArea.BRAND))
    }

    @Test
    fun aDeniedCallFailsWithThePermissionMessage() = runTest {
        val result = Faults.parse("orders:denied").call(FaultArea.ORDERS) { Result.success(1) }
        val e = assertIs<FakeFaultException>(result.exceptionOrNull())
        assertTrue(e.message!!.startsWith("Permission denied"))
    }

    @Test
    fun anUnfaultedAreaRunsTheCall() = runTest {
        assertEquals(Result.success(1), Faults.parse("orders:denied").call(FaultArea.ARTICLES) { Result.success(1) })
    }

    @Test
    fun aSlowCallAnswersLate() = runTest {
        val result = Faults.parse("articles:slow").call(FaultArea.ARTICLES) { Result.success(1) }
        assertEquals(Result.success(1), result)
        assertEquals(Faults.SLOW_MS, currentTime)
    }

    @Test
    fun anOfflineFlowEndsWithTheException() = runTest {
        val flow = Faults.parse("markets:offline").flow(FaultArea.MARKETS, flowOf(1, 2))
        val e = assertFailsWith<FakeFaultException> { flow.toList() }
        assertTrue(e.message!!.startsWith("Client is offline"))
    }

    @Test
    fun aSlowFlowStartsLate() = runTest {
        val flow = Faults.parse("markets:slow").flow(FaultArea.MARKETS, flowOf(1))
        assertEquals(1, flow.first())
        assertEquals(Faults.SLOW_MS, currentTime)
    }

    @Test
    fun theDecoratorFaultsOnlyItsArea() = runTest {
        val repo = FaultyOrderRepository(FakeOrderRepository(), Faults.parse("orders:denied"))
        assertTrue(repo.getBuyerOrders("s", emptyMap()).isFailure)
        assertFailsWith<FakeFaultException> { repo.observeSellerOrders("s").first() }
        // Delegated untouched.
        assertTrue(repo.deleteOldDemoOrders("s").isSuccess)
    }
}
