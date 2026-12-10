package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.together.newverse.ui.state.ErrorState
import com.together.newverse.ui.state.ErrorType
import com.together.newverse.ui.state.toStateViewSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class StateViewRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anOfflineErrorSaysSoInWordsAndOffersRetry() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            StateView(ErrorState("Client is offline (fake fault on articles)", type = ErrorType.NETWORK).toStateViewSpec("catalogue"), { actions += it })
        }
        composeRule.onNodeWithText("No connection").assertExists()
        composeRule.onNodeWithText("Client is offline", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("$STATE_VIEW/catalogue/$PART_RETRY").performClick()
        assertEquals(listOf<KitAction>(KitAction.Invoke("catalogue", PART_RETRY)), actions)
    }

    @Test
    fun anErrorThatCannotBeRetriedHasNoButton() {
        composeRule.setContent {
            StateView(ErrorState("x", type = ErrorType.AUTHORIZATION, retryable = false).toStateViewSpec("c"), {})
        }
        composeRule.onNodeWithText("No access").assertExists()
        assertEquals(0, composeRule.onAllNodesWithTag("$STATE_VIEW/c/$PART_RETRY").fetchSemanticsNodes().size)
    }

    @Test
    fun emptyIsAnnouncedPolitely() {
        composeRule.setContent { StateView(StateViewSpec("s", StateKind.Empty, "Nothing found"), {}) }
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Polite)
                .and(androidx.compose.ui.test.hasText("Nothing found"))
        ).assertExists()
    }

    @Test
    fun loadingIsOneStopNamedByItsTitle() {
        composeRule.setContent { StateView(StateViewSpec("l", StateKind.Loading, "Loading products"), {}) }
        composeRule.onNodeWithText("Loading products").assertExists()
        assertEquals(1, composeRule.onAllNodes(androidx.compose.ui.test.hasText("Loading products", substring = true)).fetchSemanticsNodes().size)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class SectionHeaderRenderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun isOneHeadingWithItsSubtitleAndAnUnknownIconIsSkipped() {
        composeRule.setContent {
            SectionHeader(SectionHeaderSpec("s", "Fresh", subtitle = "Today", icon = IconRef("nope")))
        }
        composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
                .and(androidx.compose.ui.test.hasText("Fresh")).and(androidx.compose.ui.test.hasText("Today"))
        ).assertExists()
    }
}
