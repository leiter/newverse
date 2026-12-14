package com.together.newverse.ui.screens.sell

import com.together.newverse.data.fake.FakeAuthRepository
import com.together.newverse.data.fake.FakeBrandRepository
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.test.MainDispatcherRule
import com.together.newverse.ui.state.ErrorType
import com.together.newverse.ui.brand.BodenschaetzeIdentity
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import com.together.newverse.ui.theme.spec.brandColour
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

@OptIn(ExperimentalCoroutinesApi::class)
class BrandEditorViewModelTest {

    private val dispatcherRule = MainDispatcherRule()
    private lateinit var brand: FakeBrandRepository
    private lateinit var auth: FakeAuthRepository

    @BeforeTest
    fun setup() {
        dispatcherRule.setup()
        brand = FakeBrandRepository()
        auth = FakeAuthRepository().apply { setCurrentUserId("seller-1") }
    }

    @AfterTest
    fun tearDown() = dispatcherRule.tearDown()

    private fun viewModel() = BrandEditorViewModel(brand, auth)

    @Test
    fun startsFromTheBundledBrandWhenNothingIsStored() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val state = vm.state.value
        assertFalse(state.loading)
        assertFalse(state.stored)
        assertEquals("Bodenschätze", state.draft.name)
        assertEquals(BodenschaetzeTheme.brandColour, state.draft.colour)
        assertTrue(state.draft.canSave)
    }

    @Test
    fun startsFromTheStoredBrand() = runTest {
        brand.identity.value = StoredDocument.Found(BrandIdentity(displayName = "Probehof", tagline = mapOf("de" to "Frisch", "en" to "Fresh")))
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.state.value.stored)
        assertEquals("Probehof", vm.state.value.draft.name)
        assertEquals("Frisch", vm.state.value.draft.tagline)
    }

    @Test
    fun savesBothDocumentsAndKeepsOtherLanguages() = runTest {
        brand.identity.value = StoredDocument.Found(BrandIdentity(displayName = "Hof", tagline = mapOf("de" to "Alt", "en" to "Old")))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.SetName("Probehof"))
        vm.onAction(BrandEditorAction.SetTagline("Neu"))
        vm.onAction(BrandEditorAction.SetColour("#0b4f8a"))
        vm.onAction(BrandEditorAction.Save)
        advanceUntilIdle()

        val identity = assertIs<StoredDocument.Found<BrandIdentity>>(brand.identity.value).value
        assertEquals("Probehof", identity.displayName)
        assertEquals(mapOf("de" to "Neu", "en" to "Old"), identity.tagline)
        val theme = assertIs<StoredDocument.Found<com.together.newverse.ui.theme.spec.ThemeSpec>>(brand.theme.value).value
        assertEquals("#0B4F8A", theme.brandColour)
        assertEquals(BrandEditorOutcome.Saved, vm.state.value.outcome)
    }

    @Test
    fun refusesAPaleColourAndWritesNothing() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.SetColour("#FFE680"))
        assertTrue(vm.state.value.draft.colourUnreadable)
        assertFalse(vm.state.value.draft.canSave)
        vm.onAction(BrandEditorAction.Save)
        advanceUntilIdle()
        assertEquals(StoredDocument.None, brand.theme.value)
        assertEquals(StoredDocument.None, brand.identity.value)
    }

    @Test
    fun refusesAnEmptyNameAndAnInsecureLink() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.SetName("  "))
        assertTrue(vm.state.value.draft.nameProblem)
        vm.onAction(BrandEditorAction.SetName("Hof"))
        vm.onAction(BrandEditorAction.SetPrivacyUrl("http://example.org"))
        assertTrue(vm.state.value.draft.privacyProblem)
        assertFalse(vm.state.value.draft.canSave)
    }

    @Test
    fun aRefusedWriteIsReported() = runTest {
        brand.writeFailure = IllegalStateException("Permission denied")
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.Save)
        advanceUntilIdle()
        assertEquals(BrandEditorOutcome.Failed("Permission denied"), vm.state.value.outcome)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun resetRemovesBothDocuments() = runTest {
        brand.identity.value = StoredDocument.Found(BrandIdentity(displayName = "Probehof"))
        brand.theme.value = StoredDocument.Found(BodenschaetzeTheme)
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.ResetToBundled)
        advanceUntilIdle()
        assertEquals(StoredDocument.None, brand.identity.value)
        assertEquals(StoredDocument.None, brand.theme.value)
        assertEquals(BodenschaetzeIdentity.displayName, vm.state.value.draft.name)
        assertFalse(vm.state.value.stored)
    }

    @Test
    fun aFailedReadIsShownAndNothingIsSavedOverTheStoredBrand() = runTest {
        val probehof = StoredDocument.Found(BrandIdentity(displayName = "Probehof"))
        brand.identity.value = probehof
        brand.failure = IllegalStateException("Permission denied")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(ErrorType.AUTHORIZATION, vm.state.value.loadError?.type)
        vm.onAction(BrandEditorAction.Save)
        advanceUntilIdle()
        assertEquals(probehof, brand.identity.value)

        brand.failure = null
        vm.onAction(BrandEditorAction.Retry)
        advanceUntilIdle()
        assertNull(vm.state.value.loadError)
        assertEquals("Probehof", vm.state.value.draft.name)
    }

    @Test
    fun refusesTextsTheDatabaseWouldRefuse() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrandEditorAction.SetTagline("x".repeat(201)))
        assertTrue(vm.state.value.draft.taglineProblem)
        assertFalse(vm.state.value.draft.canSave)
        vm.onAction(BrandEditorAction.SetTagline("x".repeat(200)))
        assertTrue(vm.state.value.draft.canSave)
        vm.onAction(BrandEditorAction.SetLogoUrl("https://example.org/" + "x".repeat(500)))
        assertTrue(vm.state.value.draft.logoTooLong)
        vm.onAction(BrandEditorAction.Save)
        advanceUntilIdle()
        assertEquals(StoredDocument.None, brand.theme.value, "no half-saved brand")
    }
}
