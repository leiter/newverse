package com.together.newverse.ui.screens.buy

import newverse.shared.generated.resources.a11y_hero_total
import com.together.newverse.ui.a11y.speakAs
import androidx.compose.foundation.lazy.items
import com.together.newverse.ui.state.BasketScreenState
import com.together.newverse.ui.state.BuyBasketScreenAction
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.theme.AppTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.together.newverse.domain.model.UnorderableItem
import com.together.newverse.domain.model.UnorderableReason
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.util.formatPrice
import kotlinx.datetime.number
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import com.together.newverse.util.formatString

// The basket's own rows: each item, the total, what can no longer be ordered, the empty state.



/**
 * Says once, above the list, that the basket cannot be ordered as it stands.
 *
 * The rows themselves name which articles; repeating the names here would be the
 * same list twice on a phone screen.
 */
@Composable
internal fun UnorderableNoticeCard(unorderable: List<UnorderableItem>) {
    // "Please remove" is wrong for a line the buyer can still have most of, so the
    // wording follows what is actually in the list. A mixed list gets the removal
    // wording, which is the stronger instruction of the two.
    val onlyOverCommitted = unorderable.isNotEmpty() &&
        unorderable.all { it.reason == UnorderableReason.OVER_COMMITTED }
    KitCard(KitCardSpec("basket-unorderable", tone = CardTone.Negative, raised = false), onAction = {}) {
        Text(
            text = stringResource(
                if (onlyOverCommitted) Res.string.basket_over_committed_title
                else Res.string.basket_unorderable_title
            ),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = stringResource(
                if (onlyOverCommitted) Res.string.basket_over_committed_body
                else Res.string.basket_unorderable_body
            ),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
internal fun BasketItemCard(
    productName: String,
    price: Double,
    unit: String,
    quantity: Double,
    canEdit: Boolean = true,
    /** The seller withdrew this article; the order cannot be placed while it is here. */
    isUnorderable: Boolean = false,
    /**
     * This row is over the amount the order already holds. Still an [isUnorderable]
     * row — it blocks the order — but the remedy is a smaller number, so the row keeps
     * its amount control and says "reduzieren" rather than "nicht mehr verfügbar".
     */
    isOverCommitted: Boolean = false,
    /**
     * The shop is nearly out of this article. A fact, not a warning about this
     * buyer's claim on it — there is none. Ignored while [isUnorderable], which is
     * the row's actionable state.
     */
    isNearlyGone: Boolean = false,
    onRemove: () -> Unit = {},
    /**
     * Opens this article's detail page, where the amount can be set properly, or null
     * when there is no page to open.
     *
     * The row shows the amount but cannot change it, so a buyer editing a placed order
     * could previously only remove a line and add it again. The detail page already has
     * the quantity field and already writes through to an existing basket item, so this
     * is a way in rather than a second editor.
     *
     * Null for a line that names no article — old orders carry those, and they cannot
     * be looked up in the catalogue. The button is also left off an [isUnorderable]
     * row: a withdrawn article is either gone from the catalogue, so the page would
     * say "not found", or still in it and unavailable, so the page would invite an
     * amount for something that cannot be ordered. Either way the only useful action
     * on that row is removing it.
     */
    onOpenDetail: (() -> Unit)? = null,
//    onQuantityChange: (Double) -> Unit = {}
) {
    // The whole line item reads as one node instead of four cryptic fragments
    // ("Tomaten", "2,50 €/kg", "× 3,00", "7,50 €").
    val showNearlyGone = isNearlyGone && !isUnorderable
    val itemDescription = listOfNotNull(
        productName,
        // First, so a screen reader says it before the price of something that
        // cannot be bought.
        stringResource(Res.string.basket_item_unavailable).takeIf { isUnorderable },
        stringResource(Res.string.product_scarcity_last_few).takeIf { showNearlyGone },
        productPriceLabel(price, unit),
        formatString(stringResource(Res.string.a11y_hero_amount), "${quantity.formatPrice()} $unit"),
        formatString(stringResource(Res.string.a11y_hero_total), (price * quantity).formatPrice())
    ).joinToString(", ")
    val removeLabel = formatString(stringResource(Res.string.a11y_remove_item), productName)
    // "Menge ändern" alone would be read once per row with nothing to tell the rows
    // apart, the same reason the remove button names the article.
    val editAmountLabel = formatString(stringResource(Res.string.a11y_edit_amount_item), productName)

    KitCard(
        KitCardSpec(
            "basket-item-$productName",
            tone = if (isUnorderable) CardTone.Negative else CardTone.Muted,
            raised = false
        ),
        onAction = {}
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isUnorderable) {
                Text(
                    text = stringResource(
                        if (isOverCommitted) Res.string.basket_item_reduce
                        else Res.string.basket_item_unavailable
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (showNearlyGone) {
                // The catalogue's own words, and no more: a countdown or an urgency
                // verb here would be pressure rather than information, and nothing
                // about the row has actually gone wrong.
                Text(
                    text = stringResource(Res.string.product_scarcity_last_few),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .speakAs(itemDescription),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = productName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${price.formatPrice()} €/$unit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "× ${quantity.formatPrice()}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "${(price * quantity).formatPrice()} €",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Both row actions hang on the same gate as before: nothing to change
            // while the order is past its deadline.
            if (canEdit) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    // Changing the amount before removing it: the destructive one
                    // stays last, where it was.
                    if (onOpenDetail != null && (!isUnorderable || isOverCommitted)) {
                        ActionButton(
                            ActionButtonSpec(
                                "edit-amount-$productName", stringResource(Res.string.basket_edit_amount), ButtonVariant.Text,
                                spokenLabel = editAmountLabel,
                            ),
                            { onOpenDetail() },
                        )
                    }
                    ActionButton(
                        ActionButtonSpec(
                            "remove-$productName", stringResource(Res.string.button_remove), ButtonVariant.Text,
                            spokenLabel = removeLabel,
                        ),
                        { onRemove() },
                    )
                }
            }
        }
    }
}

/**
 * "Your other device changed this basket, and the change is waiting."
 *
 * Shown only while an edit is open here, because that is the only time the change is
 * held back: an idle screen takes it silently, the way a basket shared between two
 * phones should behave. Stated rather than offered as a choice -- the buyer resolves
 * it by finishing or dropping the edit they are already in, which is a decision they
 * were going to make anyway.
 */
@Composable
internal fun RemoteBasketChangeNotice() {
    KitCard(KitCardSpec("basket-changed-elsewhere", tone = CardTone.Secondary, raised = false), onAction = {}) {
        Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)) {
            Icon(imageVector = Icons.Default.Info, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xs)) {
                Text(
                    text = stringResource(Res.string.basket_changed_elsewhere_title),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(Res.string.basket_changed_elsewhere_body),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/**
 * What just happened to the order (placed, updated, cancelled, copied) and what
 * went wrong, each said once as it appears.
 */
@Composable
internal fun BasketStatusMessages(state: BasketScreenState) {
    val message: String? = when {
        state.orderSuccess -> if (state.orderId != null) stringResource(Res.string.basket_order_updated) else stringResource(Res.string.basket_order_placed)
        state.cancelSuccess -> if (state.discardedDemoOrder) {
            stringResource(Res.string.basket_demo_order_discarded)
        } else {
            stringResource(Res.string.basket_order_cancelled)
        }
        state.reorderSuccess -> stringResource(Res.string.basket_order_copied)
        else -> null
    }
    if (message != null) {
        KitCard(KitCardSpec("basket-status", tone = CardTone.Highlight, raised = false), onAction = {}) {
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            if (state.reorderSuccess) {
                Text(
                    text = stringResource(Res.string.basket_review_order),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    state.orderError?.let { error ->
        if (!error.endsWith("Demo order not found")) {
            KitCard(KitCardSpec("basket-error", tone = CardTone.Negative, raised = false), onAction = {}) {
                Text(
                    text = "✗ $error",
                    style = MaterialTheme.typography.titleMedium,
                    // Announce the error, without the "✗" glyph
                    modifier = Modifier.semantics {
                        contentDescription = error
                        liveRegion = LiveRegionMode.Polite
                    }
                )
            }
        }
    }
}

@Composable
internal fun BasketEmptyCard(onNavigateToOrders: () -> Unit) {
    KitCard(KitCardSpec("basket-empty", tone = CardTone.Primary, raised = false), onAction = {}) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
        ) {
            // Empty-state title + explanation read as one heading
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics(mergeDescendants = true) { heading() }
            ) {
                Text(
                    text = stringResource(Res.string.basket_empty_title),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(Res.string.basket_empty_description),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            ActionButton(
                ActionButtonSpec("basket-orders", stringResource(Res.string.action_orders), ButtonVariant.Secondary),
                { onNavigateToOrders() }
            )
        }
    }
}

@Composable
internal fun BasketTotalCard(total: Double) {
    // "Gesamt 2,30 €", as the title bar says it; label_total ends in its own colon.
    val totalDescription = formatString(stringResource(Res.string.a11y_hero_total), total.formatPrice())
    KitCard(KitCardSpec("basket-total", tone = CardTone.Primary, raised = false), onAction = {}) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .speakAs(totalDescription) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.label_total),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "${total.formatPrice()} €",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** Places a new order; busy while it is being sent. */
@Composable
internal fun CheckoutButton(state: BasketScreenState, onAction: (BuyBasketScreenAction) -> Unit) {
    ActionButton(
        ActionButtonSpec(
            "checkout",
            if (state.isCheckingOut) stringResource(Res.string.basket_checkout_processing)
            else stringResource(Res.string.basket_checkout_proceed)
        ),
        { onAction(BuyBasketScreenAction.Checkout) },
        modifier = Modifier.fillMaxWidth(),
        state = when {
            state.isCheckingOut -> KitState.Loading
            state.items.isEmpty() -> KitState.Disabled
            else -> KitState.Ready
        }
    )
}
