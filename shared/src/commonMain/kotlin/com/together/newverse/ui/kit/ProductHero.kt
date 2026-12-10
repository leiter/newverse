package com.together.newverse.ui.kit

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
    val onQuantityChange: (Double) -> Unit = { onAction(KitAction.ValueChange(id, PART_AMOUNT, it)) }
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

    // Local state for text field. A [TextFieldValue] rather than a bare String
    // because the caret matters here: the amount container can be tapped to get into
    // the field (see below) and that selects what is already there, so the first
    // digit typed replaces the old amount instead of landing beside it.
    //
    // The key includes `quantity`, so the field is rebuilt whenever the amount
    // changes from outside -- the +/- buttons, another product, the basket. Typing
    // goes through the same path, so the caret is put at the end on every rebuild:
    // without that it would fall back to offset 0 and the second digit typed would
    // appear in front of the first.
    var quantityField by remember(quantity, spec.id) {
        val text = formatQuantity(quantity, isWeightBased)
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }

    // Lets the whole amount container hand focus to the field. See the tap handler.
    val quantityFocusRequester = remember { FocusRequester() }

    // What a tap on the amount container does, held in a handle that survives
    // recomposition. The `pointerInput` block below is created once and would
    // otherwise capture the `quantityField` state of that one composition -- and that
    // state is rebuilt on every amount change, so from the first `+` onwards the tap
    // would be writing a selection into a state nothing reads any more.
    val focusAndSelectAmount by rememberUpdatedState({
        quantityFocusRequester.requestFocus()
        // A tap on the container means "I want to enter an amount", so the old one is
        // selected and typing replaces it. A tap on the digits themselves never
        // reaches here and still just places the caret.
        quantityField = quantityField.copy(
            selection = TextRange(0, quantityField.text.length)
        )
    })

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
    val quantityFieldLabel = if (isWeightBased) {
        formatString(stringResource(Res.string.cd_quantity_input_unit), spec.unit)
    } else {
        stringResource(Res.string.cd_quantity_input)
    }
    val increaseLabel = stringResource(Res.string.cd_increase_quantity)
    val decreaseLabel = stringResource(Res.string.cd_decrease_quantity)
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
        // Responsive sizing based on screen width
        val isCompact = maxWidth < 400.dp
        val imageSize = if (isCompact) 80.dp else 100.dp
        val contentPadding = if (isCompact) 16.dp else 20.dp

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            // Keep the card's inner focus order self-contained: summary, quantity
            // field, +, -, add/change, cancel, favourite, info.
            Box(modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
                // Background gradient (decorative)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Heard in the card summary, so silent here.
                                spec.badge?.let { badge ->
                                    ArticleBadgeChip(badge, Modifier.clearAndSetSemantics { })
                                }

                                IconButton(
                                    onClick = onToggleFavourite,
                                    modifier = Modifier
                                        .size(32.dp)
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
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onNavigateToDetail,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .kitTag(COMPONENT, id, PART_DETAILS)
                                        .semantics { traversalIndex = 7f }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = openDetailsLabel,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Name + price collapse into one focus stop that reads
                            // the whole card summary.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                        Spacer(modifier = Modifier.width(12.dp))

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
                            shape = RoundedCornerShape(16.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quantity and Add to Cart
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quantity Selector
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp) // Fixed height to prevent vertical shifts
                                // The field itself is 48-56 dp wide inside a container
                                // that is the width of half the card, and for a
                                // weight-based article there are no +/- buttons, so
                                // nearly all of that was dead space that had to be
                                // missed to hit the digits. The whole container now
                                // puts the caret in the field.
                                //
                                // `pointerInput` and not `clickable`, because
                                // `clickable` would add a semantics node: an unlabelled
                                // extra stop for a screen reader wrapped around the
                                // field that already has a label, and a ripple across
                                // the whole container, which is not what a text field
                                // does. Both of these consume the gesture, which is what
                                // the scaffold's `clearFocusOnTap` needs to see -- it
                                // leaves focus alone for anything a child claimed.
                                //
                                // `detectTapGestures` waits for an unconsumed down, so
                                // the +/- buttons and the field keep their own taps.
                                .pointerInput(Unit) {
                                    detectTapGestures { focusAndSelectAmount() }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Show +/- buttons only for piece-based products, but reserve space
                                Box(
                                    modifier = Modifier.size(
                                        if (!isWeightBased) 36.dp else 16.dp
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!isWeightBased) {
                                        IconButton(
                                            onClick = {
                                                val newQuantity = (quantity - 1.0).coerceAtLeast(0.0)
                                                onQuantityChange(newQuantity)
                                            },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .kitTag(COMPONENT, id, PART_DECREASE)
                                                .semantics {
                                                    traversalIndex = 3f
                                                    contentDescription = decreaseLabel
                                                }
                                        ) {
                                            Text("-", style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                }

                                // Editable TextField for quantity with unit display
                                Row(
                                    modifier = Modifier
                                        .weight(1f),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val textFieldWidth = if (isCompact) 48.dp else 56.dp
                                    // The field is wrapped so that a long press
                                    // raises no Copy/Paste/Select-all popup: it covers
                                    // the amount and the buttons next to it, and an
                                    // amount is a number nobody pastes.
                                    NoTextSelectionMenu {
                                        Box(
                                            modifier = Modifier.width(textFieldWidth),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BasicTextField(
                                                value = quantityField,
                                                onValueChange = { newValue ->
                                                    // Allow only valid input (numbers, comma, dot)
                                                    var filtered = newValue.text.filter { it.isDigit() || it == ',' || it == '.' }

                                                    // If current text is "0" and user types a non-zero digit, replace the 0
                                                    // Handles both "50" (cursor at start) and "05" (cursor at end)
                                                    if (quantityField.text == "0" && filtered.length == 2) {
                                                        val nonZeroDigit = filtered.firstOrNull { it.isDigit() && it != '0' }
                                                        if (nonZeroDigit != null && filtered.count { it == '0' } == 1) {
                                                            filtered = nonZeroDigit.toString()
                                                        }
                                                    }

                                                    // Remove leading zeros except for decimal numbers like "0.5" or "0,5"
                                                    if (filtered.length > 1 && filtered.startsWith("0") && filtered.getOrNull(1)?.isDigit() == true) {
                                                        filtered = filtered.dropWhile { it == '0' }.ifEmpty { "0" }
                                                    }

                                                    if (filtered.count { it == ',' || it == '.' } <= 1) {
                                                        // Keep the caret where the person's own edit put
                                                        // it when nothing was filtered out; when
                                                        // something was, the offsets no longer line up
                                                        // with the text, so it goes to the end.
                                                        quantityField = if (filtered == newValue.text) {
                                                            newValue
                                                        } else {
                                                            TextFieldValue(filtered, TextRange(filtered.length))
                                                        }
                                                        onQuantityChange(filtered.replace(",", ".").toDoubleOrNull() ?: 0.0)
                                                    }
                                                },
                                                textStyle = LocalTextStyle.current.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontSize = MaterialTheme.typography.titleMedium.fontSize,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                ),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = if (isWeightBased) KeyboardType.Decimal else KeyboardType.Number,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        keyboardManager.hide()
                                                    }
                                                ),
                                                singleLine = true,
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp)
                                                    .focusRequester(quantityFocusRequester)
                                                    .kitTag(COMPONENT, id, PART_AMOUNT)
                                                    .onFocusChanged { onQuantityFocusChange(it.isFocused) }
                                                    .semantics {
                                                        contentDescription = quantityFieldLabel
                                                        traversalIndex = 1f
                                                    }
                                            )
                                        }
                                    }

                                    // Unit label - only show for weight-based products
                                    if (isWeightBased) {
                                        Spacer(modifier = Modifier.width(4.dp))

                                        Text(
                                            text = spec.unit,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.clearAndSetSemantics { }
                                        )
                                    }
                                }

                                // Show +/- buttons only for piece-based products, but reserve space
                                Box(
                                    modifier = Modifier.size(
                                        if (!isWeightBased) 36.dp else 16.dp
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!isWeightBased) {
                                        IconButton(
                                            onClick = {
                                                onQuantityChange(quantity + 1.0)
                                            },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .kitTag(COMPONENT, id, PART_INCREASE)
                                                .semantics {
                                                    traversalIndex = 2f
                                                    contentDescription = increaseLabel
                                                }
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }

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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(44.dp)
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
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    applyLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(44.dp)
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
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    addLabel,
                                    style = MaterialTheme.typography.labelLarge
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
                                    .size(44.dp)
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
                } // End of main Column
            }
        }
    }
}
