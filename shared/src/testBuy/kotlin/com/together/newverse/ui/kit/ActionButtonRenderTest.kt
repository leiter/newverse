package com.together.newverse.ui.kit

import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.isDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ActionButtonRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everyVariantReportsAPress() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                ButtonVariant.entries.forEach { ActionButton(ActionButtonSpec(it.name, it.name, it), { a -> actions += a }) }
            }
        }
        ButtonVariant.entries.forEach { composeRule.onNodeWithTag("$ACTION_BUTTON/${it.name}").performClick() }
        assertEquals<List<KitAction>>(ButtonVariant.entries.map { KitAction.Invoke(it.name, PART_PRESS) }, actions)
    }

    @Test
    fun aDisabledButtonSaysWhy() {
        composeRule.setContent {
            ActionButton(ActionButtonSpec("add", "Add", disabledReason = "choose an amount first"), {}, state = KitState.Disabled)
        }
        composeRule.onNodeWithTag("$ACTION_BUTTON/add").assertIsNotEnabled()
            .assertContentDescriptionEquals("Add, choose an amount first")
    }

    @Test
    fun loadingTakesNoPressAndSaysSo() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ActionButton(ActionButtonSpec("save", "Save"), { actions += it }, state = KitState.Loading) }
        composeRule.onNodeWithTag("$ACTION_BUTTON/save").assertIsNotEnabled()
            .assertContentDescriptionEquals("Save, Loading")
            // Heard as it starts, without the user moving to the button.
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        assertEquals(emptyList<KitAction>(), actions)
    }

    @Test
    fun aDialogReportsTheAnswerByButtonId() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitDialog(
                KitDialogSpec(
                    "d", "Replace basket?", "Your draft is lost.",
                    confirm = ActionButtonSpec("replace", "Replace"),
                    others = listOf(ActionButtonSpec("cancel", "Cancel", ButtonVariant.Text)),
                ),
                { actions += it },
            )
        }
        composeRule.onNode(isDialog()).assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Replace").performClick()
        assertEquals(listOf<KitAction>(KitAction.Invoke("d", "cancel"), KitAction.Invoke("d", "replace")), actions)
    }

    @Test
    fun aSpokenLabelIsSaidOnceAndTheVisibleLabelGoesSilent() {
        composeRule.setContent {
            ActionButton(ActionButtonSpec("remove-apples", "Remove", ButtonVariant.Text, spokenLabel = "Remove apples"), {})
        }
        val node = composeRule.onNodeWithTag("$ACTION_BUTTON/remove-apples")
        node.assertContentDescriptionEquals("Remove apples")
        // VoiceOver would read the merged text after the description: "Remove apples, Remove".
        assertEquals(
            null,
            node.fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text),
        )
    }
}
