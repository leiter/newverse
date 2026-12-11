package com.together.newverse.data.ui

import com.together.newverse.data.fake.FakeScreenSpecRepository
import com.together.newverse.data.fake.FakeSellerConfig
import com.together.newverse.data.fake.InMemoryBrandCache
import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.repository.StoredDocument
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class HomeScreenSourceTest {

    private val repo = FakeScreenSpecRepository()
    private val cache = InMemoryBrandCache()
    private val sellerId = FakeSellerConfig().sellerId

    private val composed = ScreenSpec(
        sections = listOf(
            FeedSection(id = "n", kind = "NOTICE", title = "Hofladen zu", body = "Nur am Stand."),
            FeedSection(id = "catalogue", kind = "CATALOGUE"),
        ),
    )
    private val noCatalogue = composed.copy(sections = composed.sections.take(1))

    private fun TestScope.source() = HomeScreenSource(
        repository = repo,
        sellerConfig = FakeSellerConfig(),
        cache = cache,
        scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
    ).also { it.start() }

    private fun store(doc: StoredDocument<ScreenSpec>) {
        repo.screens.value = mapOf(ScreenSpec.HOME to doc)
    }

    private fun cached() = cache.load(sellerId, "ui-home")?.let { BrandNodes.decode(it, ScreenSpec.serializer()) }

    @Test
    fun takesAndCachesAUsableHome() = runTest {
        store(StoredDocument.Found(composed))
        assertEquals(composed, source().spec.value)
        assertEquals(composed, cached())
    }

    @Test
    fun startsFromTheCacheWhenTheReadFails() = runTest {
        cache.save(sellerId, "ui-home", BrandNodes.encode(composed, ScreenSpec.serializer()))
        repo.failure = IllegalStateException("offline")
        assertEquals(composed, source().spec.value)
    }

    @Test
    fun neverTakesNorCachesAHomeThatCannotBeDrawn() = runTest {
        store(StoredDocument.Found(noCatalogue))
        assertNull(source().spec.value)
        assertNull(cached())
    }

    @Test
    fun aRemovedHomeMeansTheBundledOneAndAnEmptyCache() = runTest {
        cache.save(sellerId, "ui-home", BrandNodes.encode(composed, ScreenSpec.serializer()))
        val source = source()
        assertNull(source.spec.value)
        assertNull(cached())
    }

    @Test
    fun followsALiveChange() = runTest {
        val source = source()
        store(StoredDocument.Found(composed))
        assertEquals(composed, source.spec.value)
        repo.screens.value = emptyMap()
        assertNull(source.spec.value)
    }
}
