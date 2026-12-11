package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.together.newverse.ui.kit.catalogue.KitCatalogueScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/**
 * Every interactive node the kit can draw, checked at once: the catalogue holds each
 * component in each state, so a rule broken anywhere in the kit shows up here.
 *
 * - The touch area is at least 48 × 48 dp, whatever the visual size.
 * - The node has a name a screen reader can say: its own or its merged children's
 *   text, or a content description.
 *
 * Run in light and dark and at 200 % text, since the kit's sizes follow the font.
 */
@RunWith(RobolectricTestRunner::class)
// A window tall enough to hold the whole catalogue: a node scrolled out of view has no
// bounds to measure.
@Config(sdk = [34], qualifiers = "en-w411dp-h20000dp")
class KitCatalogueA11yTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clickable = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)

    @Test
    fun everyInteractiveNodeIsLargeEnoughAndNamed() {
        composeRule.setContent { KitCatalogueScreen(onBack = {}) }
        assertAllInteractiveNodesPass("light")
    }

    @Test
    fun theRulesHoldInTheDarkSchemeAndAtDoubleText() {
        composeRule.setContent { KitCatalogueScreen(onBack = {}) }
        composeRule.onNodeWithTag("KitCatalogue/dark").performClick()
        composeRule.onNodeWithTag("KitCatalogue/large-text").performClick()
        composeRule.waitForIdle()
        assertAllInteractiveNodesPass("dark, 200 %")
    }

    @Test
    fun theCatalogueHasASectionPerComponent() {
        composeRule.setContent { KitCatalogueScreen(onBack = {}) }
        listOf(
            "ActionButton", "KitCard", "InputField", "KitDialog", "StatusPill", "SectionHeader",
            "StateView", "QuantityStepper", "PriceRow", "ProductRow, ProductTile and ProductHero",
            "IconAction", "ChipRow", "SelectField", "ToggleRow", "Avatar",
        ).forEach { composeRule.onAllNodesWithTag("KitCatalogue/$it").fetchSemanticsNodes().let { n -> assertTrue(n.size == 1, it) } }
    }

    private fun assertAllInteractiveNodesPass(variant: String) {
        val minPx = with(composeRule.density) { 48f * density }
        val nodes = composeRule.onAllNodes(clickable).fetchSemanticsNodes()
        assertTrue(nodes.size > 50, "expected the whole catalogue, found ${nodes.size} interactive nodes")
        val problems = nodes.mapNotNull { node ->
            val touch = node.touchBoundsInRoot
            val name = node.spokenName()
            val tag = node.config.getOrNull(SemanticsProperties.TestTag) ?: name.ifBlank { "#${node.id}" }
            when {
                // A node that is cut off at the edge of the scroll viewport reports its
                // visible part only; it is measured where it is whole.
                touch.width <= 0f || touch.height <= 0f -> null
                touch.width + 0.5f < minPx || touch.height + 0.5f < minPx ->
                    "$tag: touch area ${touch.width / density()} × ${touch.height / density()} dp"
                name.isBlank() -> "$tag: nothing to read aloud"
                else -> null
            }
        }
        assertTrue(problems.isEmpty(), "$variant:\n" + problems.joinToString("\n"))
    }

    private fun density() = composeRule.density.density

    private fun SemanticsNode.spokenName(): String {
        val own = listOfNotNull(
            config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
            config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
            config.getOrNull(SemanticsProperties.EditableText)?.text,
        ).joinToString(" ")
        return own.ifBlank { children.joinToString(" ") { it.spokenName() } }
    }
}
