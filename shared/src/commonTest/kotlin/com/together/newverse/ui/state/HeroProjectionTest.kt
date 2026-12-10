package com.together.newverse.ui.state

import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.ui.kit.ProductHeroSpec
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HeroProjectionTest {

    private val article = Article(
        id = "a1", productName = "Linda", unit = "kg", price = 2.40, available = true,
        imageUrl = "https://x/l.jpg", badge = BadgeKey.SEASON, scarcity = ArticleScarcity.LIMITED,
    )

    @Test
    fun takesThePriceAtTheMarketNotTheBasePrice() {
        val spec = article.toHeroSpec(ResolvedPrice(gross = 2.59, base = 2.40), amount = 3.0, amountInBasket = null, favourite = false)
        assertEquals(2.59, spec.unitPrice)
        assertEquals(BadgeKey.SEASON, spec.badge)
        assertEquals(ArticleScarcity.LIMITED, spec.scarcity)
        assertTrue(spec.weightBased)
        assertFalse(spec.inBasket)
    }

    @Test
    fun theScreenStateProjectsTheSelectionWithItsBasketLine() {
        val state = MainScreenState(
            articles = listOf(article),
            selectedArticle = article,
            selectedQuantity = 5.0,
            basketItems = listOf(OrderedProduct(productId = "a1", amountCount = 3.0)),
            favouriteArticles = listOf("a1"),
        )
        val spec = state.heroSpec!!
        assertEquals(5.0, spec.amount)
        assertEquals(3.0, spec.amountInBasket)
        assertTrue(spec.favourite)
        assertNull(state.copy(selectedArticle = null).heroSpec)
    }

    @Test
    fun theSpecIsPlainDataThatSurvivesJson() {
        val spec = article.toHeroSpec(ResolvedPrice(gross = 2.59, base = 2.40), 1.0, 1.0, true)
        assertEquals(spec, Json.decodeFromString(ProductHeroSpec.serializer(), Json.encodeToString(ProductHeroSpec.serializer(), spec)))
    }
}

class KitIconsTest {
    @Test
    fun everyKeyResolvesAndAnUnknownOneIsNothing() {
        com.together.newverse.ui.kit.KitIcons.keys.forEach {
            kotlin.test.assertNotNull(com.together.newverse.ui.kit.KitIcons.resolve(com.together.newverse.ui.kit.IconRef(it)))
        }
        assertNull(com.together.newverse.ui.kit.KitIcons.resolve(com.together.newverse.ui.kit.IconRef("from-the-future")))
        assertNull(com.together.newverse.ui.kit.KitIcons.resolve(null))
    }
}
