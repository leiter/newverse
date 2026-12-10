package com.together.newverse.ui.kit

import kotlin.test.Test
import kotlin.test.assertEquals

class AvatarTextTest {
    @Test
    fun initialsTakeTheFirstTwoWords() {
        assertEquals("ML", initialsOf("Mandy Leiter"))
        assertEquals("M", initialsOf("  marco "))
        assertEquals("HL", initialsOf("Hof  Linde Berlin"))
        assertEquals("?", initialsOf(""))
    }

    @Test
    fun aFlagIsTwoRegionalIndicators() {
        assertEquals("🇩🇪", flagOf("de"))
        assertEquals("🇦🇹", flagOf("AT"))
        assertEquals("🏳", flagOf("DEU"))
    }
}
