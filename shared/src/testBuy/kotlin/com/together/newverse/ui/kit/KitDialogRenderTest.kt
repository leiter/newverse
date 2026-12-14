package com.together.newverse.ui.kit

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class KitDialogRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val cancel = ActionButtonSpec("cancel", "Cancel", ButtonVariant.Text)

    @Test
    fun anAnswerIsReportedByItsButtonId() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitDialog(KitDialogSpec("d", "Title", "Message", ActionButtonSpec("ok", "OK"), listOf(cancel)), { actions += it })
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/ok").performClick()
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("d", "ok"), KitAction.Invoke("d", "cancel")), actions)
    }

    @Test
    fun aPickerHasNoConfirmAndShowsItsContent() {
        composeRule.setContent {
            KitDialog(KitDialogSpec("p", "Pick a date", others = listOf(cancel)), {}) { Text("Thursday") }
        }
        composeRule.onNodeWithText("Thursday").assertExists()
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").assertExists()
    }

    @Test
    fun whileBusyTheOtherAnswersAreOff() {
        composeRule.setContent {
            KitDialog(KitDialogSpec("m", "Merge", confirm = ActionButtonSpec("ok", "Merge"), others = listOf(cancel)), {}, state = KitState.Loading)
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").assertIsNotEnabled()
    }

    @Test
    fun aDialogWaitingForTheNetworkCanBeLeft() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitDialog(
                KitDialogSpec("m", "Book", confirm = ActionButtonSpec("ok", "Book"), others = listOf(cancel), dismissWhileBusy = true),
                { actions += it },
                state = KitState.Loading,
            )
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("m", "cancel")), actions)
    }
}
