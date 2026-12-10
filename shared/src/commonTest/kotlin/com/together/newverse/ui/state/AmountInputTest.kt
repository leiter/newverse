package com.together.newverse.ui.state

import com.together.newverse.ui.kit.filterAmountInput
import com.together.newverse.ui.kit.formatQuantity
import com.together.newverse.ui.kit.parseAmount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountInputTest {
    @Test
    fun aDigitTypedNextToALoneZeroReplacesIt() {
        assertEquals("5", filterAmountInput("0", "05"))
        assertEquals("5", filterAmountInput("0", "50"))
    }

    @Test
    fun leadingZerosGoButNotBeforeADecimalMark() {
        assertEquals("12", filterAmountInput("12", "0012"))
        assertEquals("0,5", filterAmountInput("0,", "0,5"))
    }

    @Test
    fun onlyDigitsAndOneDecimalMarkGetThrough() {
        assertEquals("1,5", filterAmountInput("1,", "1,5kg"))
        assertNull(filterAmountInput("1,5", "1,5,"))
        assertNull(filterAmountInput("1.5", "1.5."))
    }

    @Test
    fun parsesBothMarksAndAnEmptyFieldIsZero() {
        assertEquals(1.5, parseAmount("1,5"))
        assertEquals(1.5, parseAmount("1.5"))
        assertEquals(0.0, parseAmount(""))
        assertEquals(0.0, parseAmount(","))
    }

    @Test
    fun aWeightIsShownWithoutFloatingPointNoise() {
        assertEquals("0,3", formatQuantity(0.1 + 0.2, isWeightBased = true))
        assertEquals("2", formatQuantity(2.0, isWeightBased = true))
        assertEquals("3", formatQuantity(3.0, isWeightBased = false))
    }
}
