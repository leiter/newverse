package com.together.newverse.ui.state

import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.ui.kit.ProductHeroSpec

/**
 * The article as the ordering panel shows it (doc/plans/humus-branch.md, Phase 3:
 * projections are pure extensions that return a spec). Everything the panel needs
 * is resolved here, so the component never sees an [Article].
 *
 * @param price what it costs at the buyer's market, not [Article.price].
 * @param amountInBasket the basket's amount, or null when it is not in the basket.
 */
fun Article.toHeroSpec(
    price: ResolvedPrice,
    amount: Double,
    amountInBasket: Double?,
    favourite: Boolean,
): ProductHeroSpec = ProductHeroSpec(
    id = id,
    name = productName,
    imageUrl = imageUrl,
    badge = badge,
    unit = unit,
    unitPrice = price.gross,
    scarcity = scarcity,
    sellable = available,
    amount = amount,
    amountInBasket = amountInBasket,
    favourite = favourite,
)
