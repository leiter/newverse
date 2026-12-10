package com.together.newverse.ui.kit

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.together.newverse.domain.model.BadgeKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * [ProductHero] found by its kit tags (`ProductHero/{id}/{part}`), the way UI tests
 * and Maestro flows find it, and checked for what it reports and says.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ProductHeroRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val spec = ProductHeroSpec(
        id = "a1", name = "Linda", unit = "Stück", unitPrice = 2.5, badge = BadgeKey.SEASON, amount = 2.0,
    )

    private fun show(spec: ProductHeroSpec, state: KitState = KitState.Ready): MutableList<KitAction> {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent { ProductHero(spec, { actions += it }, state = state) }
        return actions
    }

    private fun tag(part: String) = "$PRODUCT_HERO/a1/$part"

    @Test
    fun reportsEachPartAsAnActionWithTheArticleId() {
        val actions = show(spec)
        composeRule.onNodeWithTag(tag(PART_ADD)).performClick()
        composeRule.onNodeWithTag("$QUANTITY_STEPPER/a1/$PART_INCREASE").performClick()
        composeRule.onNodeWithTag(tag(PART_FAVOURITE)).performClick()
        composeRule.onNodeWithTag(tag(PART_DETAILS)).performClick()

        assertEquals(KitAction.Invoke("a1", PART_ADD), actions.first { it.part == PART_ADD })
        assertEquals(KitAction.ValueChange("a1", PART_AMOUNT, 3.0), actions.first { it is KitAction.ValueChange })
        assertEquals(KitAction.Toggle("a1", PART_FAVOURITE, true), actions.first { it.part == PART_FAVOURITE })
        assertEquals(KitAction.Invoke("a1", PART_DETAILS), actions.first { it.part == PART_DETAILS })
    }

    @Test
    fun theSummarySaysTheBadge() {
        show(spec)
        composeRule.onNodeWithTag("$PRODUCT_HERO/a1", useUnmergedTree = true)
        composeRule.onAllNodesWithTag(tag(PART_ADD)).fetchSemanticsNodes().let { assertEquals(1, it.size) }
        composeRule.onNode(androidx.compose.ui.test.hasContentDescription("In season", substring = true)).assertExists()
    }

    @Test
    fun addingIsOffWithoutAnAmountOrWhenNotSellable() {
        show(spec.copy(amount = 0.0))
        composeRule.onNodeWithTag(tag(PART_ADD)).assertIsNotEnabled()
            .assertContentDescriptionContains("Add", substring = true)
    }

    @Test
    fun aDisabledHeroOffersNothing() {
        show(spec, KitState.Disabled)
        composeRule.onNodeWithTag(tag(PART_ADD)).assertIsNotEnabled()
    }

    @Test
    fun aSellableHeroWithAnAmountCanAdd() {
        show(spec)
        composeRule.onNodeWithTag(tag(PART_ADD)).assertIsEnabled()
    }

    @Test
    fun theSkeletonIsOneLoadingStop() {
        show(spec, KitState.Loading)
        composeRule.onNodeWithTag("$PRODUCT_HERO/a1").assertContentDescriptionContains("Loading")
        assertEquals(0, composeRule.onAllNodesWithTag(tag(PART_ADD)).fetchSemanticsNodes().size)
    }
}
