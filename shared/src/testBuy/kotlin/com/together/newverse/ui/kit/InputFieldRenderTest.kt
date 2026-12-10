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
}
