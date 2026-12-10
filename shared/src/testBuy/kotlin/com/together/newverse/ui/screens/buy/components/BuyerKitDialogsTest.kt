package com.together.newverse.ui.screens.buy.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.together.newverse.domain.model.Invitation
import com.together.newverse.ui.kit.ACTION_BUTTON
import com.together.newverse.ui.kit.KIT_DIALOG
import com.together.newverse.ui.state.ConnectionConfirmation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The buyer's dialogs on KitDialog: tagged, titled by a heading, answers wired. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class BuyerKitDialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun logoutWarningListsWhatGoesAndAnswersBothWays() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            LogoutWarningDialog(onDismiss = { calls += "dismiss" }, onConfirmLogout = { calls += "logout" })
        }
        composeRule.onNodeWithTag("$KIT_DIALOG/logout-warning").assertExists()
        composeRule.onNode(heading).assertExists()
        composeRule.onNodeWithText("Favorites", substring = true).assertExists()
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").performClick()
        composeRule.onNodeWithTag("$ACTION_BUTTON/logout").performClick()
        assertEquals(listOf("dismiss", "logout"), calls)
    }

    @Test
    fun connectionConfirmNamesTheSeller() {
        var accepted = false
        val invitation = Invitation(id = "i", sellerId = "s", createdAt = 0, expiresAt = 1)
        composeRule.setContent {
            ConnectionConfirmDialog(ConnectionConfirmation(invitation, "Hof Linde"), onConfirm = { accepted = true }, onDismiss = {})
        }
        composeRule.onNodeWithText("Hof Linde", substring = true).assertExists()
        composeRule.onNodeWithTag("$ACTION_BUTTON/accept").performClick()
        assertEquals(true, accepted)
    }
}
