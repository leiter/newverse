package com.together.newverse.ui.screens.buy

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.ui.components.ProductImage
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import com.together.newverse.util.rememberKeyboardManager
import org.jetbrains.compose.resources.StringResource
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.product_scarcity_last_few
import newverse.shared.generated.resources.product_scarcity_limited
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * How far a button label may wrap before it is cut short.
 *
 * Three lines is what "Aus dem Warenkorb entfernen" needs at half the width of a
 * phone, so the labels that exist today all fit. The clamp is for the ones that do
 * not: a longer translation, or a larger font scale, would otherwise grow the pair of
 * buttons without limit and push the rest of the screen off the bottom.
 */
private const val BUTTON_LABEL_MAX_LINES = 3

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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(Res.string.products_detail_not_found),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    var quantityText by remember(quantity, article.id) {
        mutableStateOf(formatQuantityForDisplay(quantity, isWeightBased))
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
                    quantityText = quantityText,
                    onQuantityChange = { quantity = it },
                    onQuantityTextChange = { quantityText = it },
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
                modifier = Modifier.fillMaxWidth().height(280.dp)
            )
            ProductDetailsColumn(
                article = article,
                price = priceOf(article),
                isWeightBased = isWeightBased,
                isInBasket = isInBasket,
                originalQuantity = originalQuantity,
                quantity = quantity,
                quantityText = quantityText,
                onQuantityChange = { quantity = it },
                onQuantityTextChange = { quantityText = it },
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
                .padding(8.dp)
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
    quantityText: String,
    onQuantityChange: (Double) -> Unit,
    onQuantityTextChange: (String) -> Unit,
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
    val productSummary = buildString {
        append(article.productName)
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
                    "${formatQuantityForDisplay(quantity, isWeightBased)} ${article.unit}"
                )
            )
        }
    }
    val categoryLabel = stringResource(Res.string.products_detail_category)
    val quantityFieldLabel = if (isWeightBased) {
        formatString(stringResource(Res.string.cd_quantity_input_unit), article.unit)
    } else {
        stringResource(Res.string.cd_quantity_input)
    }
    val decreaseLabel = stringResource(Res.string.cd_decrease_quantity)
    val increaseLabel = stringResource(Res.string.cd_increase_quantity)
    val chooseAmountReason = stringResource(Res.string.a11y_reason_choose_amount)
    val noChangesReason = stringResource(Res.string.a11y_reason_no_changes)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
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

            Spacer(modifier = Modifier.height(8.dp))

            // Price
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Category
        if (article.category.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$categoryLabel: ${article.category}"
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$categoryLabel: ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = article.category,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Description / Detail Info
        if (article.detailInfo.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(Res.string.products_detail_description),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = article.detailInfo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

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

            Spacer(modifier = Modifier.height(8.dp))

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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuantitySelector(
                    quantity = quantity,
                    quantityText = quantityText,
                    unit = article.unit,
                    isWeightBased = isWeightBased,
                    fieldLabel = quantityFieldLabel,
                    decreaseLabel = decreaseLabel,
                    increaseLabel = increaseLabel,
                    onQuantityChange = onQuantityChange,
                    onQuantityTextChange = onQuantityTextChange,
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
                        .heightIn(min = 56.dp),
                )
            }

            // Taking something out of the basket stays a labelled button on a line of
            // its own: three controls in that row would crowd it, and a destructive
            // action is the last thing to shrink to an icon.
            if (isInBasket) {
                Spacer(modifier = Modifier.height(12.dp))
                RemoveFromBasketButton(
                    onClick = { onRemoveFromCart(article.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            QuantityHeading()

            Spacer(modifier = Modifier.height(8.dp))

            QuantitySelector(
                quantity = quantity,
                quantityText = quantityText,
                unit = article.unit,
                isWeightBased = isWeightBased,
                fieldLabel = quantityFieldLabel,
                decreaseLabel = decreaseLabel,
                increaseLabel = increaseLabel,
                onQuantityChange = onQuantityChange,
                onQuantityTextChange = onQuantityTextChange,
                modifier = Modifier.widthIn(max = QuantitySelectorMaxWidth),
            )

            Spacer(modifier = Modifier.height(24.dp))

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
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                        .heightIn(min = 56.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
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
 * The amount: `-`, an editable number with its unit, `+`.
 *
 * Behaves as the hero card's does, and for the same reasons:
 *
 * - **The whole container is the target.** The field is a few dozen dp wide inside a
 *   container several hundred wide, and for a weight-based article there are no
 *   `-`/`+` buttons to fill the rest, so most of it was dead space that had to be
 *   missed to hit the digits. A tap anywhere puts the caret in the field.
 * - **A tap on the container selects what is there**, so the first digit typed
 *   replaces the old amount rather than landing beside it. A tap on the digits
 *   themselves still only places the caret.
 * - **No Copy/Paste popup**: an amount is a number nobody pastes, and the popup
 *   covers the field it springs from and the button beside it.
 *
 * `pointerInput` rather than `clickable`, because `clickable` would add an
 * unlabelled semantics stop around a field that already has a label, and a ripple
 * across the whole container. Both consume the gesture, which is what the scaffold's
 * `clearFocusOnTap` needs to see to leave the new focus alone.
 */
@Composable
private fun QuantitySelector(
    quantity: Double,
    quantityText: String,
    unit: String,
    isWeightBased: Boolean,
    fieldLabel: String,
    decreaseLabel: String,
    increaseLabel: String,
    onQuantityChange: (Double) -> Unit,
    onQuantityTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardManager = rememberKeyboardManager()
    val focusRequester = remember { FocusRequester() }

    // The caller owns the text; this holds the caret with it. Rebuilt whenever the
    // text changes from outside -- `-`, `+`, another article -- with the caret at the
    // end, because typing goes through the same path and at offset 0 the second digit
    // typed would appear in front of the first.
    var field by remember(quantityText) {
        mutableStateOf(TextFieldValue(quantityText, TextRange(quantityText.length)))
    }

    // Held in a handle that survives recomposition: the `pointerInput` block below is
    // created once, and would otherwise keep writing into the `field` state of the
    // composition it was made in -- which is replaced on every amount change.
    val focusAndSelectAll by rememberUpdatedState({
        focusRequester.requestFocus()
        field = field.copy(selection = TextRange(0, field.text.length))
    })

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures { focusAndSelectAll() }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Explicit, so that when the caller stretches the selector to match
                // the button beside it the contents are centred in the new height
                // rather than left sitting at the top of it.
                .fillMaxHeight()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Minus button for piece-based products
            if (!isWeightBased) {
                IconButton(
                    onClick = {
                        val newQuantity = (quantity - 1.0).coerceAtLeast(0.0)
                        onQuantityChange(newQuantity)
                        onQuantityTextChange(formatQuantityForDisplay(newQuantity, false))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = decreaseLabel }
                ) {
                    Text(
                        "-",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoTextSelectionMenu {
                    BasicTextField(
                        value = field,
                        onValueChange = { newValue ->
                            var filtered = newValue.text.filter { it.isDigit() || it == ',' || it == '.' }
                            if (field.text == "0" && filtered.length == 2) {
                                val nonZeroDigit = filtered.firstOrNull { it.isDigit() && it != '0' }
                                if (nonZeroDigit != null && filtered.count { it == '0' } == 1) {
                                    filtered = nonZeroDigit.toString()
                                }
                            }
                            if (filtered.length > 1 && filtered.startsWith("0") && filtered.getOrNull(1)?.isDigit() == true) {
                                filtered = filtered.dropWhile { it == '0' }.ifEmpty { "0" }
                            }
                            if (filtered.count { it == ',' || it == '.' } <= 1) {
                                // Keep the caret the person's own edit put there when
                                // nothing was filtered out; when something was, the
                                // offsets no longer line up with the text.
                                field = if (filtered == newValue.text) {
                                    newValue
                                } else {
                                    TextFieldValue(filtered, TextRange(filtered.length))
                                }
                                onQuantityTextChange(filtered)
                                onQuantityChange(filtered.replace(",", ".").toDoubleOrNull() ?: 0.0)
                            }
                        },
                        textStyle = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isWeightBased) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { keyboardManager.hide() }
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .width(80.dp)
                            .focusRequester(focusRequester)
                            .semantics { contentDescription = fieldLabel }
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = unit,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }

            // Plus button for piece-based products
            if (!isWeightBased) {
                IconButton(
                    onClick = {
                        val newQuantity = quantity + 1.0
                        onQuantityChange(newQuantity)
                        onQuantityTextChange(formatQuantityForDisplay(newQuantity, false))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = increaseLabel }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

/**
 * "In den Warenkorb", or "Warenkorb aktualisieren" once the article is in it.
 *
 * One composable for both, so the two layouts -- stacked and side by side -- each
 * place the same button rather than keeping a copy of it.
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
    if (isInBasket) {
        val updateLabel = stringResource(Res.string.products_detail_update_cart)
        val canUpdate = quantity != originalQuantity && quantity > 0
        Button(
            onClick = { onAddToCart(article, quantity) },
            enabled = canUpdate,
            modifier = modifier.semantics {
                contentDescription = when {
                    canUpdate -> updateLabel
                    quantity <= 0 -> "$updateLabel, $chooseAmountReason"
                    else -> "$updateLabel, $noChangesReason"
                }
            },
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(updateLabel, maxLines = BUTTON_LABEL_MAX_LINES, overflow = TextOverflow.Ellipsis)
        }
    } else {
        val addLabel = stringResource(Res.string.products_detail_add_to_cart)
        Button(
            onClick = { onAddToCart(article, quantity) },
            enabled = quantity > 0,
            modifier = modifier.semantics {
                contentDescription =
                    if (quantity > 0) addLabel else "$addLabel, $chooseAmountReason"
            },
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = addLabel,
                style = MaterialTheme.typography.titleMedium,
                maxLines = BUTTON_LABEL_MAX_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** "Aus dem Warenkorb entfernen". */
@Composable
private fun RemoveFromBasketButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error
        )
    ) {
        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(Res.string.products_detail_remove_from_cart),
            maxLines = BUTTON_LABEL_MAX_LINES,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Format quantity for display in text field
 */
private fun formatQuantityForDisplay(quantity: Double, isWeightBased: Boolean): String {
    return if (isWeightBased) {
        // For weight-based, show with decimals using comma
        val formatted = quantity.toString()
        if (formatted.endsWith(".0")) {
            formatted.dropLast(2)
        } else {
            formatted.replace(".", ",")
        }
    } else {
        // For piece-based, show as whole number
        quantity.toInt().toString()
    }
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
