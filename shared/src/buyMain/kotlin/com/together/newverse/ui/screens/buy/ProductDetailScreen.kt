package com.together.newverse.ui.screens.buy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.PillTone
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.StateViewSpec
import com.together.newverse.ui.kit.StatusPill
import com.together.newverse.ui.kit.StatusPillSpec
import com.together.newverse.ui.components.ArticleBadgeChip
import com.together.newverse.ui.components.labelRes
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.QuantityStepper
import com.together.newverse.ui.kit.QuantityStepperSpec
import com.together.newverse.ui.kit.formatQuantity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.ui.components.ProductImage
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import org.jetbrains.compose.resources.StringResource
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.product_scarcity_last_few
import newverse.shared.generated.resources.product_scarcity_limited
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProductDetailScreen(
    article: Article?,
    /**
     * What an article costs at the market in context — `MainScreenState::priceOf`.
     * A lambda rather than a resolved price because [article] may not be there yet.
     */
    priceOf: (Article) -> ResolvedPrice,
    basketItems: List<OrderedProduct>,
    favouriteArticles: List<String>,
    onAddToCart: (Article, Double) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    if (article == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            StateView(StateViewSpec("product", StateKind.Empty, stringResource(Res.string.products_detail_not_found)), {})
        }
        return
    }

    // Check if this product is in the basket
    val basketItem = basketItems.find { it.id == article.id || it.productId == article.id }
    val isInBasket = basketItem != null
    val originalQuantity = basketItem?.amountCount ?: 0.0
    val isFavourite = favouriteArticles.contains(article.id)

    // Helper function to check if unit is weight-based
    val isWeightBased = article.unit.lowercase() in listOf("kg", "g", "kilogramm", "gramm")

    // Local state for quantity
    var quantity by remember(article.id, originalQuantity) {
        mutableStateOf(if (isInBasket) originalQuantity else 1.0)
    }

    // On Expanded windows (tablet landscape) show image and details side by side
    val isExpanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded

    // The amount sits beside the basket button on anything wider than a phone --
    // tablet portrait as well as landscape, keyed off the width class and never off
    // orientation, the same breakpoint the home screen splits its header at. A tablet
    // turned on its side does not change the shape of this block. Only Compact stacks
    // them: at 360 dp a German basket label beside a selector leaves neither usable.
    val amountBesideAction = LocalWindowWidthClass.current != WindowWidthClass.Compact

    if (isExpanded) {
        Row(modifier = Modifier.fillMaxSize()) {
            ProductImageSection(
                article = article,
                isFavourite = isFavourite,
                onToggleFavourite = onToggleFavourite,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
            ) {
                ProductDetailsColumn(
                    article = article,
                    price = priceOf(article),
                    isWeightBased = isWeightBased,
                    isInBasket = isInBasket,
                    originalQuantity = originalQuantity,
                    quantity = quantity,
                    onQuantityChange = { quantity = it },
                    onAddToCart = onAddToCart,
                    onRemoveFromCart = onRemoveFromCart,
                    amountBesideAction = amountBesideAction,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            ProductImageSection(
                article = article,
                isFavourite = isFavourite,
                onToggleFavourite = onToggleFavourite,
                modifier = Modifier.fillMaxWidth().height(AppTheme.dimens.spacing.x5l * 6 - AppTheme.dimens.spacing.s)
            )
            ProductDetailsColumn(
                article = article,
                price = priceOf(article),
                isWeightBased = isWeightBased,
                isInBasket = isInBasket,
                originalQuantity = originalQuantity,
                quantity = quantity,
                onQuantityChange = { quantity = it },
                onAddToCart = onAddToCart,
                onRemoveFromCart = onRemoveFromCart,
                amountBesideAction = amountBesideAction,
            )
        }
    }
}

/**
 * Large product image with a favourite-toggle overlay.
 * Caller controls sizing via [modifier] (full width on phones, half the row on tablets).
 */
@Composable
private fun ProductImageSection(
    article: Article,
    isFavourite: Boolean,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favouriteState = stringResource(
        if (isFavourite) Res.string.a11y_state_favourite_on else Res.string.a11y_state_favourite_off
    )

    Box(modifier = modifier) {
        // Decorative — the product name sits right below the image.
        ProductImage(
            url = article.imageUrl,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
        )

        // Favourite button overlay (top-right of image) — stable label, on/off via state
        IconButton(
            onClick = { onToggleFavourite(article.id) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(AppTheme.dimens.spacing.s)
                .background(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(50)
                )
                .semantics { stateDescription = favouriteState }
        ) {
            Icon(
                imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(Res.string.cd_favourite_toggle),
                tint = if (isFavourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Product name, price, category, description, quantity selector and action buttons.
 */
@Composable
private fun ProductDetailsColumn(
    article: Article,
    /** The market's price, not `article.price` — see [ProductDetailScreen]. */
    price: ResolvedPrice,
    isWeightBased: Boolean,
    isInBasket: Boolean,
    originalQuantity: Double,
    quantity: Double,
    onQuantityChange: (Double) -> Unit,
    onAddToCart: (Article, Double) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    /**
     * Whether the window is wide enough to put the amount and the basket button in
     * one row. Passed rather than read from the composition local, so the two
     * layouts can each be rendered on their own.
     */
    amountBesideAction: Boolean = false,
    modifier: Modifier = Modifier,
) {

    // --- Accessibility labels -------------------------------------------------
    // One spoken summary for the header: name, price per unit, and — once an
    // amount is chosen — the running total and the amount itself.
    val badgeText = article.badge?.let { stringResource(it.labelRes()) }
    val productSummary = buildString {
        append(article.productName)
        badgeText?.let { append(", "); append(it) }
        append(", ")
        append(productPriceLabel(price.gross, article.unit))
        if (quantity > 0) {
            append(", ")
            append(
                formatString(
                    stringResource(Res.string.a11y_hero_total),
                    (price.gross * quantity).formatPrice()
                )
            )
            append(", ")
            append(
                formatString(
                    stringResource(Res.string.a11y_hero_amount),
                    "${formatQuantity(quantity, isWeightBased)} ${article.unit}"
                )
            )
        }
    }
    val categoryLabel = stringResource(Res.string.products_detail_category)
    val chooseAmountReason = stringResource(Res.string.a11y_reason_choose_amount)
    val noChangesReason = stringResource(Res.string.a11y_reason_no_changes)

    val d = AppTheme.dimens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(d.spacing.l)
    ) {
        // Name + price collapse into one focus stop reading the whole summary.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = productSummary }
        ) {
            Text(
                text = article.productName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            article.badge?.let { ArticleBadgeChip(it, modifier = Modifier.padding(top = d.spacing.xs)) }

            Spacer(modifier = Modifier.height(d.spacing.s))

            // Price
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(d.spacing.s)
            ) {
                Text(
                    text = "${price.gross.formatPrice()}€ / ${article.unit}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (quantity > 0) {
                    Text(
                        text = "=",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(price.gross * quantity).formatPrice()}€",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // How much is left, where the buyer decides how much to order — and only
        // ever as a band. It describes the shop, not this buyer's chances: nothing
        // is reserved, so a number would be a promise. §4f
        article.scarcity.labelRes()?.let { label ->
            StatusPill(
                StatusPillSpec("scarcity-${article.id}", stringResource(label), PillTone.Urgent),
                modifier = Modifier.padding(top = d.spacing.s)
            )
        }

        Spacer(modifier = Modifier.height(d.spacing.l))

        // Category
        if (article.category.isNotEmpty()) {
            StatusPill(StatusPillSpec("category-${article.id}", "$categoryLabel: ${article.category}", PillTone.Secondary))
        }

        // Description / Detail Info
        if (article.detailInfo.isNotEmpty()) {
            Spacer(modifier = Modifier.height(d.spacing.l))

            Text(
                text = stringResource(Res.string.products_detail_description),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(d.spacing.s))

            Text(
                text = article.detailInfo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(d.spacing.xxl))

        // Amount and the basket action.
        //
        // On an Expanded window they sit in one row. The pane is about 565 dp there,
        // and a selector stretched across all of it put the `-` and the `+` 469 dp
        // apart with the number marooned between them. Side by side also keeps the
        // button on the same line as the field, so the number pad can no longer push
        // "In den Warenkorb" below the fold at the moment an amount has been typed.
        //
        // Phones keep the stack -- a German basket label beside a selector would
        // leave neither enough room -- but the selector is capped there too instead
        // of running to both edges.
        if (amountBesideAction) {
            QuantityHeading()

            Spacer(modifier = Modifier.height(d.spacing.s))

            // The selector and the button stand the same height, whatever their
            // contents do.
            //
            // Left to themselves they do not: the selector is as tall as a 48.dp
            // icon button plus its 8.dp padding, 64.dp, and the button asks for a
            // minimum of 56.dp -- so the input sat lower than the thing beside it.
            // Pinning both to one number would only move the problem to the first
            // German label that wraps or the first buyer with large text. Instead the
            // row takes the taller of the two minimums and `fillMaxHeight` gives it
            // to both, the same way the update/remove pair below is matched.
            //
            // This is also why the heading sits above the row rather than inside a
            // column beside the button: the row has to hold the selector and the
            // button themselves to be able to measure one against the other.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(d.spacing.m),
            ) {
                QuantityStepper(
                    spec = QuantityStepperSpec(article.id, quantity, article.unit, isWeightBased),
                    onAction = { if (it is KitAction.ValueChange) onQuantityChange(it.value) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )

                AddOrUpdateBasketButton(
                    article = article,
                    quantity = quantity,
                    originalQuantity = originalQuantity,
                    isInBasket = isInBasket,
                    onAddToCart = onAddToCart,
                    chooseAmountReason = chooseAmountReason,
                    noChangesReason = noChangesReason,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = d.spacing.x5l + d.spacing.s),
                )
            }

            // Taking something out of the basket stays a labelled button on a line of
            // its own: three controls in that row would crowd it, and a destructive
            // action is the last thing to shrink to an icon.
            if (isInBasket) {
                Spacer(modifier = Modifier.height(d.spacing.m))
                RemoveFromBasketButton(
                    articleId = article.id,
                    onClick = { onRemoveFromCart(article.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            QuantityHeading()

            Spacer(modifier = Modifier.height(d.spacing.s))

            QuantityStepper(
                spec = QuantityStepperSpec(article.id, quantity, article.unit, isWeightBased),
                onAction = { if (it is KitAction.ValueChange) onQuantityChange(it.value) },
                modifier = Modifier.widthIn(max = QuantitySelectorMaxWidth),
            )

            Spacer(modifier = Modifier.height(d.spacing.xxl))

            if (isInBasket) {
                // Both buttons stand the same height, whatever their labels do.
                //
                // Each sized itself to its own text before, so "Warenkorb
                // aktualisieren" wrapped to two lines and "Aus dem Warenkorb
                // entfernen" to three, and the pair sat at different heights beside
                // each other. IntrinsicSize.Min asks the row for the tallest label's
                // height and fillMaxHeight gives it to both, so the longer label sets
                // the height and the shorter one matches -- rather than a fixed height
                // that German would eventually outgrow.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(d.spacing.m)
                ) {
                    AddOrUpdateBasketButton(
                        article = article,
                        quantity = quantity,
                        originalQuantity = originalQuantity,
                        isInBasket = true,
                        onAddToCart = onAddToCart,
                        chooseAmountReason = chooseAmountReason,
                        noChangesReason = noChangesReason,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    RemoveFromBasketButton(
                        articleId = article.id,
                        onClick = { onRemoveFromCart(article.id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                AddOrUpdateBasketButton(
                    article = article,
                    quantity = quantity,
                    originalQuantity = originalQuantity,
                    isInBasket = false,
                    onAddToCart = onAddToCart,
                    chooseAmountReason = chooseAmountReason,
                    noChangesReason = noChangesReason,
                    modifier = Modifier
                        .fillMaxWidth()
                        // A minimum, not a fixed height: at 56.dp a label that
                        // wrapped would be cut off rather than wrapped.
                        .heightIn(min = d.spacing.x5l + d.spacing.s),
                )
            }
        }

        Spacer(modifier = Modifier.height(d.spacing.l))
    }
}

/**
 * How wide the amount selector is allowed to get where it stands on its own.
 *
 * A selector that fills the width puts the `-` and the `+` at opposite edges with
 * the number stranded in the middle, so the hand crosses the whole pane between
 * typing an amount and adjusting it. Capped, the three sit together.
 */
private val QuantitySelectorMaxWidth = 280.dp

/** The "Menge" label above the amount selector. */
@Composable
private fun QuantityHeading() {
    Text(
        text = stringResource(Res.string.products_detail_quantity),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() }
    )
}

/**
 * "In den Warenkorb", or "Warenkorb aktualisieren" once the article is in it. One
 * composable for both, so the stacked and the side-by-side layout place the same
 * button. Disabled, it says why: no amount chosen, or nothing changed.
 */
@Composable
private fun AddOrUpdateBasketButton(
    article: Article,
    quantity: Double,
    originalQuantity: Double,
    isInBasket: Boolean,
    onAddToCart: (Article, Double) -> Unit,
    chooseAmountReason: String,
    noChangesReason: String,
    modifier: Modifier = Modifier,
) {
    val enabled = if (isInBasket) quantity != originalQuantity && quantity > 0 else quantity > 0
    ActionButton(
        ActionButtonSpec(
            id = "basket-${article.id}",
            label = stringResource(if (isInBasket) Res.string.products_detail_update_cart else Res.string.products_detail_add_to_cart),
            icon = IconRef("cart"),
            disabledReason = if (quantity <= 0) chooseAmountReason else noChangesReason,
        ),
        onAction = { onAddToCart(article, quantity) },
        modifier = modifier,
        state = if (enabled) KitState.Ready else KitState.Disabled,
    )
}

/** "Aus dem Warenkorb entfernen". */
@Composable
private fun RemoveFromBasketButton(
    articleId: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ActionButton(
        ActionButtonSpec(
            id = "remove-$articleId",
            label = stringResource(Res.string.products_detail_remove_from_cart),
            variant = ButtonVariant.NegativeSecondary,
            icon = IconRef("delete"),
        ),
        onAction = { onClick() },
        modifier = modifier,
    )
}

/**
 * What to say about [ArticleScarcity], or null to say nothing.
 *
 * `PLENTIFUL` and `UNKNOWN` both say nothing: an article nobody is running out of
 * does not need a line about it, and neither does one the seller has not gated.
 */
private fun ArticleScarcity.labelRes(): StringResource? = when (this) {
    ArticleScarcity.LAST_FEW -> Res.string.product_scarcity_last_few
    ArticleScarcity.LIMITED -> Res.string.product_scarcity_limited
    ArticleScarcity.PLENTIFUL, ArticleScarcity.UNKNOWN -> null
}
