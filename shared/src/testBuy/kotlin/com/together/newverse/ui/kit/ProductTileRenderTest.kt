package com.together.newverse.ui.kit

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ProductTileRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val spec = ProductTileSpec(
        "a1", "Tomaten", "", 2.5, "kg", note = "Only a few left", organic = true, detailsLabel = "Open details",
    )

    @Test
    fun theTileIsOneStopAndTheDetailsAnother() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ProductTile(spec, { actions += it }) }
        composeRule.onNodeWithTag("$PRODUCT_TILE/a1")
            .assertHasClickAction()
            .assertContentDescriptionContains("Tomaten, ", substring = true)
            .assertContentDescriptionContains("Only a few left", substring = true)
            .performClick()
        // The texts inside are silent; the summary says them.
        composeRule.onNodeWithText("Tomaten").assertDoesNotExist()
        composeRule.onNodeWithTag("$ICON_ACTION/a1-$PART_DETAILS").assertTouchHeightIsEqualTo(48.dp).performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("a1", PART_OPEN), KitAction.Invoke("a1", PART_DETAILS)), actions)
    }

    @Test
    fun loadingSaysSoOnce() {
        composeRule.setContent { ProductTile(spec, {}, state = KitState.Loading) }
        composeRule.onNodeWithTag("$PRODUCT_TILE/a1").assertContentDescriptionContains("Loading", substring = true, ignoreCase = true)
        composeRule.onNodeWithTag("$ICON_ACTION/a1-$PART_DETAILS").assertDoesNotExist()
    }
}
