package com.together.newverse.ui.kit

import com.together.newverse.ui.theme.AppTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import com.together.newverse.ui.components.isLargeText
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.together.newverse.ui.components.ArticleBadgeChip
import com.together.newverse.ui.components.labelRes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.ui.components.HeroProductCardSkeleton
import kotlinx.serialization.Serializable
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.ui.components.ProductImage
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import com.together.newverse.util.rememberKeyboardManager
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.product_scarcity_last_few
import newverse.shared.generated.resources.product_scarcity_limited
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource


/**
 * The ordering panel for one article (doc/plans/humus-branch.md, Phase 3): what the
 * buyer is about to order, how much, and what it costs. Plain data, projected from
 * an article by `Article.toHeroSpec`; prices are already the ones charged at the
 * buyer's market.
 */
@Serializable
data class ProductHeroSpec(
    /** The article's id; also the component id in tags and actions. */
    val id: String,
    val name: String,
    val imageUrl: String = "",
    val badge: BadgeKey? = null,
    val unit: String,
    /** What one [unit] costs, gross, at the buyer's market. */
    val unitPrice: Double,
    val scarcity: ArticleScarcity = ArticleScarcity.UNKNOWN,
    /** Can be ordered now; when not, the card says so and adding is off. */
    val sellable: Boolean = true,
    /** The amount entered. */
    val amount: Double = 0.0,
    /** What the basket holds of it, or null when it is not in the basket. */
    val amountInBasket: Double? = null,
    val favourite: Boolean = false,
) {
    val inBasket: Boolean get() = amountInBasket != null

    /** Entered by weight in a field; by the piece also with − and +. */
    val weightBased: Boolean get() = unit.lowercase() in WEIGHT_UNITS
}

private val WEIGHT_UNITS = setOf("kg", "g", "kilogramm", "gramm")

/** The component name in tags: `ProductHero/{articleId}[/part]`. */
const val PRODUCT_HERO = "ProductHero"
private const val COMPONENT = PRODUCT_HERO

/** The parts of a [ProductHero] that report actions; also the last segment of their tags. */
const val PART_ADD = "add"
const val PART_REMOVE = "remove"
const val PART_AMOUNT = "amount"
const val PART_INCREASE = "increase"
const val PART_DECREASE = "decrease"
const val PART_FAVOURITE = "favourite"
const val PART_DETAILS = "details"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductHero(
    spec: ProductHeroSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    if (state == KitState.Loading) {
        // One stop that says "loading", instead of a run of unlabelled shapes.
        val loading = stringResource(Res.string.a11y_kit_loading)
        HeroProductCardSkeleton(
            modifier.kitTag(COMPONENT, spec.id).clearAndSetSemantics { contentDescription = loading }
        )
        return
    }
    val id = spec.id
    val quantity = spec.amount
    val originalQuantity = spec.amountInBasket ?: 0.0
    val isInBasket = spec.inBasket
    val isFavourite = spec.favourite
    val onQuantityFocusChange: (Boolean) -> Unit = { onAction(KitAction.Focus(id, PART_AMOUNT, it)) }
    val onAddToCart: () -> Unit = { onAction(KitAction.Invoke(id, PART_ADD)) }
    val onRemoveFromBasket: () -> Unit = { onAction(KitAction.Invoke(id, PART_REMOVE)) }
    val onToggleFavourite: () -> Unit = { onAction(KitAction.Toggle(id, PART_FAVOURITE, !spec.favourite)) }
    val onNavigateToDetail: () -> Unit = { onAction(KitAction.Invoke(id, PART_DETAILS)) }
    // Whether this article can be ordered at all. The selection is kept on sale by
    // `loadMainScreenArticles`, so this should always be true — it is here because the
    // card must not be the thing that offers an order checkout would refuse, whatever
    // put the article in front of it. An unavailable hero says so and its add button
    // goes off, rather than filling a basket that fails at the till.
    val isSellable = spec.sellable && state == KitState.Ready

    // Helper function to check if unit is weight-based
    val isWeightBased = spec.weightBased

    // onFocusChanged does not necessarily fire when the field is removed rather
    // than blurred -- another product selected, the screen left -- and a flag left
    // standing would leave the top bar's basket sitting there with no keyboard.
    DisposableEffect(Unit) {
        onDispose { onQuantityFocusChange(false) }
    }

    // Check if quantity has changed from original
    val hasChanges = isInBasket && quantity != originalQuantity

    // Keyboard manager for dismissing keyboard on Done (platform-specific)
    val keyboardManager = rememberKeyboardManager()

    // Same handle for the image, so a changed callback is never left behind.
    val openDetail by rememberUpdatedState({
        // The gesture is consumed here, so the scaffold does not get to put the
        // keyboard away; without this the number pad would ride along onto the
        // detail screen.
        keyboardManager.hide()
        onNavigateToDetail()
    })

    // --- Accessibility labels ---------------------------------------------------
    // One spoken summary for the whole card: name, price per unit, and — once an
    // amount is chosen — the running total and the amount itself.
    val priceLabel = productPriceLabel(spec.unitPrice, spec.unit)
    val scarcityLabel = when {
        // "nicht mehr verfügbar" outranks any band: a withdrawn article is not
        // "running low", and the band would read as an invitation to hurry.
        !isSellable -> stringResource(Res.string.basket_item_unavailable)
        spec.scarcity == ArticleScarcity.LAST_FEW ->
            stringResource(Res.string.product_scarcity_last_few)
        spec.scarcity == ArticleScarcity.LIMITED ->
            stringResource(Res.string.product_scarcity_limited)
        // Nothing to say about an article nobody is running out of, or one the
        // seller has not gated on stock at all.
        else -> null
    }
    val badgeLabel = spec.badge?.let { stringResource(it.labelRes()) }
    val cardSummary = buildString {
        badgeLabel?.let { append(it); append(", ") }
        append(spec.name)
        append(", ")
        append(priceLabel)
        // Said early, before the price of something that may not be there.
        scarcityLabel?.let { append(", "); append(it) }
        if (quantity > 0.0) {
            val total = spec.unitPrice * quantity
            append(", ")
            append(formatString(stringResource(Res.string.a11y_hero_total), total.formatPrice()))
            append(", ")
            append(
                formatString(
                    stringResource(Res.string.a11y_hero_amount),
                    "${formatQuantity(quantity, isWeightBased)} ${spec.unit}"
                )
            )
        }
    }
    val favouriteLabel = stringResource(Res.string.cd_favourite_toggle)
    val favouriteState = stringResource(
        if (isFavourite) Res.string.a11y_state_favourite_on else Res.string.a11y_state_favourite_off
    )
    val openDetailsLabel = stringResource(Res.string.cd_open_product_details)
    val addLabel = stringResource(Res.string.button_add_to_basket)
    val applyLabel = stringResource(Res.string.button_apply_changes)
    val chooseAmountReason = stringResource(Res.string.a11y_reason_choose_amount)
    val noChangesReason = stringResource(Res.string.a11y_reason_no_changes)

    BoxWithConstraints(modifier = modifier.fillMaxWidth().kitTag(COMPONENT, id)) {
        val d = AppTheme.dimens
        // Responsive sizing based on screen width
        val isCompact = maxWidth < HERO_COMPACT_BELOW
        val imageSize = if (isCompact) HERO_IMAGE_COMPACT else HERO_IMAGE
        val contentPadding = if (isCompact) d.spacing.l else d.spacing.xl

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(d.radius.xl),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = d.elevation.high)
        ) {
            // Keep the card's inner focus order self-contained: summary, quantity
            // field, +, -, add/change, cancel, favourite, info.
            Box(modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
                // Background gradient (decorative)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HERO_IMAGE)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clearAndSetSemantics { }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(contentPadding)
                ) {
                    // Top section: Product Info (left) + Image (right)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left: Badge + Favorite, Name, Price
                        Column(modifier = Modifier.weight(1f)) {
                            // Wraps: at large text the badge alone can fill the line, and
                            // a Row would push the buttons out of the card.
                            FlowRow(
                                itemVerticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(d.spacing.s)
                            ) {
                                // Heard in the card summary, so silent here.
                                spec.badge?.let { badge ->
                                    ArticleBadgeChip(badge, Modifier.clearAndSetSemantics { })
                                }

                                IconButton(
                                    onClick = onToggleFavourite,
                                    modifier = Modifier
                                        .size(d.spacing.x3l)
                                        .kitTag(COMPONENT, id, PART_FAVOURITE)
                                        .semantics {
                                            traversalIndex = 6f
                                            stateDescription = favouriteState
                                        }
                                ) {
                                    Icon(
                                        imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = favouriteLabel,
                                        tint = if (isFavourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(d.spacing.xl)
                                    )
                                }

                                IconButton(
                                    onClick = onNavigateToDetail,
                                    modifier = Modifier
                                        .size(d.spacing.x3l)
                                        .kitTag(COMPONENT, id, PART_DETAILS)
                                        .semantics { traversalIndex = 7f }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = openDetailsLabel,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(d.spacing.xl)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(d.spacing.s))

                            // Name + price collapse into one focus stop that reads
                            // the whole card summary.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // Clear, not merge: iOS reads a merged node's children
                                    // after its description, so name and price twice.
                                    .clearAndSetSemantics {
                                        contentDescription = cardSummary
                                        traversalIndex = 0f
                                    }
                            ) {
                                Text(
                                    text = spec.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // The total is titleMedium (a 24.sp line) next to a
                                // bodyMedium unit price (20.sp), so the row grew by
                                // 4.sp the moment an amount was entered and nudged
                                // everything below it -- the amount field and the
                                // buttons -- down with it. Hold the taller line's
                                // height whether or not there is a total to show.
                                //
                                // Measured from the style rather than written as a dp
                                // constant, so it still matches at any font scale.
                                val priceRowHeight = with(LocalDensity.current) {
                                    MaterialTheme.typography.titleMedium.lineHeight.toDp()
                                }
                                Row(
                                    modifier = Modifier.heightIn(min = priceRowHeight),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(d.spacing.s)
                                ) {
                                    Text(
                                        text = "${spec.unitPrice.formatPrice()}€ / ${spec.unit}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (quantity > 0.0) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val totalPrice = spec.unitPrice * quantity
                                        Text(
                                            text = "${totalPrice.formatPrice()}€",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }

                                // Only when it is running out, and only as a band:
                                // nothing is reserved, so a number would be a
                                // promise the shop cannot keep. §4f
                                scarcityLabel?.let { label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(d.spacing.m))

                        // Right: Product image (decorative — the summary carries the meaning).
                        // Tapping it opens the detail screen, as a second way in
                        // besides the Info button: the image is the biggest thing on
                        // the card and it is what a buyer reaches for when they want
                        // to see more of the article.
                        //
                        // It stays out of the semantics tree -- `ProductImage` clears
                        // it, and `pointerInput` adds none. The Info button at
                        // traversalIndex 7 already names this action for a screen
                        // reader, and a second unlabelled stop would only be noise.
                        ProductImage(
                            url = spec.imageUrl,
                            modifier = Modifier
                                .size(imageSize)
                                .pointerInput(Unit) {
                                    detectTapGestures { openDetail() }
                                },
                            shape = RoundedCornerShape(d.radius.l),
                        )
                    }

                    Spacer(modifier = Modifier.height(d.spacing.m))

                    // Quantity and Add to Cart: side by side, or the stepper above the
                    // buttons once the text is large (side by side, the unit is cut off).
                    val stepper: @Composable (Modifier) -> Unit = { cell ->
                        // In the card's reading order after the summary: amount, +, −.
                        QuantityStepper(
                            spec = QuantityStepperSpec(
                                id = id,
                                amount = quantity,
                                unit = spec.unit,
                                weightBased = isWeightBased,
                                size = StepperSize.Compact,
                            ),
                            onAction = onAction,
                            state = state,
                            modifier = cell
                                // A floor, not a height: at large text the digits need more.
                                // Intrinsic, because the stepper's row fills the height it is given.
                                .height(IntrinsicSize.Min)
                                .heightIn(min = d.spacing.x4l + d.spacing.xs)
                                .semantics { traversalIndex = 1f },
                        )
                    }
                    val controls: @Composable RowScope.() -> Unit = {

                        // Add to Cart or Apply Changes Button
                        if (isInBasket) {
                            // Apply Changes Button (disabled if no changes)
                            Button(
                                onClick = onAddToCart,
                                enabled = hasChanges && isSellable,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                ),
                                shape = RoundedCornerShape(d.radius.m),
                                modifier = Modifier
                                    .heightIn(min = d.spacing.x4l + d.spacing.xs)
                                    .kitTag(COMPONENT, id, PART_ADD)
                                    .semantics {
                                        traversalIndex = 4f
                                        contentDescription =
                                            if (hasChanges) applyLabel else "$applyLabel, $noChangesReason"
                                    }
                            ) {
                                Icon(
                                    if (hasChanges) Icons.Default.Check else Icons.Default.ShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(d.spacing.xl)
                                )
                                Spacer(modifier = Modifier.width(d.spacing.s))
                                Text(
                                    applyLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    // The button's description already says it (and why it is off).
                                    modifier = Modifier.clearAndSetSemantics { }
                                )
                            }
                        } else {
                            // Add to Cart Button (for items not in basket)
                            Button(
                                onClick = onAddToCart,
                                enabled = quantity > 0.0 && isSellable,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(d.radius.m),
                                modifier = Modifier
                                    .heightIn(min = d.spacing.x4l + d.spacing.xs)
                                    .kitTag(COMPONENT, id, PART_ADD)
                                    .semantics {
                                        traversalIndex = 4f
                                        contentDescription =
                                            if (quantity > 0.0) addLabel else "$addLabel, $chooseAmountReason"
                                    }
                            ) {
                                Icon(
                                    Icons.Default.ShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(d.spacing.xl)
                                )
                                Spacer(modifier = Modifier.width(d.spacing.s))
                                Text(
                                    addLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    // The button's description already says it (and why it is off).
                                    modifier = Modifier.clearAndSetSemantics { }
                                )
                            }
                        }
                        // Cancel button (X) - only show when item is in basket
                        if (isInBasket) {
                            IconButton(
                                onClick = {
                                    // Reset to original quantity
                                    onRemoveFromBasket()
                                },
                                modifier = Modifier
                                    .size(d.spacing.x4l + d.spacing.xs)
                                    .kitTag(COMPONENT, id, PART_REMOVE)
                                    .semantics { traversalIndex = 5f }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(Res.string.cd_cancel_changes),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                                        }
                    if (isLargeText()) {
                        Column(verticalArrangement = Arrangement.spacedBy(d.spacing.s)) {
                            stepper(Modifier.fillMaxWidth())
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(d.spacing.s),
                                verticalAlignment = Alignment.CenterVertically,
                                content = controls
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(d.spacing.s),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stepper(Modifier.weight(1f))
                            controls()
                        }
                    }
                } // End of main Column
            }
        }
    }
}

// The hero's own layout, not theme tokens: below this width it shrinks its image.
private val HERO_COMPACT_BELOW = Dp(400f)
private val HERO_IMAGE = Dp(100f)
private val HERO_IMAGE_COMPACT = Dp(80f)
