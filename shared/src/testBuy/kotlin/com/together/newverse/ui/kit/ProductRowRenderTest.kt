package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.together.newverse.domain.model.BadgeKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ProductRowRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val spec = ProductRowSpec("a1", "Tomatoes", "", 2.5, "kg", BadgeKey.REGIONAL)

    @Test
    fun aRowIsOneStopWithNameBadgeAndPrice() {
        composeRule.setContent { ProductRow(spec, {}) }
        composeRule.onNodeWithTag("$PRODUCT_ROW/a1").assertContentDescriptionEquals("Tomatoes, Regional & fresh, 2,50 € per kg")
    }

    @Test
    fun tapOpensAndHoldIsItsOwnPart() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ProductRow(spec, { actions += it }) }
        composeRule.onNodeWithTag("$PRODUCT_ROW/a1").performClick()
        composeRule.onNodeWithTag("$PRODUCT_ROW/a1").performTouchInput { longClick() }
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("a1", PART_OPEN), KitAction.Invoke("a1", PART_HOLD)), actions)
    }

    @Test
    fun selectionModeSaysWhetherPicked() {
        composeRule.setContent { ProductRow(spec.copy(selected = true), {}) }
        composeRule.onNodeWithTag("$PRODUCT_ROW/a1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
    }

    @Test
    fun loadingSaysSoOnce() {
        composeRule.setContent { ProductRow(spec, {}, state = KitState.Loading) }
        composeRule.onAllNodesWithContentDescription("Loading").assertCountEquals(1)
    }

    @Test
    fun aPriceRowListsEachAdjustmentAndDrawsNothingWithout() {
        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                PriceRow(PriceRowSpec("p1", "Base", 2.0, listOf(PriceLineSpec("Stall fee", 0.25)), 2.25))
                PriceRow(PriceRowSpec("p2", "Base", 2.0, emptyList(), 2.0))
            }
        }
        composeRule.onNodeWithText("+0,25 €", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("2,25 €", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("$PRICE_ROW/p2").assertDoesNotExist()
    }
}
