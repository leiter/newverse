package com.together.newverse.ui.screens.buy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.awaitsConfirmation
import com.together.newverse.ui.components.PriceBreakdown
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyProfileAction
import com.together.newverse.ui.state.OrderHistoryScreenState
import com.together.newverse.util.OrderDateUtils
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * One of the buyer's own orders, read.
 *
 * What a tap on a history row has always said it would do (`a11y_open_order_details`)
 * and until now did not: the row loaded the order into the basket instead, which is an
 * edit or a reorder depending on the pickup date. That is now a button — here as well as
 * on the row — and the row shows the order.
 *
 * Read-only apart from that one action. Cancelling an order still lives on the basket
 * screen; a demo order's confirm/discard pair stays on the history row, where it is
 * tested.
 *
 * No Scaffold of its own: the top bar and its back arrow come from `AppScaffold`.
 */
@Composable
fun OrderDetailScreen(
    orderId: String,
    orderHistoryState: OrderHistoryScreenState,
    /** The order the buyer asked to edit over a non-empty basket, or null. */
    draftOverwriteOrder: Order?,
    /** Known-and-granted approval; a demo order only counts as confirmable once true. */
    isApproved: Boolean,
    onAction: (BuyAction) -> Unit,
    onNavigateBack: () -> Unit
) {
    // The history is the only source for this screen, and after process death it is
    // empty — a cold restore onto this route would otherwise read as "order not found".
    LaunchedEffect(Unit) {
        if (orderHistoryState.items.isEmpty()) {
            onAction(BuyProfileAction.LoadOrderHistory)
        }
    }

    if (draftOverwriteOrder != null) {
        DetailDraftOverwriteDialog(
            onConfirm = { onAction(BuyProfileAction.ConfirmDraftOverwrite) },
            onDismiss = { onAction(BuyProfileAction.DismissDraftOverwrite) }
        )
    }

    val order = orderHistoryState.items.find { it.id == orderId }

    when {
        order != null -> OrderDetailContent(
            order = order,
            awaitsConfirmation = order.awaitsConfirmation(isApproved),
            onReuse = { onAction(BuyProfileAction.ReuseHistoryOrder(order)) }
        )

        orderHistoryState.isLoading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = stringResource(Res.string.order_history_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        else -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(Res.string.order_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                Button(onClick = onNavigateBack) {
                    Text(stringResource(Res.string.back))
                }
            }
        }
    }
}

@Composable
private fun OrderDetailContent(
    order: Order,
    awaitsConfirmation: Boolean,
    onReuse: () -> Unit
) {
    val daysUntilPickup = daysUntil(order.pickUpDate)
    val isUpcoming = daysUntilPickup >= 0
    // The domain rule, not a day count — the deadline is a lead distance from this
    // order's own pickup day. Same call the history row and the basket screen make.
    val canEdit = order.canEdit()
    val total = order.articles.sumOf { it.price * it.amountCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DetailSection(title = stringResource(Res.string.order_information)) {
                DetailRow(
                    label = stringResource(Res.string.order_status),
                    value = buyerFacingStatus(daysUntilPickup, canEdit)
                )
                DetailRow(
                    label = stringResource(Res.string.pickup_date),
                    value = order.getFormattedPickupDate()
                )
                order.statedPickupTime?.let { time ->
                    DetailRow(
                        label = stringResource(
                            if (order.isDelivery) Res.string.label_delivery_time
                            else Res.string.label_pickup_time
                        ),
                        value = formatString(stringResource(Res.string.pickup_time_format), time)
                    )
                }
                DetailRow(
                    label = stringResource(Res.string.fulfilment_label),
                    value = stringResource(
                        if (order.isDelivery) Res.string.fulfilment_delivery
                        else Res.string.fulfilment_pickup
                    )
                )
                if (order.isDelivery && order.deliveryAddress.isComplete) {
                    DetailRow(
                        label = stringResource(Res.string.fulfilment_address),
                        value = order.deliveryAddress.oneLine()
                    )
                }
                // Only when someone other than the buyer is collecting: the order is
                // theirs, so their own name here would read as an exception.
                order.statedPickupName?.let { name ->
                    DetailRow(
                        label = stringResource(
                            if (order.isDelivery) Res.string.pickup_contact_delivery_who
                            else Res.string.pickup_contact_pickup_who
                        ),
                        value = name
                    )
                }
                DetailRow(
                    label = stringResource(Res.string.order_id),
                    value = order.id.takeLast(8)
                )
                DetailRow(
                    label = stringResource(Res.string.order_detail_created),
                    value = OrderDateUtils.formatDisplayDate(
                        Instant.fromEpochMilliseconds(order.createdDate)
                    )
                )
                if (order.message.isNotEmpty()) {
                    DetailRow(
                        label = stringResource(Res.string.order_detail_your_message),
                        value = order.message
                    )
                }
                if (order.origin.isDemo) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = stringResource(Res.string.order_status_demo),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(Res.string.ordered_products),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
        }

        items(order.articles) { item ->
            OrderedItemCard(item = item)
        }

        item {
            DetailSection(title = null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatString(
                            stringResource(Res.string.format_item_count),
                            order.articles.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(Res.string.label_total_plain),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${total.formatPrice()} €",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // The one thing this screen does, in the place the buyer arrives at after
        // reading what the order contains. Which verb it is, and whether it is offered
        // at all, is decided exactly as on the history row.
        item {
            when {
                awaitsConfirmation -> Text(
                    text = stringResource(Res.string.order_detail_demo_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                isUpcoming && !canEdit -> Text(
                    text = stringResource(Res.string.order_detail_locked_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                else -> Button(
                    onClick = onReuse,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            if (isUpcoming) Res.string.order_history_action_edit
                            else Res.string.order_history_action_reorder
                        )
                    )
                }
            }
        }
    }
}

/** One ordered line, with the market's price explanation if there was one. */
@Composable
private fun OrderedItemCard(item: OrderedProduct) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(item.price * item.amountCount).formatPrice()} €",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = item.getFormattedAmount(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatString(
                    stringResource(Res.string.format_price_per_unit),
                    item.price.formatPrice(),
                    item.unit
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // The price as charged, with its causes. An order snapshots both, so this
            // explains the figure that was billed and not today's conditions.
            PriceBreakdown(price = item.resolvedPrice())
        }
    }
}

@Composable
private fun DetailSection(
    title: String?,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }
                )
                HorizontalDivider()
            }
            content()
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * Asks before an edit eats an unsent draft — the same question the history row asks,
 * because the action can be started from either screen.
 */
@Composable
private fun DetailDraftOverwriteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(Res.string.order_draft_overwrite_title),
                modifier = Modifier.semantics { heading() }
            )
        },
        text = { Text(stringResource(Res.string.order_draft_overwrite_message)) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(Res.string.order_draft_overwrite_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.button_cancel))
            }
        }
    )
}

/**
 * What the status badge on the history row says, in words a buyer uses: where this
 * order stands relative to its own pickup day, not which lifecycle enum it holds.
 */
@Composable
private fun buyerFacingStatus(daysUntilPickup: Long, canEdit: Boolean): String = when {
    daysUntilPickup < 0 -> stringResource(Res.string.order_status_picked_up)
    daysUntilPickup == 0L -> stringResource(Res.string.basket_today)
    daysUntilPickup == 1L -> stringResource(Res.string.basket_tomorrow)
    daysUntilPickup <= 3 -> stringResource(Res.string.order_status_soon)
    canEdit -> stringResource(Res.string.order_status_editable)
    else -> stringResource(Res.string.order_status_scheduled)
}

/** Calendar days to the pickup day, not hours — the row counts the same way. */
private fun daysUntil(pickupDate: Long): Long {
    val zone = TimeZone.currentSystemDefault()
    val today = Clock.System.now().toLocalDateTime(zone).date
    val pickup = Instant.fromEpochMilliseconds(pickupDate).toLocalDateTime(zone).date
    return (pickup.toEpochDays() - today.toEpochDays()).toLong()
}
