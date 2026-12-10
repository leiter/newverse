package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.CardAction
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import newverse.shared.generated.resources.order_pickup_on
import newverse.shared.generated.resources.order_product_count
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.ui.kit.CardFold
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.PillSize
import com.together.newverse.ui.kit.PillTone
import com.together.newverse.ui.kit.StatusPill
import com.together.newverse.ui.kit.StatusPillSpec
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.util.formatString
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_open_order_details
import newverse.shared.generated.resources.a11y_state_collapsed
import newverse.shared.generated.resources.a11y_state_expanded
import newverse.shared.generated.resources.a11y_toggle_order
import newverse.shared.generated.resources.fulfilment_address_missing
import newverse.shared.generated.resources.fulfilment_delivery
import newverse.shared.generated.resources.order_delivery_name_stated
import newverse.shared.generated.resources.order_delivery_time_stated
import newverse.shared.generated.resources.order_pickup_name_stated
import newverse.shared.generated.resources.order_pickup_time_stated
import newverse.shared.generated.resources.order_status_cancelled
import newverse.shared.generated.resources.orders_cancelled_group
import newverse.shared.generated.resources.orders_cancelled_group_hint
import org.jetbrains.compose.resources.stringResource

/**
 * The cancelled-but-not-yet-past orders, as one folded card that counts them and
 * opens into a list. Each line still reaches its order detail: a seller ringing a
 * customer back about a cancellation needs the order, not just the fact of it.
 */
@Composable
internal fun CancelledOrdersCard(
    orders: List<Order>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOrderClick: (String) -> Unit
) {
    val d = AppTheme.dimens
    val openLabel = stringResource(Res.string.a11y_open_order_details)
    KitCard(
        KitCardSpec(
            id = "cancelled",
            tone = CardTone.Muted,
            fold = CardFold(formatString(stringResource(Res.string.orders_cancelled_group), orders.size), expanded),
        ),
        onAction = { if (it is KitAction.Toggle) onToggleExpand() },
    ) {
        Text(
            text = stringResource(Res.string.orders_cancelled_group_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider()
        orders.forEach { order ->
            val pickup = pickupLine(order)
            val line = "${order.buyerProfile.displayName}, $pickup"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOrderClick(order.id) }
                    .clearAndSetSemantics {
                        contentDescription = line
                        onClick(label = openLabel, action = null)
                    }
                    .padding(vertical = d.spacing.m),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.buyerProfile.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = pickup,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Seller order card. Collapsed it is an overview — who, how many items, delivery or
 * not, and when — so a day's orders can be counted down a screen instead of scrolled
 * through. Expanded it adds what is only needed with the box in hand: who is
 * collecting, the buyer's message and the product rows. Tapping the card still opens
 * the order; the chevron is what unfolds it.
 */
@Composable
internal fun SellerOrderCard(
    order: Order,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit = {}
) {
    val d = AppTheme.dimens
    val isCancelled = order.status == OrderStatus.CANCELLED
    // An order is open for the seller while its pickup is still ahead.
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    val isOpen = order.pickUpDate > now && !isCancelled

    val cancelledLabel = stringResource(Res.string.order_status_cancelled)
    val productCountLabel = pluralStringResource(Res.plurals.order_product_count, order.articles.size, order.articles.size)
    val pickup = pickupLine(order)
    val openLabel = stringResource(Res.string.a11y_open_order_details)
    val toggleLabel = stringResource(Res.string.a11y_toggle_order)
    val stateLabel = stringResource(if (expanded) Res.string.a11y_state_expanded else Res.string.a11y_state_collapsed)
    val deliveryLabel = stringResource(Res.string.fulfilment_delivery)
    val addressMissingLabel = stringResource(Res.string.fulfilment_address_missing)
    val pickupTimeLine = order.statedPickupTime?.let { time ->
        formatString(
            stringResource(if (order.isDelivery) Res.string.order_delivery_time_stated else Res.string.order_pickup_time_stated),
            time
        )
    }
    // Who is coming for it, when that is not the buyer whose name titles the card.
    // The seller handing over a box needs this before the name on their list is the
    // one thing that does not match the person in front of them.
    val collectorLine = order.statedPickupName?.let { name ->
        formatString(
            stringResource(if (order.isDelivery) Res.string.order_delivery_name_stated else Res.string.order_pickup_name_stated),
            name
        )
    }
    // One stop per card, read in a deliberate order. The card reads whole to a
    // screen reader whether or not it is unfolded: folding saves room on screen,
    // and a screen reader has no room to save.
    val cardDescription = buildString {
        append(order.buyerProfile.displayName)
        if (isCancelled) { append(", "); append(cancelledLabel) }
        if (order.isDelivery) {
            append(", "); append(deliveryLabel)
            append(", "); append(order.deliveryAddress.oneLine().ifBlank { addressMissingLabel })
        }
        append(", "); append(productCountLabel)
        collectorLine?.let { append(", "); append(it) }
        order.statedPickupPhone?.let { append(", "); append(it) }
        append(", "); append(pickup)
        pickupTimeLine?.let { append(", "); append(it) }
        if (order.message.isNotEmpty()) { append(", "); append(order.message) }
        order.articles.forEach { product -> append(", "); append(product.getFormattedAmount()); append(" "); append(product.productName) }
    }

    KitCard(
        KitCardSpec(
            id = order.id,
            tone = when {
                isCancelled -> CardTone.Negative
                isOpen -> CardTone.Primary
                else -> CardTone.Surface
            },
            clickLabel = openLabel,
            description = cardDescription,
            // The fold button below sits in the card's silent content.
            actions = listOf(CardAction("expand", toggleLabel)),
        ),
        onAction = {
            when (it.part) {
                PART_OPEN -> onClick()
                "expand" -> onToggleExpand()
            }
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = order.buyerProfile.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = productCountLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = d.spacing.s)
            )
            // For touch. A screen reader reaches it as the card's "expand" action:
            // the card is one stop and its content is silent.
            IconAction(
                IconActionSpec(
                    "order-expand-${order.id}",
                    IconRef(if (expanded) "expand-less" else "expand-more"),
                    toggleLabel,
                    spokenState = stateLabel,
                ),
                { onToggleExpand() },
            )
        }

        // A delivery has to be told apart at a glance: the seller is sorting a day's
        // orders into what stays on the stall and what goes on the van.
        if (order.isDelivery) {
            Row(
                modifier = Modifier.padding(top = d.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(d.spacing.s)
            ) {
                StatusPill(StatusPillSpec("delivery-${order.id}", deliveryLabel, PillTone.Highlight, PillSize.Small))
                Text(
                    text = order.deliveryAddress.oneLine().ifBlank { addressMissingLabel },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (order.isDeliveryWithoutAddress) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = pickupLine(order),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = d.spacing.s)
        )
        // When the buyer said they would come, or would like it brought round. A
        // day's orders sorted by hour is what a delivery round is planned from, so
        // it stays in the folded overview.
        pickupTimeLine?.let { line ->
            Text(text = line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // A cancelled card still on the list -- its pickup day already gone -- says so
        // folded. Neutral, not Urgent: the card is already on the error container, and
        // a pill of the same colour would vanish into it.
        if (isCancelled) {
            StatusPill(
                StatusPillSpec("cancelled-${order.id}", cancelledLabel, PillTone.Neutral, PillSize.Small),
                modifier = Modifier.padding(top = d.spacing.xs)
            )
        }

        if (expanded) {
            // Emphasised rather than greyed: this line contradicts the name at the top
            // of the card, and it is read while handing a box over.
            collectorLine?.let { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = d.spacing.xs)
                )
            }
            if (order.message.isNotEmpty()) {
                Text(
                    text = order.message,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = d.spacing.s)
                )
            }
            if (order.articles.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(top = d.spacing.s),
                    verticalArrangement = Arrangement.spacedBy(d.spacing.s)
                ) {
                    order.articles.forEach { OrderedProductLine(it) }
                }
            }
        }
    }
}

@Composable
private fun OrderedProductLine(product: OrderedProduct) {
    val d = AppTheme.dimens
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = d.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(d.spacing.l),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = product.getFormattedAmount(), style = MaterialTheme.typography.bodyLarge)
        Text(text = product.productName, style = MaterialTheme.typography.titleMedium)
    }
}

/** "Abholung 05.11.2023 um 17:00 Uhr" / "Pickup 05.11.2023 at 17:00". */
@Composable
internal fun pickupLine(order: Order): String {
    val (date, time) = order.pickupDateAndTime()
    return stringResource(Res.string.order_pickup_on, date, time)
}
