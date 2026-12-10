package com.together.newverse.ui.theme.spec

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrandColourTest {

    @Test
    fun keepsThePickedColourAtTheFillTone() {
        val family = BrandColour.family("#0b4f8a")!!
        assertEquals("#0B4F8A", family["t40"])
        assertEquals(BrandColour.PRIMARY_TONES.map { "t$it" }.toSet(), family.keys)
    }

    @Test
    fun tonesGetLighterWithTheirNumber() {
        val family = BrandColour.family("#0A6308")!!
        val lightness = BrandColour.PRIMARY_TONES.map { luminanceOf(family.getValue("t$it")) }
        assertEquals(lightness.sorted(), lightness)
    }

    @Test
    fun aNonColourIsRefused() {
        assertNull(BrandColour.family("green"))
        assertNull(BrandColour.family("#12345"))
        assertEquals(BodenschaetzeTheme, BodenschaetzeTheme.withBrandColour("nope"))
    }

    @Test
    fun aDarkBrandColourGivesAUsableTheme() {
        val theme = BodenschaetzeTheme.withBrandColour("#0B4F8A")
        assertEquals("#0B4F8A", theme.brandColour)
        assertEquals(emptyList(), themeProblems(theme))
    }

    @Test
    fun aPaleBrandColourIsCaughtByTheContrastCheck() {
        assertTrue(themeProblems(BodenschaetzeTheme.withBrandColour("#FFE680")).isNotEmpty())
    }

    @Test
    fun theBundledGreenRegeneratedStillPasses() {
        assertEquals(emptyList(), themeProblems(BodenschaetzeTheme.withBrandColour("#0A6308")))
    }

    private fun luminanceOf(hex: String): Double = contrast(parseHex(hex)!!, parseHex("#000000")!!)
}
