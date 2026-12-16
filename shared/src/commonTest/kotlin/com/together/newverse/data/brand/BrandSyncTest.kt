package com.together.newverse.data.brand

import com.together.newverse.data.fake.FakeBrandRepository
import com.together.newverse.data.fake.FakeSellerConfig
import com.together.newverse.data.fake.InMemoryBrandCache
import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandContact
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.brand.BrandImpressum
import com.together.newverse.ui.brand.inLanguage
import com.together.newverse.ui.brand.problemsOf
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BrandSyncTest {

    private val repo = FakeBrandRepository()
    private val cache = InMemoryBrandCache()
    private val themes = mutableListOf<ThemeSpec>()
    private val identities = mutableListOf<BrandIdentity>()
    private val sellerId = FakeSellerConfig().sellerId

    private fun recoloured(hex: String) = BundledBrands.active.theme.copy(
        id = "other",
        palette = BundledBrands.active.theme.palette + ("primary" to BundledBrands.active.theme.palette.getValue("primary") + ("t40" to hex)),
    )

    private val blue = recoloured("#0B4F8A")

    /** White text on a white primary: fails the contrast check. */
    private val unreadable = recoloured("#FFFFFF")

    private val probehof = BrandIdentity(displayName = "Probehof")

    private fun TestScope.sync() = BrandSync(
        repository = repo,
        sellerConfig = FakeSellerConfig(),
        cache = cache,
        scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        applyTheme = { themes += it },
        applyIdentity = { identities += it },
    )

    private fun cachedTheme() = cache.load(sellerId, "theme")?.let { BrandNodes.decode(it, ThemeSpec.serializer()) }

    // --- theme --------------------------------------------------------------

    @Test
    fun appliesAndCachesAStoredThemeThatResolves() = runTest {
        repo.theme.value = StoredDocument.Found(blue)
        sync().start()

        assertEquals(blue, themes.last())
        assertEquals(blue, cachedTheme())
    }

    @Test
    fun startsFromTheCacheBeforeTheLiveReadAnswers() = runTest {
        cache.save(sellerId, "theme", BrandNodes.encode(blue, ThemeSpec.serializer()))
        repo.failure = IllegalStateException("offline")
        sync().start()

        assertEquals(listOf(blue), themes, "cached theme applied, failed read changes nothing")
    }

    @Test
    fun aCacheForAnotherSellerIsNotUsed() = runTest {
        cache.save("someone-else", "theme", BrandNodes.encode(blue, ThemeSpec.serializer()))
        repo.failure = IllegalStateException("offline")
        sync().start()

        assertEquals(emptyList(), themes)
    }

    @Test
    fun neverAppliesNorCachesAThemeThatDoesNotResolve() = runTest {
        repo.theme.value = StoredDocument.Found(unreadable)
        sync().start()

        assertEquals(emptyList(), themes)
        assertNull(cachedTheme())
    }

    @Test
    fun noThemeMeansTheBundledOneAndAnEmptyCache() = runTest {
        cache.save(sellerId, "theme", BrandNodes.encode(blue, ThemeSpec.serializer()))
        repo.theme.value = StoredDocument.None
        sync().start()

        assertEquals(BundledBrands.active.theme, themes.last())
        assertNull(cachedTheme())
    }

    @Test
    fun followsALiveThemeChange() = runTest {
        sync().start()
        repo.theme.value = StoredDocument.Found(blue)

        assertEquals(listOf(BundledBrands.active.theme, blue), themes)
    }

    @Test
    fun anUnreadableThemeKeepsWhatIsApplied() = runTest {
        repo.theme.value = StoredDocument.Unreadable("not an object")
        sync().start()

        assertEquals(emptyList(), themes)
    }

    // --- identity -----------------------------------------------------------

    @Test
    fun appliesAndCachesAStoredIdentity() = runTest {
        repo.identity.value = StoredDocument.Found(probehof)
        sync().start()

        assertEquals(probehof, identities.last())
        assertEquals(probehof, cache.load(sellerId, "identity")?.let { BrandNodes.decode(it, BrandIdentity.serializer()) })
    }

    @Test
    fun theTwoDocumentsAreCachedApart() = runTest {
        repo.theme.value = StoredDocument.Found(blue)
        repo.identity.value = StoredDocument.None
        sync().start()

        assertEquals(blue, cachedTheme(), "clearing the identity leaves the theme")
        assertNull(cache.load(sellerId, "identity"))
        assertEquals(BundledBrands.active.identity, identities.last())
    }

    @Test
    fun neverAppliesAnIdentityWithProblems() = runTest {
        repo.identity.value = StoredDocument.Found(BrandIdentity(displayName = "  "))
        sync().start()

        assertEquals(emptyList(), identities)
    }

    @Test
    fun identityChecks() {
        assertEquals(emptyList(), problemsOf(BundledBrands.active.identity))
        assertTrue(problemsOf(BrandIdentity(displayName = "x".repeat(41))).isNotEmpty())
        assertTrue(problemsOf(BrandIdentity(displayName = "Hof", logo = "http://insecure/logo.png")).isNotEmpty())
        assertTrue(problemsOf(BrandIdentity(displayName = "Hof", privacyUrl = mapOf("de" to "javascript:x"))).isNotEmpty())
        assertTrue(problemsOf(BrandIdentity(schema = 2, displayName = "Hof")).isNotEmpty())
        assertEquals(emptyList(), problemsOf(BrandIdentity(displayName = "Hof", logo = "https://example.org/l.png")))
    }

    // --- debug brand switcher ------------------------------------------------

    @Test
    fun anotherBundledPackShowsWhereNothingIsStored() = runTest {
        val other = BundledBrands.ids.first { it != BundledBrands.active.id }
        repo.theme.value = StoredDocument.None
        repo.identity.value = StoredDocument.None
        try {
            sync().start()
            assertEquals(BundledBrands.active.theme, themes.last())

            assertTrue(BundledBrands.select(other))
            assertEquals(BundledBrands.pack(other)!!.theme, themes.last())
            assertEquals(BundledBrands.pack(other)!!.identity, identities.last())
        } finally {
            BundledBrands.select(BundledBrands.active.id)
        }
    }

    @Test
    fun aStoredBrandStillWinsOverASwitchedPack() = runTest {
        val other = BundledBrands.ids.first { it != BundledBrands.active.id }
        repo.theme.value = StoredDocument.Found(blue)
        try {
            sync().start()
            BundledBrands.select(other)
            assertEquals(blue, themes.last(), "the stored theme stays applied")
        } finally {
            BundledBrands.select(BundledBrands.active.id)
        }
    }

    @Test
    fun aPackThisBuildDoesNotCarryIsRefused() {
        assertEquals(false, BundledBrands.select("no-such-brand"))
        assertEquals(BundledBrands.active, BundledBrands.current.value)
    }

    @Test
    fun impressumAndContactChecks() {
        val hof = BrandIdentity(displayName = "Hof")
        assertEquals(emptyList(), problemsOf(hof.copy(impressum = BrandImpressum("Erika", "Musterweg 1"))))
        assertTrue(problemsOf(hof.copy(impressum = BrandImpressum(" ", "Musterweg 1"))).isNotEmpty())
        assertTrue(problemsOf(hof.copy(impressum = BrandImpressum("Erika", ""))).isNotEmpty())
        assertTrue(problemsOf(hof.copy(impressum = BrandImpressum("Erika", "x".repeat(501)))).isNotEmpty())
        assertEquals(emptyList(), problemsOf(hof.copy(contact = BrandContact(email = "hallo@example.com"))))
        assertTrue(problemsOf(hof.copy(contact = BrandContact(phone = "1".repeat(201)))).isNotEmpty())
        assertEquals(emptyList(), problemsOf(hof.copy(established = 2020)))
        assertTrue(problemsOf(hof.copy(established = 20)).isNotEmpty())
    }

    @Test
    fun textsFallBackToGermanThenAny() {
        val texts = mapOf("de" to "Frisch", "fr" to "Frais")
        assertEquals("Frisch", texts.inLanguage("en"))
        assertEquals("Frais", texts.inLanguage("fr"))
        assertEquals("Frais", mapOf("fr" to "Frais").inLanguage("en"))
        assertNull(emptyMap<String, String>().inLanguage("de"))
    }

    @Test
    fun aReadRefusedBeforeSignInIsTakenUpAgainAfterIt() = runTest {
        val sessions = MutableStateFlow<String?>(null)
        repo.theme.value = StoredDocument.Found(blue)
        repo.failure = IllegalStateException("Permission denied")
        BrandSync(
            repository = repo,
            sellerConfig = FakeSellerConfig(),
            cache = cache,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            applyTheme = { themes += it },
            applyIdentity = { identities += it },
            sessions = sessions,
        ).start()
        assertEquals(emptyList(), themes)

        repo.failure = null
        sessions.value = "buyer-1"
        assertEquals(listOf(blue), themes)
    }
}
