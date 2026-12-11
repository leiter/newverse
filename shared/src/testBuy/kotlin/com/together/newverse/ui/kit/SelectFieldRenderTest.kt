package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class SelectFieldRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val spec = SelectFieldSpec(
        "unit", "Unit",
        listOf(SelectOption("kg", "Kilogram"), SelectOption("pc", "Piece")),
        selected = "kg",
    )

    @Test
    fun theFieldIsOneDropDownStopNamedByLabelAndValue() {
        composeRule.setContent { SelectField(spec, {}) }
        composeRule.onNodeWithTag("$SELECT_FIELD/unit")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
            .assertContentDescriptionEquals("Unit, Kilogram")
    }

    @Test
    fun pickingAnOptionReportsItsIdAndTheOpenOneIsMarked() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { SelectField(spec, { actions += it }) }
        composeRule.onNodeWithTag("$SELECT_FIELD/unit").performClick()
        composeRule.onNodeWithTag("$SELECT_FIELD/unit/kg").assertIsSelected()
        composeRule.onNodeWithTag("$SELECT_FIELD/unit/pc").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Select("unit", "pc")), actions)
    }

    @Test
    fun aValueNoLongerOfferedStillShows() {
        composeRule.setContent { SelectField(spec.copy(selected = "Bund"), {}) }
        composeRule.onNodeWithTag("$SELECT_FIELD/unit").assertContentDescriptionEquals("Unit, Bund")
    }

    @Test
    fun nothingPickedIsNamedByTheLabelAlone() {
        composeRule.setContent { SelectField(spec.copy(selected = null), {}) }
        composeRule.onNodeWithTag("$SELECT_FIELD/unit").assertContentDescriptionEquals("Unit")
    }

    @Test
    fun disabledOpensNothing() {
        composeRule.setContent { SelectField(spec, {}, state = KitState.Disabled) }
        composeRule.onNodeWithTag("$SELECT_FIELD/unit").assertIsNotEnabled()
    }
}
