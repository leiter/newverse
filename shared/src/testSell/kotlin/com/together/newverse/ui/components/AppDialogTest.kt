package com.together.newverse.ui.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.together.newverse.ui.kit.ACTION_BUTTON
import com.together.newverse.ui.kit.KIT_DIALOG
import com.together.newverse.ui.state.DialogState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The seller's DialogState drawn as KitDialogs, with each answer going where it did. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class AppDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aConfirmationConfirmsOrCloses() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            AppDialog(DialogState.Confirmation("Sure?", "It cannot be undone."), onDismiss = { calls += "dismiss" }, onConfirm = { calls += "confirm" })
        }
        composeRule.onNodeWithTag("$KIT_DIALOG/confirmation").assertExists()
        composeRule.onNodeWithText("It cannot be undone.").assertExists()
        composeRule.onNodeWithTag("$ACTION_BUTTON/confirm").performClick()
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").performClick()
        assertEquals(listOf("confirm", "dismiss"), calls)
    }

    @Test
    fun anErrorWithoutRetryClosesOnBothAnswers() {
        var closed = 0
        composeRule.setContent { AppDialog(DialogState.Error(message = "Offline"), onDismiss = { closed++ }) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/confirm").performClick()
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").performClick()
        assertEquals(2, closed)
    }

    @Test
    fun informationHasOneAnswer() {
        var closed = false
        composeRule.setContent { AppDialog(DialogState.Information("Saved", "All done."), onDismiss = { closed = true }) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").assertDoesNotExist()
        composeRule.onNodeWithTag("$ACTION_BUTTON/dismiss-ok").performClick()
        assertEquals(true, closed)
    }
}
