package com.together.newverse.ui.navigation.frame

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.together.newverse.domain.model.ActionIcon
import com.together.newverse.domain.model.ActionLocation
import com.together.newverse.ui.kit.IntentKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitIntent
import com.together.newverse.ui.kit.PART_PRESS
import com.together.newverse.ui.navigation.TopBarTitleSlot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class TopBarFrameActionsRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun button(id: String) = PublishedButtonSpec(id, "Label $id", KitIntent(IntentKind.OPEN_URL, "example.org/$id"))

    @Test
    fun aSinglePublishedButtonIsItsOwnLabelledButton() {
        val actions = mutableListOf<KitAction>()
        val frame = TopBarFrame(TopBarTitleSlot.Plain("x"), published = listOf(button("a")))
        composeRule.setContent { TopBarFrameActions(frame) { actions += it } }
        composeRule.onNodeWithTag("$FRAME_ITEM/a").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("a", PART_PRESS)), actions)
    }

    @Test
    fun morePublishedButtonsFoldIntoAMenu() {
        val actions = mutableListOf<KitAction>()
        val frame = TopBarFrame(TopBarTitleSlot.Plain("x"), published = listOf(button("a"), button("b")))
        composeRule.setContent { TopBarFrameActions(frame) { actions += it } }
        composeRule.onNodeWithTag("IconAction/seller-actions").performClick()
        composeRule.onNodeWithTag("$FRAME_ITEM/b").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("b", PART_PRESS)), actions)
    }

    @Test
    fun aCollapsedRowExpandsOnATapAndGoesOnALongPress() {
        val actions = mutableListOf<KitAction>()
        val frame = TopBarFrame(
            TopBarTitleSlot.Plain("x"),
            collapsed = listOf(CollapsedRowSpec(ActionLocation.TOPBAR_HOME_TITLE, ActionIcon.INFO)),
        )
        composeRule.setContent { TopBarFrameActions(frame) { actions += it } }
        val id = TopBarFrame.collapsedId(ActionLocation.TOPBAR_HOME_TITLE)
        composeRule.onNodeWithTag("$FRAME_ITEM/$id").performClick()
        composeRule.onNodeWithTag("$FRAME_ITEM/$id").performTouchInput { longClick() }
        assertEquals<List<KitAction>>(
            listOf(KitAction.Invoke(id, TopBarFrame.PART_EXPAND), KitAction.Invoke(id, TopBarFrame.PART_DISMISS_ROW)),
            actions,
        )
    }

    @Test
    fun theChoiceIconReportsItsSlot() {
        val actions = mutableListOf<KitAction>()
        val frame = TopBarFrame(TopBarTitleSlot.Plain("x"), choice = ChoiceIconSpec(ActionLocation.TOPBAR_HOME_CHOICE, ActionIcon.HELP))
        composeRule.setContent { TopBarFrameActions(frame) { actions += it } }
        composeRule.onNodeWithTag("$FRAME_ITEM/${TopBarFrame.choiceId(ActionLocation.TOPBAR_HOME_CHOICE)}").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke(TopBarFrame.choiceId(ActionLocation.TOPBAR_HOME_CHOICE), PART_PRESS)), actions)
    }
}
