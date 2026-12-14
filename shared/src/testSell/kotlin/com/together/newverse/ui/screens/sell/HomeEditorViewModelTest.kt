package com.together.newverse.ui.screens.sell

import com.together.newverse.data.fake.FakeAuthRepository
import com.together.newverse.data.fake.FakeScreenSpecRepository
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.model.SectionKind
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.test.MainDispatcherRule
import com.together.newverse.ui.state.ErrorType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeDraftTest {

    @Test
    fun `starts as today's home, which can be saved as it is`() {
        val draft = HomeDraft()
        assertEquals(listOf(ScreenSpec.CATALOGUE_ID), draft.sections.map { it.id })
        assertTrue(draft.canSave)
    }

    @Test
    fun `a new section goes on top with a fresh id, and is a problem until it has its words`() {
        val draft = HomeDraft().add(SectionKind.NOTICE).add(SectionKind.NOTICE)
        assertEquals(listOf("notice-2", "notice-1", "catalogue"), draft.sections.map { it.id })
        assertEquals(setOf("notice-1", "notice-2"), draft.problems)
        assertFalse(draft.canSave)
        val filled = draft.remove("notice-2").edit("notice-1") { copy(title = "Zu", body = "Samstag geschlossen.") }
        assertTrue(filled.problems.isEmpty())
        assertTrue(filled.canSave)
    }

    @Test
    fun `moving is clamped to the list`() {
        val draft = HomeDraft().add(SectionKind.NOTICE)
        assertEquals(listOf("catalogue", "notice-1"), draft.move("notice-1", 1).sections.map { it.id })
        assertEquals(draft, draft.move("notice-1", -1))
        assertEquals(draft, draft.move("nope", 1))
    }

    @Test
    fun `the catalogue can be neither removed nor switched off`() {
        val draft = HomeDraft()
        assertEquals(draft, draft.remove(ScreenSpec.CATALOGUE_ID))
        assertTrue(draft.setActive(ScreenSpec.CATALOGUE_ID, false).sections.single().active)
    }

    @Test
    fun `no more sections than the buy app draws`() {
        var draft = HomeDraft()
        repeat(10) { draft = draft.add(SectionKind.PRODUCTS, "favourites") }
        assertEquals(ScreenSpec.MAX_SECTIONS, draft.sections.size)
        assertFalse(draft.canAdd)
    }

    @Test
    fun `a stored home the buy app could not draw is not edited, today's home is`() {
        val broken = ScreenSpec(sections = emptyList())
        assertEquals(HomeDraft(), HomeDraft.of(broken))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeEditorViewModelTest {

    private val dispatcherRule = MainDispatcherRule()
    private lateinit var screens: FakeScreenSpecRepository
    private lateinit var auth: FakeAuthRepository

    @BeforeTest
    fun setup() {
        dispatcherRule.setup()
        screens = FakeScreenSpecRepository()
        auth = FakeAuthRepository().apply { setCurrentUserId("seller-1") }
    }

    @AfterTest
    fun tearDown() = dispatcherRule.tearDown()

    private fun viewModel() = HomeEditorViewModel(screens, auth, listOf("Obst", "Gemüse"))

    private fun stored(): ScreenSpec? = (screens.screens.value[ScreenSpec.HOME] as? StoredDocument.Found)?.value

    @Test
    fun `starts from the stored home`() = runTest {
        val home = ScreenSpec(
            showHero = false,
            sections = listOf(
                FeedSection(id = "n", kind = "NOTICE", title = "Zu", body = "Nur am Stand."),
                FeedSection(id = "catalogue", kind = "CATALOGUE"),
            ),
        )
        screens.screens.value = mapOf(ScreenSpec.HOME to StoredDocument.Found(home))
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.state.value.stored)
        assertEquals(home, vm.state.value.draft.spec)
        assertEquals(listOf("Obst", "Gemüse"), vm.state.value.categories)
    }

    @Test
    fun `a product row is added, filled in, moved and saved`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse(vm.state.value.stored)
        vm.onAction(HomeEditorAction.AddProducts)
        vm.onAction(HomeEditorAction.Save)
        advanceUntilIdle()
        assertEquals(null, stored(), "a row without a heading is not saved")

        vm.onAction(HomeEditorAction.SetTitle("products-1", "Neu da"))
        vm.onAction(HomeEditorAction.SetSource("products-1", "category:Obst"))
        vm.onAction(HomeEditorAction.SetLimit("products-1", 4))
        vm.onAction(HomeEditorAction.Move("products-1", 1))
        vm.onAction(HomeEditorAction.ShowHero(false))
        vm.onAction(HomeEditorAction.Save)
        advanceUntilIdle()

        assertIs<HomeEditorOutcome.Saved>(vm.state.value.outcome)
        val saved = stored()!!
        assertFalse(saved.showHero)
        assertEquals(listOf("catalogue", "products-1"), saved.sections.map { it.id })
        assertEquals(FeedSection(id = "products-1", kind = "PRODUCTS", title = "Neu da", source = "category:Obst", limit = 4), saved.sections[1])
        assertTrue(saved.isUsable)
    }

    @Test
    fun `resetting removes the stored home`() = runTest {
        screens.screens.value = mapOf(ScreenSpec.HOME to StoredDocument.Found(ScreenSpec.bundledHome("", "")))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(HomeEditorAction.ResetToBundled)
        advanceUntilIdle()
        assertIs<HomeEditorOutcome.Reset>(vm.state.value.outcome)
        assertEquals(null, stored())
        assertFalse(vm.state.value.stored)
    }

    @Test
    fun `a failed read is shown, not taken for an empty home, and can be retried`() = runTest {
        val home = ScreenSpec(showHero = false, sections = HomeDraft.START.sections)
        screens.screens.value = mapOf(ScreenSpec.HOME to StoredDocument.Found(home))
        screens.failure = IllegalStateException("Permission denied")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(ErrorType.AUTHORIZATION, vm.state.value.loadError?.type)
        vm.onAction(HomeEditorAction.Save)
        advanceUntilIdle()
        assertEquals(home, stored(), "nothing is saved over a home that was not read")

        screens.failure = null
        vm.onAction(HomeEditorAction.Retry)
        advanceUntilIdle()
        assertNull(vm.state.value.loadError)
        assertEquals(home, vm.state.value.draft.spec)
    }

    @Test
    fun `an unreadable home can only be reset`() = runTest {
        screens.screens.value = mapOf(ScreenSpec.HOME to StoredDocument.Unreadable("not an object"))
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.state.value.stored)
        vm.onAction(HomeEditorAction.Save)
        advanceUntilIdle()
        assertIs<StoredDocument.Unreadable>(screens.screens.value[ScreenSpec.HOME])
        vm.onAction(HomeEditorAction.ResetToBundled)
        advanceUntilIdle()
        assertTrue(screens.screens.value.isEmpty())
        assertNull(vm.state.value.loadError)
    }
}
