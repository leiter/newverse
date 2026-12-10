package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class KitCardRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aPlainCardIsNotAButton() {
        composeRule.setContent { KitCard(KitCardSpec("plain"), {}) { Text("Body") } }
        composeRule.onNodeWithTag("$KIT_CARD/plain").assertHasNoClickAction()
        composeRule.onNodeWithText("Body").assertExists()
    }

    @Test
    fun aClickableCardReportsOpenAndReadsAsOneStop() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitCard(KitCardSpec("o1", clickLabel = "Open order", description = "Order 1, today"), { actions += it }) { Text("Body") }
        }
        composeRule.onNodeWithTag("$KIT_CARD/o1").assertHasClickAction()
            .assertContentDescriptionEquals("Order 1, today")
            .performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("o1", PART_OPEN)), actions)
    }

    @Test
    fun aDescribedCardIsOneStopEvenWithoutAClick() {
        // The tag must survive too: a caller's clearAndSetSemantics on the card's
        // modifier used to take it with it.
        composeRule.setContent {
            KitCard(KitCardSpec("total", description = "Total: 7,50 €"), {}) { Text("7,50 €") }
        }
        composeRule.onNodeWithTag("$KIT_CARD/total").assertHasNoClickAction()
            .assertContentDescriptionEquals("Total: 7,50 €")
        composeRule.onNodeWithText("7,50 €").assertDoesNotExist()
    }

    @Test
    fun aDisabledCardTakesNoClick() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitCard(KitCardSpec("o1", clickLabel = "Open"), { actions += it }, state = KitState.Disabled) { Text("Body") }
        }
        composeRule.onNodeWithTag("$KIT_CARD/o1").performClick()
        assertEquals(emptyList<KitAction>(), actions)
    }

    @Test
    fun aFoldedCardHidesItsBodyAndSaysSo() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitCard(KitCardSpec("m", fold = CardFold("Markets", expanded = false, count = 3)), { actions += it }) { Text("Body") }
        }
        composeRule.onNodeWithText("Body").assertDoesNotExist()
        composeRule.onNodeWithText("Markets (3)")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithTag("$KIT_CARD/m/$PART_FOLD")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "collapsed"))
            .performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Toggle("m", PART_FOLD, true)), actions)
    }

    @Test
    fun theHeaderActionIsItsOwnTarget() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitCard(
                KitCardSpec("m", fold = CardFold("Markets", expanded = true), headerAction = CardHeaderAction("Add market", IconRef("add"))),
                { actions += it },
            ) { Text("Body") }
        }
        composeRule.onNodeWithText("Body").assertExists()
        composeRule.onNodeWithTag("$KIT_CARD/m/$PART_HEADER_ACTION")
            .assertContentDescriptionEquals("Add market")
            .performClick()
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("m", PART_HEADER_ACTION)), actions)
    }

    @Test
    fun loadingReplacesTheBodyAndSaysSoOnce() {
        composeRule.setContent { KitCard(KitCardSpec("l"), {}, state = KitState.Loading) { Text("Body") } }
        composeRule.onNodeWithText("Body").assertDoesNotExist()
        composeRule.onAllNodesWithContentDescription("Loading").assertCountEquals(1)
    }

    @Test
    fun anOptionCardIsARadioButtonThatSaysWhetherItIsChosen() {
        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                KitCard(KitCardSpec("a", clickLabel = "Choose", selected = true), {}) { Text("A") }
                KitCard(KitCardSpec("b", clickLabel = "Choose", selected = false), {}) { Text("B") }
            }
        }
        composeRule.onNodeWithTag("$KIT_CARD/a")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        composeRule.onNodeWithTag("$KIT_CARD/b")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
    }

    @Test
    fun aOneStopCardOffersItsInnerButtonsAsActions() {
        val actions = mutableListOf<KitAction>()
        composeRule.setContent {
            KitCard(
                KitCardSpec("o", clickLabel = "open", description = "Order 12", actions = listOf(CardAction("reuse", "Order again"))),
                { actions += it },
            ) { ActionButton(ActionButtonSpec("reuse-btn", "Order again"), {}) }
        }
        val card = composeRule.onNodeWithTag("$KIT_CARD/o").fetchSemanticsNode()
        val offered = card.config[SemanticsActions.CustomActions]
        assertEquals(listOf("Order again"), offered.map { it.label })
        // The silent content's own button is not a second stop.
        composeRule.onNodeWithTag("$ACTION_BUTTON/reuse-btn").assertDoesNotExist()
        composeRule.runOnIdle { offered.single().action() }
        assertEquals<List<KitAction>>(listOf(KitAction.Invoke("o", "reuse")), actions)
    }
}
