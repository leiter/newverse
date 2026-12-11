package com.together.newverse.domain.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules a seller-composed screen is held to, and how it degrades. */
class ScreenSpecTest {

    private val bundled = ScreenSpec.bundledHome("Frisch vom Feld", "Heute geerntet")
    private val catalogue = FeedSection(id = "catalogue", kind = "CATALOGUE")
    private val newIn = FeedSection(id = "new", kind = "PRODUCTS", title = "Neu im Sortiment", source = "badge:NEW", limit = 4)
    private val notice = FeedSection(id = "n", kind = "NOTICE", title = "Hofladen zu", body = "Am Samstag nur am Stand.")

    @Test
    fun `the bundled home is today's home and usable`() {
        assertTrue(bundled.isUsable)
        assertEquals(listOf("catalogue"), bundled.sections.map { it.id })
    }

    @Test
    fun `a feed needs exactly one active catalogue`() {
        assertFalse(ScreenSpec(sections = listOf(newIn)).isUsable, "none")
        assertFalse(ScreenSpec(sections = listOf(catalogue, catalogue.copy(id = "c2"))).isUsable, "two")
        assertFalse(ScreenSpec(sections = listOf(catalogue.copy(active = false), newIn)).isUsable, "switched off")
        assertTrue(ScreenSpec(sections = listOf(newIn, catalogue)).isUsable)
    }

    @Test
    fun `an unknown template, a newer schema, a repeated id or too many sections fall back to the bundled home`() {
        val good = ScreenSpec(sections = listOf(newIn, catalogue))
        listOf(
            good.copy(template = "CAROUSEL"),
            good.copy(schema = ScreenSpec.SCHEMA + 1),
            good.copy(sections = listOf(newIn, newIn, catalogue)),
            good.copy(sections = List(ScreenSpec.MAX_SECTIONS) { notice.copy(id = "n$it") } + catalogue),
        ).forEach { assertEquals(bundled, it.orBundled(bundled), it.toString()) }
        assertEquals(bundled, (null as ScreenSpec?).orBundled(bundled))
    }

    @Test
    fun `a stored catalogue without a title keeps the app's own heading`() {
        val drawn = ScreenSpec(sections = listOf(newIn, catalogue)).orBundled(bundled)
        assertEquals("Frisch vom Feld", drawn.sections.last().title)
        assertEquals("Heute geerntet", drawn.sections.last().subtitle)
    }

    @Test
    fun `sections an app cannot draw are skipped, the rest keep the seller's order`() {
        val spec = ScreenSpec(
            sections = listOf(
                notice,
                FeedSection(id = "x", kind = "VIDEO", title = "Neu"),
                newIn.copy(id = "bad-source", source = "season:spring"),
                newIn,
                notice.copy(id = "off", active = false),
                catalogue,
            ),
        )
        assertEquals(listOf("n", "new", "catalogue"), spec.sectionsFor(isApproved = true, isDemo = false).map { it.id })
    }

    @Test
    fun `audience narrows a section but never the catalogue`() {
        val spec = ScreenSpec(
            sections = listOf(
                notice.copy(audience = ActionAudience.APPROVED_ONLY.name),
                catalogue.copy(audience = ActionAudience.APPROVED_ONLY.name),
            ),
        )
        assertEquals(listOf("catalogue"), spec.sectionsFor(isApproved = false, isDemo = true).map { it.id })
        assertEquals(listOf("n", "catalogue"), spec.sectionsFor(isApproved = true, isDemo = false).map { it.id })
        assertFalse(notice.copy(audience = "VIP").isUsable, "an audience this app does not know")
    }

    @Test
    fun `a products section takes what is on sale from its source, in catalogue order, up to its limit`() {
        val articles = listOf(
            Article(id = "a", category = "Obst", badge = BadgeKey.NEW, available = true),
            Article(id = "b", category = "Gemüse", badge = BadgeKey.NEW, available = false),
            Article(id = "c", category = "obst", available = true),
            Article(id = "d", category = "Obst", badge = BadgeKey.NEW, available = true),
        )
        assertEquals(listOf("a", "d"), newIn.products(articles, emptySet()).map { it.id })
        assertEquals(listOf("a"), newIn.copy(limit = 1).products(articles, emptySet()).map { it.id })
        assertEquals(listOf("a", "c", "d"), newIn.copy(source = "category:Obst").products(articles, emptySet()).map { it.id })
        assertEquals(listOf("c"), newIn.copy(source = "favourites").products(articles, setOf("c", "b")).map { it.id })
        assertEquals(emptyList(), notice.products(articles, emptySet()))
    }

    @Test
    fun `sources read back as they are stored`() {
        listOf(ProductSource.Category("Obst"), ProductSource.Badge(BadgeKey.SEASON), ProductSource.Favourites)
            .forEach { assertEquals(it, ProductSource.fromStored(it.stored())) }
        assertNull(ProductSource.fromStored("category:  "))
        assertNull(ProductSource.fromStored("badge:SPRING"))
    }

    @Test
    fun `a spec written by a newer app still decodes`() {
        val json = """{"schema":1,"id":"home","template":"FEED","future":true,
            "sections":[{"id":"v","kind":"VIDEO","url":"x"},{"id":"catalogue","kind":"CATALOGUE"}]}"""
        val spec = Json { ignoreUnknownKeys = true }.decodeFromString(ScreenSpec.serializer(), json)
        assertTrue(spec.isUsable)
        assertEquals(listOf("catalogue"), spec.sectionsFor(isApproved = true, isDemo = false).map { it.id })
    }
}
