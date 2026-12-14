package com.together.newverse.ui.kit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class InputFieldRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tag = "$INPUT_FIELD/name"

    @Test
    fun typingReportsTheWholeNewValue() {
        val texts = mutableListOf<String>()
        composeRule.setContent {
            var value by remember { mutableStateOf("Ab") }
            InputField(InputFieldSpec("name", "Name", value), { a ->
                if (a is KitAction.TextChange) { texts += a.text; value = a.text }
            })
        }
        composeRule.onNodeWithTag(tag).performTextReplacement("Abc")
        assertEquals("Abc", texts.last())
    }

    @Test
    fun anErrorIsSaidAndShown() {
        composeRule.setContent { InputField(InputFieldSpec("name", "Name", "", error = "Required"), {}) }
        composeRule.onNodeWithTag(tag).assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Required"))
        composeRule.onNodeWithText("Required").assertExists()
    }

    @Test
    fun maxLengthCutsAndCounts() {
        val texts = mutableListOf<String>()
        composeRule.setContent {
            var value by remember { mutableStateOf("abc") }
            InputField(InputFieldSpec("name", "Name", value, maxLength = 4), { a ->
                if (a is KitAction.TextChange) { texts += a.text; value = a.text }
            })
        }
        composeRule.onNodeWithText("3 / 4").assertExists()
        composeRule.onNodeWithTag(tag).performTextReplacement("abcxyz")
        assertEquals("abcx", texts.last())
        composeRule.onNodeWithText("4 / 4").assertExists()
    }

    @Test
    fun aPasswordIsHiddenUntilRevealed() {
        composeRule.setContent { InputField(InputFieldSpec("pw", "Password", "secret", InputKind.Password), {}) }
        composeRule.onNodeWithTag("$INPUT_FIELD/pw").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        composeRule.onNodeWithTag("$INPUT_FIELD/pw/$PART_REVEAL", useUnmergedTree = true).performClick()
        composeRule.onNodeWithTag("$INPUT_FIELD/pw").assertTextContains("secret")
        composeRule.onNodeWithText("Hide").assertExists()
    }

    @Test
    fun disabledTakesNoInput() {
        composeRule.setContent { InputField(InputFieldSpec("name", "Name", "x"), {}, state = KitState.Disabled) }
        composeRule.onNodeWithTag(tag).assertIsNotEnabled()
    }

    @Test
    fun typingFasterThanTheHostAnswersLosesNothing() {
        // The host takes each change a moment late, as a ViewModel's state does. A
        // field that trusted the stale value in between threw the typed text away and
        // put the caret back at the start ("01234" arrived as "12340" on iOS).
        val pending = mutableListOf<String>()
        var hostValue by mutableStateOf("")
        composeRule.setContent {
            InputField(InputFieldSpec("zip", "Postcode", hostValue), { if (it is KitAction.TextChange) pending += it.text })
        }
        val field = composeRule.onNodeWithTag("$INPUT_FIELD/zip")
        field.performTextInput("0")
        composeRule.waitForIdle() // recomposes with the host still at ""
        field.performTextInput("1")
        composeRule.waitForIdle()
        composeRule.runOnIdle { pending.forEach { hostValue = it } }
        composeRule.waitForIdle()
        assertEquals("01", hostValue)
        field.assertTextContains("01")
    }

    @Test
    fun aValueTheHostSetsItselfReplacesTheText() {
        var hostValue by mutableStateOf("old")
        composeRule.setContent {
            InputField(InputFieldSpec("street", "Street", hostValue), { if (it is KitAction.TextChange) hostValue = it.text })
        }
        composeRule.runOnIdle { hostValue = "Lindenweg" } // e.g. filled from the profile
        composeRule.onNodeWithTag("$INPUT_FIELD/street").assertTextContains("Lindenweg")
    }

    @Test
    fun aSearchFieldOffersClearOnlyWithTextAndReportsIt() {
        val actions = mutableListOf<KitAction>()
        var query by mutableStateOf("")
        composeRule.setContent {
            InputField(
                InputFieldSpec("q", "Search products", query, InputKind.Search, placeholder = "Search…", clearLabel = "Clear search"),
                { actions += it; if (it is KitAction.TextChange) query = it.text },
            )
        }
        // Named by its label even though no label is drawn.
        composeRule.onNodeWithTag("$INPUT_FIELD/q").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))
        composeRule.onNodeWithTag("$ICON_ACTION/q-clear").assertDoesNotExist()
        composeRule.onNodeWithTag("$INPUT_FIELD/q").performTextInput("Äpfel")
        composeRule.onNodeWithTag("$ICON_ACTION/q-clear").performClick()
        assertEquals(KitAction.Invoke("q", PART_CLEAR), actions.last())
    }

    @Test
    fun aLateEchoDoesNotUndoWhatWasTypedSince() {
        val pending = mutableListOf<String>()
        var hostValue by mutableStateOf("")
        composeRule.setContent {
            InputField(InputFieldSpec("zip", "Postcode", hostValue), { if (it is KitAction.TextChange) pending += it.text })
        }
        val field = composeRule.onNodeWithTag("$INPUT_FIELD/zip")
        field.performTextReplacement("0")
        field.performTextReplacement("01")
        field.performTextReplacement("012")
        composeRule.runOnIdle { hostValue = pending[1] } // the host skipped the first
        composeRule.waitForIdle()
        field.assertTextContains("012")
        composeRule.runOnIdle { hostValue = pending[2] }
        composeRule.waitForIdle()
        field.assertTextContains("012")
        composeRule.runOnIdle { hostValue = "01" } // answered by now: the host's own change
        composeRule.waitForIdle()
        field.assertTextContains("01")
    }
}
