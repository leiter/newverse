package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class QuantityStepperRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun tag(part: String) = "$QUANTITY_STEPPER/a1/$part"

    private fun show(spec: QuantityStepperSpec, state: KitState = KitState.Ready): MutableList<KitAction> {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { QuantityStepper(spec, { actions += it }, state = state) }
        return actions
    }

    @Test
    fun stepsByOneAndNeverBelowZero() {
        val actions = show(QuantityStepperSpec("a1", 0.0, "Stück", weightBased = false))
        composeRule.onNodeWithTag(tag(PART_INCREASE)).performClick()
        composeRule.onNodeWithTag(tag(PART_DECREASE)).performClick()
        assertEquals(
            listOf(1.0, 0.0),
            actions.filterIsInstance<KitAction.ValueChange>().map { it.value },
        )
    }

    @Test
    fun typingReportsTheParsedAmount() {
        val actions = show(QuantityStepperSpec("a1", 1.0, "kg", weightBased = true))
        composeRule.onNodeWithTag(tag(PART_AMOUNT)).performTextReplacement("1,25")
        assertEquals(1.25, actions.filterIsInstance<KitAction.ValueChange>().last().value)
    }

    @Test
    fun aWeightHasNoStepButtons() {
        show(QuantityStepperSpec("a1", 1.0, "kg", weightBased = true))
        assertEquals(0, composeRule.onAllNodesWithTag(tag(PART_INCREASE)).fetchSemanticsNodes().size)
    }

    @Test
    fun theCompactButtonsStillHaveA48dpTouchArea() {
        show(QuantityStepperSpec("a1", 1.0, "Stück", weightBased = false, size = StepperSize.Compact))
        val node = composeRule.onNodeWithTag(tag(PART_INCREASE)).fetchSemanticsNode()
        val touch = node.touchBoundsInRoot
        val px48 = with(composeRule.density) { 48.dp.toPx() }
        assertTrue(touch.width >= px48 - 0.5f && touch.height >= px48 - 0.5f, "touch area $touch < 48dp ($px48 px)")
    }

    @Test
    fun aScreenReaderGoesAmountThenPlusThenMinus() {
        show(QuantityStepperSpec("a1", 1.0, "Stück", weightBased = false))
        fun index(part: String) = composeRule.onNodeWithTag(tag(part)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.TraversalIndex)
        assertEquals(listOf(0f, 1f, 2f), listOf(index(PART_AMOUNT), index(PART_INCREASE), index(PART_DECREASE)))
    }

    @Test
    fun disabledOffersNothing() {
        show(QuantityStepperSpec("a1", 1.0, "Stück", weightBased = false), KitState.Disabled)
        composeRule.onNodeWithTag(tag(PART_INCREASE)).assertIsNotEnabled()
        composeRule.onNodeWithTag(tag(PART_AMOUNT)).assertIsNotEnabled()
    }
}
