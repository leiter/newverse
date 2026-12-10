package com.together.newverse.ui.a11y

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class SpeakAsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aTappableSummarySaysOnlyItsDescriptionAndKeepsItsClick() {
        var clicks = 0
        composeRule.setContent {
            Column(
                Modifier.testTag("row")
                    .clickable(onClickLabel = "Open", role = Role.Button) { clicks++ }
                    .speakAs("Apples, 2 euros per kilo")
            ) {
                Text("Apples")
                Text("2 €/kg")
            }
        }
        val config = composeRule.onNodeWithTag("row").fetchSemanticsNode().config
        assertEquals(listOf("Apples, 2 euros per kilo"), config.getOrNull(SemanticsProperties.ContentDescription))
        // No child text to be read after the description (VoiceOver would).
        assertNull(config.getOrNull(SemanticsProperties.Text))
        assertNotNull(config.getOrNull(SemanticsActions.OnClick))
        assertEquals(Role.Button, config.getOrNull(SemanticsProperties.Role))
        composeRule.onNodeWithTag("row").performClick()
        assertTrue(clicks == 1)
        // The children are gone from the tree, not just merged away.
        assertEquals(0, composeRule.onNodeWithTag("row").fetchSemanticsNode().children.size)
    }
}
