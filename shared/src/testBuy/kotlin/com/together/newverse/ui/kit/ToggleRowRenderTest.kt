package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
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
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ToggleRowRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tag = "$TOGGLE_ROW/push"

    @Test
    fun aTapAnywhereReportsTheNewState() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ToggleRow(ToggleRowSpec("push", "Push", on = false), { actions += it }) }
        composeRule.onNodeWithTag(tag).performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Toggle("push", PART_TOGGLE, true)), actions)
    }

    @Test
    fun theRowIsOneSwitchWithLabelDescriptionAndState() {
        composeRule.setContent { ToggleRow(ToggleRowSpec("push", "Push", on = true, description = "On this device"), {}) }
        val node = composeRule.onNodeWithTag(tag)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
            .fetchSemanticsNode()
        val text = node.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        assertTrue("Push" in text && "On this device" in text, text)
        // The drawn switch is no second target.
        assertEquals(0, node.children.count { it.config.contains(SemanticsProperties.Role) })
    }

    @Test
    fun theCheckboxStyleIsReadAsACheckbox() {
        composeRule.setContent { ToggleRow(ToggleRowSpec("push", "Terms", on = false, style = ToggleStyle.Checkbox), {}) }
        composeRule.onNodeWithTag(tag).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
    }

    @Test
    fun disabledTakesNoTapAndKeepsTheTouchFloor() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ToggleRow(ToggleRowSpec("push", "Push", on = false), { actions += it }, state = KitState.Disabled) }
        composeRule.onNodeWithTag(tag).assertIsNotEnabled().performClick()
        assertEquals(emptyList(), actions)
        composeRule.onNodeWithTag(tag).assertTouchHeightIsEqualTo(48.dp)
    }
}
