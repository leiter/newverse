package com.together.newverse.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AllergenProfileTest {

    @Test
    fun `an empty profile knows nothing and claims nothing`() {
        val profile = AllergenProfile.EMPTY

        assertFalse(profile.hasData)
        assertTrue(profile.contains.isEmpty())
        assertTrue(profile.traces.isEmpty())
        // The point: not a single allergen reads as absent.
        assertTrue(Allergen.entries.all { profile[it] == AllergenDeclaration.UNKNOWN })
    }

    @Test
    fun `of writes one character per allergen in ordinal order`() {
        val profile = AllergenProfile.of(
            mapOf(
                Allergen.GLUTEN to AllergenDeclaration.CONTAINS,
                Allergen.SCHWEFELDIOXID to AllergenDeclaration.TRACES
            )
        )

        assertEquals(Allergen.entries.size, profile.code.length)
        assertEquals('J', profile.code.first())
        assertEquals('S', profile.code.last())
    }

    @Test
    fun `of collapses an all-unknown map to empty`() {
        val profile = AllergenProfile.of(
            Allergen.entries.associateWith { AllergenDeclaration.UNKNOWN }
        )

        assertEquals(AllergenProfile.EMPTY, profile)
    }

    @Test
    fun `a profile round-trips through its stored code`() {
        val declarations = mapOf(
            Allergen.MILCH to AllergenDeclaration.CONTAINS,
            Allergen.SOJA to AllergenDeclaration.TRACES,
            Allergen.FISCH to AllergenDeclaration.ABSENT
        )
        val profile = AllergenProfile.of(declarations)

        val restored = AllergenProfile.parse(profile.code)

        assertEquals(profile, restored)
        assertEquals(listOf(Allergen.MILCH), restored.contains)
        assertEquals(listOf(Allergen.SOJA), restored.traces)
        assertEquals(AllergenDeclaration.ABSENT, restored[Allergen.FISCH])
    }

    @Test
    fun `a short stored code pads to unknown rather than shifting`() {
        // What a code written before an allergen was appended looks like.
        val restored = AllergenProfile.parse("JN")

        assertEquals(AllergenDeclaration.CONTAINS, restored[Allergen.GLUTEN])
        assertEquals(AllergenDeclaration.ABSENT, restored[Allergen.MILCH])
        assertEquals(AllergenDeclaration.UNKNOWN, restored[Allergen.SCHWEFELDIOXID])
    }

    @Test
    fun `a longer stored code drops what this build cannot name`() {
        val restored = AllergenProfile.parse("N".repeat(Allergen.entries.size) + "JJJ")

        assertEquals(Allergen.entries.size, restored.code.length)
    }

    @Test
    fun `an empty or blank stored code is empty`() {
        assertEquals(AllergenProfile.EMPTY, AllergenProfile.parse(""))
        assertEquals(AllergenProfile.EMPTY, AllergenProfile.parse("   "))
        assertEquals(
            AllergenProfile.EMPTY,
            AllergenProfile.parse("-".repeat(Allergen.entries.size))
        )
    }

    @Test
    fun `an unreadable character reads as unknown`() {
        val restored = AllergenProfile.parse("xJ")

        assertEquals(AllergenDeclaration.UNKNOWN, restored[Allergen.GLUTEN])
        assertEquals(AllergenDeclaration.CONTAINS, restored[Allergen.MILCH])
    }

    @Test
    fun `a cell value maps to a declaration, and anything else to unknown`() {
        assertEquals(AllergenDeclaration.CONTAINS, AllergenDeclaration.fromCell("J"))
        assertEquals(AllergenDeclaration.TRACES, AllergenDeclaration.fromCell(" s "))
        assertEquals(AllergenDeclaration.ABSENT, AllergenDeclaration.fromCell("n"))
        assertEquals(AllergenDeclaration.UNKNOWN, AllergenDeclaration.fromCell(""))
        assertEquals(AllergenDeclaration.UNKNOWN, AllergenDeclaration.fromCell("ja"))
        assertEquals(AllergenDeclaration.UNKNOWN, AllergenDeclaration.fromCell("?"))
    }

    @Test
    fun `allergens are looked up by Terra's own heading`() {
        assertEquals(Allergen.SCHALENFRUECHTE, Allergen.byGermanName("Schalenfrüchte"))
        assertEquals(Allergen.ERDNUESSE, Allergen.byGermanName(" erdnüsse "))
        assertEquals(null, Allergen.byGermanName("Beschreibung"))
    }

    @Test
    fun `lactose is carried but is not one of the declarable allergens`() {
        // Terra's fifteenth column. Kept because they fill it where they can assert it,
        // flagged here so nothing treats it as an Annex II allergen.
        assertTrue(Allergen.entries.contains(Allergen.LACTOSE))
        assertEquals("Lactose", Allergen.LACTOSE.germanName)
    }
}
