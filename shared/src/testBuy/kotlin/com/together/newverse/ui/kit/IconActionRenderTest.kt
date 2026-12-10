package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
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
class IconActionRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tag = "$ICON_ACTION/msg"

    @Test
    fun itIsNamedAndReportsAPress() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { IconAction(IconActionSpec("msg", IconRef("message"), "Messages"), { actions += it }) }
        val node = composeRule.onNodeWithTag(tag).assertContentDescriptionEquals("Messages")
        // The touch area, not the drawn 40 dp: Material extends it to the minimum.
        val touch = node.fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) { assert(touch.width >= 48.dp.toPx() - 0.5f && touch.height >= 48.dp.toPx() - 0.5f) { "touch $touch" } }
        node.performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("msg", PART_PRESS)), actions)
    }

    @Test
    fun theBadgeIsSaidNotJustDrawn() {
        composeRule.setContent {
            IconAction(IconActionSpec("msg", IconRef("message"), "Messages", badge = IconBadge("3 new", 3)), {})
        }
        composeRule.onNodeWithTag(tag)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "3 new"))
    }

    @Test
    fun aToggleIsReadAsOnOrOffAndReportsTheNewValue() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            IconAction(IconActionSpec("msg", IconRef("favorite-border"), "Favourite", selected = false, selectedIcon = IconRef("favorite")), { actions += it })
        }
        composeRule.onNodeWithTag(tag)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
            .performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Toggle("msg", PART_PRESS, true)), actions)
    }

    @Test
    fun loadingTakesNoPressAndIsHeard() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { IconAction(IconActionSpec("msg", IconRef("send"), "Send"), { actions += it }, state = KitState.Loading) }
        composeRule.onNodeWithTag(tag).assertIsNotEnabled()
            .assertContentDescriptionEquals("Send, Loading")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Polite))
        assertEquals(emptyList<KitAction>(), actions)
    }

    @Test
    fun aToggleCanSayItsStateInItsOwnWords() {
        composeRule.setContent {
            IconAction(IconActionSpec("msg", IconRef("favorite"), "Favourite", selected = true, spokenState = "marked"), {})
        }
        composeRule.onNodeWithTag(tag)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "marked"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
    }
}
