package com.together.newverse.data.theme

import com.together.newverse.data.fake.FakeSellerConfig
import com.together.newverse.data.fake.FakeThemeRepository
import com.together.newverse.data.fake.InMemoryThemeCache
import com.together.newverse.data.firebase.ThemeNodes
import com.together.newverse.domain.repository.StoredTheme
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeSyncTest {

    private val repo = FakeThemeRepository()
    private val cache = InMemoryThemeCache()
    private val applied = mutableListOf<ThemeSpec>()
    private val sellerId = FakeSellerConfig().sellerId

    private fun recoloured(hex: String) = BodenschaetzeTheme.copy(
        id = "other",
        palette = BodenschaetzeTheme.palette + ("primary" to BodenschaetzeTheme.palette.getValue("primary") + ("t40" to hex)),
    )

    /** White text on a white primary: fails the contrast check. */
    private val unreadable = recoloured("#FFFFFF")

    private fun TestScope.sync() = ThemeSync(
        repository = repo,
        sellerConfig = FakeSellerConfig(),
        cache = cache,
        scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        apply = { applied += it },
    )

    @Test
    fun appliesAndCachesAStoredThemeThatResolves() = runTest {
        val blue = recoloured("#0B4F8A")
        repo.stored.value = StoredTheme.Found(blue)
        sync().start()

        assertEquals(blue, applied.last())
        assertEquals(blue, cache.load(sellerId)?.let(ThemeNodes::decode))
    }

    @Test
    fun startsFromTheCacheBeforeTheLiveReadAnswers() = runTest {
        val blue = recoloured("#0B4F8A")
        cache.save(sellerId, ThemeNodes.encode(blue))
        repo.failure = IllegalStateException("offline")
        sync().start()

        assertEquals(listOf(blue), applied, "cached theme applied, failed read changes nothing")
    }

    @Test
    fun aCacheForAnotherSellerIsNotUsed() = runTest {
        cache.save("someone-else", ThemeNodes.encode(recoloured("#0B4F8A")))
        repo.failure = IllegalStateException("offline")
        sync().start()

        assertEquals(emptyList(), applied)
    }

    @Test
    fun neverAppliesNorCachesAThemeThatDoesNotResolve() = runTest {
        repo.stored.value = StoredTheme.Found(unreadable)
        sync().start()

        assertEquals(emptyList(), applied)
        assertNull(cache.load(sellerId))
    }

    @Test
    fun noDocumentMeansTheBundledThemeAndAnEmptyCache() = runTest {
        cache.save(sellerId, ThemeNodes.encode(recoloured("#0B4F8A")))
        repo.stored.value = StoredTheme.None
        sync().start()

        assertEquals(BodenschaetzeTheme, applied.last())
        assertNull(cache.load(sellerId))
    }

    @Test
    fun followsALiveChange() = runTest {
        sync().start()
        val blue = recoloured("#0B4F8A")
        repo.stored.value = StoredTheme.Found(blue)

        assertEquals(listOf(BodenschaetzeTheme, blue), applied)
    }

    @Test
    fun anUnreadableDocumentKeepsWhatIsApplied() = runTest {
        repo.stored.value = StoredTheme.Unreadable("not an object")
        sync().start()

        assertEquals(emptyList(), applied)
    }
}
