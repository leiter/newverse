package com.together.newverse.ui.state

import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the home screen is handed of the seller's composed home. */
class HomeFeedStateTest {

    private val composed = ScreenSpec(
        sections = listOf(
            FeedSection(id = "n", kind = "NOTICE", title = "Zu", body = "Nur am Stand."),
            FeedSection(id = "catalogue", kind = "CATALOGUE"),
        ),
    )

    @Test
    fun `the screen gets the composed home and who is looking`() {
        val state = BuyAppState(
            homeSpec = composed,
            isAccessStatusLoaded = true,
            accessStatus = AccessStatus.APPROVED,
        ).mainScreenState
        assertEquals(composed, state.homeSpec)
        assertTrue(state.isApproved)
        assertFalse(state.isDemo)
    }

    @Test
    fun `a search or a filter narrows the feed to the catalogue`() {
        val idle = MainScreenState()
        assertFalse(idle.isNarrowing)
        assertTrue(idle.copy(searchQuery = "apf").isNarrowing)
        assertTrue(idle.copy(filterState = ProductFilterState(category = "Obst")).isNarrowing)
        assertFalse(idle.copy(searchQuery = "  ").isNarrowing)
    }

    private val bundled = ScreenSpec.bundledHome("Frisch vom Feld", "Heute geerntet")

    @Test
    fun `the feed is the seller's sections in their order, and the bundled home without them`() {
        val state = BuyAppState(homeSpec = composed, isAccessStatusLoaded = true, accessStatus = AccessStatus.APPROVED).mainScreenState
        assertEquals(listOf("n", "catalogue"), state.feedSections(bundled).map { it.id })
        assertEquals(listOf("catalogue"), MainScreenState().feedSections(bundled).map { it.id })
    }

    @Test
    fun `the fake published home shows all three sections to the fake buyer`() {
        val state = BuyAppState(
            homeSpec = com.together.newverse.data.fake.FakeBackend.PUBLISHED_HOME,
            isAccessStatusLoaded = true,
            accessStatus = AccessStatus.APPROVED,
        ).mainScreenState
        assertEquals(listOf("note", "season", "catalogue"), state.feedSections(bundled).map { it.id })
    }
}
