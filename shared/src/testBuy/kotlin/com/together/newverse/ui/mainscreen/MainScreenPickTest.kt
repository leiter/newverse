package com.together.newverse.ui.mainscreen

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.ui.kit.PRODUCT_TILE
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyMainScreenAction
import com.together.newverse.ui.state.MainScreenState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Where a tap on a product card goes, with the hero card and without it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp")
class MainScreenPickTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val article = Article(id = "a1", productName = "Tomaten", available = true, unit = "kg", price = 2.5)
    private val selected = mutableListOf<BuyAction>()
    private val opened = mutableListOf<String>()

    private fun tapCard(showHero: Boolean) {
        val home = ScreenSpec(
            showHero = showHero,
            sections = listOf(FeedSection(id = "catalogue", kind = "CATALOGUE")),
        )
        composeRule.setContent {
            MainScreenModern(
                state = MainScreenState(isLoading = false, articles = listOf(article), homeSpec = home),
                onAction = { selected += it },
                onNavigateToProductDetail = { opened += it },
            )
        }
        composeRule.onNode(hasScrollToNodeAction() and hasTestTag("$PRODUCT_TILE/a1").not())
            .performScrollToNode(hasTestTag("$PRODUCT_TILE/a1"))
        composeRule.onNodeWithTag("$PRODUCT_TILE/a1").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun withTheHeroACardIsLoadedIntoIt() {
        tapCard(showHero = true)
        assertEquals<List<BuyAction>>(listOf(BuyMainScreenAction.SelectArticle(article)), selected)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun withoutTheHeroACardOpensItsPage() {
        tapCard(showHero = false)
        assertEquals(listOf("a1"), opened)
        assertEquals(emptyList(), selected)
    }
}
