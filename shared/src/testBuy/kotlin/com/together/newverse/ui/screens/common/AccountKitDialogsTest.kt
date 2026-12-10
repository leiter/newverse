package com.together.newverse.ui.screens.common

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.together.newverse.ui.components.ChangePasswordDialog
import com.together.newverse.ui.kit.ACTION_BUTTON
import com.together.newverse.ui.state.ChangePasswordState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The password dialogs both login screens and the profile open, on KitDialog. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class AccountKitDialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resetStartsWithTheLoginEmailAndSendsIt() {
        val sent = mutableListOf<String>()
        composeRule.setContent { PasswordResetDialog("a@b.de", isLoading = false, onSend = { sent += it }, onDismiss = {}) }
        composeRule.onNodeWithTag("InputField/reset-email").assertTextContains("a@b.de")
        composeRule.onNodeWithTag("$ACTION_BUTTON/send").performClick()
        assertEquals(listOf("a@b.de"), sent)
    }

    @Test
    fun resetRefusesAnEmptyAddressAndSaysSo() {
        val sent = mutableListOf<String>()
        composeRule.setContent { PasswordResetDialog("", isLoading = false, onSend = { sent += it }, onDismiss = {}) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/send").performClick()
        composeRule.onNodeWithText("Email is required", substring = true).assertExists()
        assertEquals(emptyList(), sent)
    }

    @Test
    fun whileSendingCancelIsOff() {
        composeRule.setContent { PasswordResetDialog("a@b.de", isLoading = true, onSend = {}, onDismiss = {}) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/cancel").assertIsNotEnabled()
    }

    @Test
    fun changePasswordIsOffUntilTheFormHolds() {
        val calls = mutableListOf<String>()
        fun show(state: ChangePasswordState) = composeRule.setContent {
            ChangePasswordDialog(state, {}, {}, {}, onConfirm = { calls += "change" }, onDismiss = {})
        }
        show(ChangePasswordState(visible = true, currentPassword = "old1", newPassword = "new123", confirmPassword = "new123"))
        composeRule.onNodeWithTag("$ACTION_BUTTON/change").assertIsEnabled().performClick()
        assertEquals(listOf("change"), calls)
    }

    @Test
    fun changePasswordWithAMismatchIsOff() {
        composeRule.setContent {
            ChangePasswordDialog(
                ChangePasswordState(visible = true, currentPassword = "old1", newPassword = "new123", confirmPassword = "new124"),
                {}, {}, {}, onConfirm = {}, onDismiss = {},
            )
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/change").assertIsNotEnabled()
    }
}
