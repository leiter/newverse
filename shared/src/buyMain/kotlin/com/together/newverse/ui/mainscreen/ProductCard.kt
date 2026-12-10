package com.together.newverse.ui.mainscreen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.ui.kit.PART_DETAILS
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.ProductTile
import com.together.newverse.ui.kit.ProductTileSpec
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.cd_open_product_details
import newverse.shared.generated.resources.product_scarcity_last_few
import newverse.shared.generated.resources.product_scarcity_limited
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ModernProductCard(
    product: Article,
    /**
     * What this article costs at the market in context — `MainScreenState.priceOf`.
     * Not `product.price`, which is the seller's base price and quoted a different
     * number from the one the basket charged.
     */
    price: ResolvedPrice,
    modifier: Modifier = Modifier,
    /** Tapping the card itself, which promotes the article into the hero card. */
    onClick: () -> Unit,
    /** The info button in the corner, which opens the full detail screen. */
    onNavigateToDetail: () -> Unit,
) {
    // Browsing is where `LIMITED` earns its keep, so both bands show here — unlike
    // the basket, which only ever says "nearly gone".
    val scarcityLabel = when (product.scarcity) {
        ArticleScarcity.LAST_FEW -> stringResource(Res.string.product_scarcity_last_few)
        ArticleScarcity.LIMITED -> stringResource(Res.string.product_scarcity_limited)
        ArticleScarcity.PLENTIFUL, ArticleScarcity.UNKNOWN -> null
    }
    ProductTile(
        ProductTileSpec(
            id = product.id,
            name = product.productName,
            imageUrl = product.imageUrl,
            unitPrice = price.gross,
            unit = product.unit,
            badge = product.badge,
            note = scarcityLabel,
            organic = product.productName.contains("Bio", ignoreCase = true),
            detailsLabel = stringResource(Res.string.cd_open_product_details),
        ),
        onAction = { action ->
            when (action.part) {
                PART_OPEN -> onClick()
                PART_DETAILS -> onNavigateToDetail()
            }
        },
        modifier = modifier,
    )
}
