package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ChipRowRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun row(choice: ChipChoice) = ChipRowSpec(
        "days",
        listOf(ChipSpec("mon", "Mon", selected = true), ChipSpec("tue", "Tue", selected = false)),
        choice,
    )

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
    private fun hasState(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    @Test
    fun aTapReportsTheStateTheChipAsksFor() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ChipRow(row(ChipChoice.Multi), { actions += it }) }
        composeRule.onNodeWithTag("$CHIP_ROW/days/mon").performClick()
        composeRule.onNodeWithTag("$CHIP_ROW/days/tue").performClick()
        assertEquals<List<KitAction>>(
            listOf(KitAction.Toggle("days", "mon", false), KitAction.Toggle("days", "tue", true)),
            actions,
        )
    }

    @Test
    fun multiChipsAreCheckboxesWithAStateInWords() {
        composeRule.setContent { ChipRow(row(ChipChoice.Multi), {}) }
        composeRule.onNodeWithTag("$CHIP_ROW/days/mon").assert(hasRole(Role.Checkbox)).assert(hasState("Selected"))
        composeRule.onNodeWithTag("$CHIP_ROW/days/tue").assert(hasState("Not selected"))
    }

    @Test
    fun singleChipsAreRadioButtonsInAGroup() {
        composeRule.setContent { ChipRow(row(ChipChoice.Single), {}) }
        composeRule.onNodeWithTag("$CHIP_ROW/days/mon").assert(hasRole(Role.RadioButton))
        composeRule.onNodeWithTag("$CHIP_ROW/days").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
    }

    @Test
    fun aSpokenLabelReplacesTheShortOne() {
        composeRule.setContent {
            ChipRow(ChipRowSpec("f", listOf(ChipSpec("all", "All 16", false, spokenLabel = "All, 16 articles"))), {})
        }
        composeRule.onNodeWithTag("$CHIP_ROW/f/all").assertContentDescriptionEquals("All, 16 articles")
    }

    @Test
    fun disabledChipsTakeNoTapAndKeepTheirTouchArea() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ChipRow(row(ChipChoice.Multi), { actions += it }, state = KitState.Disabled) }
        composeRule.onNodeWithTag("$CHIP_ROW/days/tue").assertIsNotEnabled().performClick()
        assertEquals(emptyList(), actions)
        composeRule.onNodeWithTag("$CHIP_ROW/days/tue").assertTouchHeightIsEqualTo(48.dp)
    }
}
