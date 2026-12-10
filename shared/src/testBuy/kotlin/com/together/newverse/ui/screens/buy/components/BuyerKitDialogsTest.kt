package com.together.newverse.ui.screens.buy.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.together.newverse.domain.model.Invitation
import com.together.newverse.ui.kit.ACTION_BUTTON
import com.together.newverse.ui.kit.INPUT_FIELD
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

    @Test
    fun whileDeletingCancelIsOffAndTheWorkIsSaid() {
        composeRule.setContent { DeleteAccountDialog(isLoading = true, onConfirm = {}, onDismiss = {}) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").assertIsNotEnabled()
        composeRule.onNodeWithTag("$ACTION_BUTTON/delete").assertIsNotEnabled()
        composeRule.onNodeWithText("Deleting account", substring = true).assertExists()
    }

    @Test
    fun whileLinkingEveryAnswerIsOff() {
        composeRule.setContent { LinkAccountDialog(onDismiss = {}, onLinkWithGoogle = {}, onLinkWithEmail = {}, isLinking = true) }
        listOf("google", "email", "cancel").forEach {
            composeRule.onNodeWithTag("$ACTION_BUTTON/$it").assertIsNotEnabled()
        }
    }

    @Test
    fun emailLinkingSaysWhyItIsOffAndComesOnWhenFilled() {
        var filled by mutableStateOf(false)
        composeRule.setContent {
            EmailLinkingDialog(
                email = if (filled) "a@b.de" else "",
                password = if (filled) "abc123" else "",
                confirmPassword = if (filled) "abc123" else "",
                error = null, isLinking = false,
                onEmailChange = {}, onPasswordChange = {}, onConfirmPasswordChange = {},
                onConfirm = {}, onDismiss = {},
            )
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/link")
            .assertIsNotEnabled()
            .assertContentDescriptionContains("fill in all fields first", substring = true)
        listOf("email", "password", "confirm-password").forEach {
            composeRule.onNodeWithTag("$INPUT_FIELD/$it", useUnmergedTree = true).assertExists()
        }
        filled = true
        composeRule.onNodeWithTag("$ACTION_BUTTON/link").assertIsEnabled()
        // The match is said in words, not only shown by a tick.
        composeRule.onNodeWithText("Passwords match", substring = true, useUnmergedTree = true).assertExists()
    }
}
