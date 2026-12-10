package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.StateViewSpec
import com.together.newverse.ui.state.ErrorState
import com.together.newverse.ui.state.toStateViewSpec
import androidx.compose.foundation.layout.wrapContentHeight
import com.together.newverse.ui.kit.PillSize
import com.together.newverse.ui.kit.PillTone
import com.together.newverse.ui.kit.StatusPill
import com.together.newverse.ui.kit.StatusPillSpec
import com.together.newverse.ui.state.OrderStanding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.awaitsConfirmation
import com.together.newverse.ui.adaptive.AdaptiveDefaults
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyProfileAction
import com.together.newverse.ui.state.OrderHistoryScreenState
import com.together.newverse.ui.state.core.AsyncStateContent
import com.together.newverse.ui.state.toAsyncState
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

@Composable
fun OrderHistoryScreen(
    orderHistoryState: OrderHistoryScreenState,
    showMergeDialog: Boolean,
    tappedOrder: Order?,
    /**
     * The order the buyer asked to edit over a non-empty basket, waiting on their
     * answer. Null when nothing is being asked.
     */
    draftOverwriteOrder: Order?,
    /** Known-and-granted approval; a demo order only asks to be confirmed once it is true. */
    isApproved: Boolean,
    onAction: (BuyAction) -> Unit,
    onNavigateToBasket: () -> Unit,
    onNavigateToOrderDetail: (String) -> Unit,
    onRetry: () -> Unit
) {
    // Load order history when screen opens
    androidx.compose.runtime.LaunchedEffect(Unit) {
        onAction(BuyProfileAction.LoadOrderHistory)
    }

    if (draftOverwriteOrder != null) {
        DraftOverwriteDialog(
            onConfirm = { onAction(BuyProfileAction.ConfirmDraftOverwrite) },
            onDismiss = { onAction(BuyProfileAction.DismissDraftOverwrite) }
        )
    }

    if (showMergeDialog && tappedOrder != null) {
        OrderHistoryMergeDialog(
            onMerge = { onAction(BuyProfileAction.MergeHistoryOrder) },
            onDiscard = { onAction(BuyProfileAction.DiscardAndLoadHistoryOrder) },
            onCancel = { onAction(BuyProfileAction.HideHistoryMergeDialog) }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Background gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Use AsyncStateContent for clean loading/error/success handling
        AsyncStateContent(
            state = orderHistoryState.toAsyncState(),
            onRetry = onRetry,
            loadingContent = {
                StateView(
                    StateViewSpec("orders", StateKind.Loading, stringResource(Res.string.order_history_loading)),
                    onAction = {},
                    modifier = Modifier.fillMaxSize().wrapContentHeight(),
                )
            },
            errorContent = { _, _, _ ->
                // The kind of failure in words; the exception text is in the log.
                val spec = (orderHistoryState.error ?: ErrorState(message = "")).toStateViewSpec("orders")
                StateView(spec, onAction = { onRetry() }, modifier = Modifier.fillMaxSize().wrapContentHeight())
            }
        ) { orders ->
            val sortedOrders = orders.sortedByDescending { it.pickUpDate }

            if (sortedOrders.isEmpty()) {
                StateView(
                    StateViewSpec(
                        id = "orders",
                        kind = StateKind.Empty,
                        title = stringResource(Res.string.order_history_empty_title),
                        message = stringResource(Res.string.order_history_empty_subtitle),
                    ),
                    onAction = {},
                    modifier = Modifier.fillMaxSize().wrapContentHeight(),
                )
            } else {
                // Order list
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = AdaptiveDefaults.ListItemMinWidth),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = if (sortedOrders.size == 1) stringResource(Res.string.order_history_count_single) else formatString(stringResource(Res.string.order_history_count_plural), sortedOrders.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .semantics { heading() }
                        )
                    }

                    items(sortedOrders) { order ->
                        OrderHistoryCard(
                            order = order,
                            awaitsConfirmation = order.awaitsConfirmation(isApproved),
                            onClick = { onNavigateToOrderDetail(order.id) },
                            onReuse = { onAction(BuyProfileAction.ReuseHistoryOrder(order)) },
                            onConfirm = { onAction(BuyProfileAction.ConfirmDemoOrder(order)) },
                            onDiscard = { onAction(BuyProfileAction.DiscardDemoOrder(order)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryCard(
    order: Order,
    awaitsConfirmation: Boolean,
    onClick: () -> Unit,
    onReuse: () -> Unit,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit
) {
    val pickupDate = formatDate(order.pickUpDate)
    val createdDate = formatDate(order.createdDate)
    val totalPrice = order.articles.sumOf { it.price * it.amountCount }
    val itemCount = order.articles.size
    val daysUntilPickup = getDaysUntilPickup(order.pickUpDate)
    val isUpcoming = daysUntilPickup >= 0
    // The domain rule, not a day count: the deadline is a lead distance from each
    // market's own pickup day, so counting days here would disagree with the basket
    // screen the moment a market does not collect on Thursday.
    val canEdit = order.canEdit()

    val orderIdText = formatString(stringResource(Res.string.format_order_id), order.id.takeLast(8))
    val createdText = formatString(stringResource(Res.string.order_history_created_date), createdDate)
    val pickupText = formatString(stringResource(Res.string.order_history_pickup_date), pickupDate)
    val daysText = when {
        daysUntilPickup <= 0 -> null
        daysUntilPickup == 1L -> stringResource(Res.string.order_history_in_day)
        else -> formatString(stringResource(Res.string.order_history_in_days), daysUntilPickup)
    }
    val itemCountText = formatString(stringResource(Res.string.format_item_count), itemCount)
    val totalLabel = stringResource(Res.string.label_total_plain)
    val priceText = "${totalPrice.formatPrice()} €"
    val standing = OrderStanding.of(daysUntilPickup, canEdit)
    val statusText = stringResource(standing.label)

    // Demo orders are kept locally (or in demo_orders/) and are not binding, so
    // they stay distinguishable from real ones in the history.
    val demoText = stringResource(Res.string.order_status_demo)

    // One deliberate node for the whole card instead of ~8 text fragments.
    val cardDescription = buildString {
        append(orderIdText)
        if (order.origin.isDemo) { append(", "); append(demoText) }
        append(", "); append(statusText)
        append(", "); append(pickupText)
        daysText?.let { append(", "); append(it) }
        append(", "); append(itemCountText)
        append(", "); append(totalLabel); append(" "); append(priceText)
        append(", "); append(createdText)
    }
    val openLabel = stringResource(Res.string.a11y_open_order_details)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = openLabel, onClick = onClick)
            .semantics { contentDescription = cardDescription },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUpcoming) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Order ID and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = orderIdText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = createdText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.origin.isDemo) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPill(StatusPillSpec("demo-${order.id}", demoText, PillTone.Highlight, PillSize.Small))
                    }
                }

                StatusPill(StatusPillSpec(order.id, statusText, standing.tone))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pickup date
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = pickupText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                daysText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Order details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = itemCountText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = totalLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Reusing the order is a button, not the row.
            //
            // The row opens the order; this takes it up again, which replaces the
            // basket. Two different verbs, so two different targets — one tap used to
            // mean both, and which one it meant depended on the pickup date.
            //
            // Nothing is offered for an upcoming order past its deadline: the change
            // would be refused at checkout, and the badge already says it is settled.
            // A demo order awaiting confirmation has its own pair of endings below.
            if (!awaitsConfirmation && (!isUpcoming || canEdit)) {
                Spacer(modifier = Modifier.height(12.dp))
                ActionButton(
                    ActionButtonSpec(
                        id = "reuse-${order.id}",
                        label = stringResource(
                            if (isUpcoming) Res.string.order_history_action_edit
                            else Res.string.order_history_action_reorder
                        ),
                    ),
                    onAction = { onReuse() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Only on a demo order the buyer is now approved to make real. It says what
            // the Demo badge alone does not: that this one is waiting on them, and that
            // taking it up means naming a new pickup day.
            if (awaitsConfirmation) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.order_demo_confirm_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                ActionButton(
                    ActionButtonSpec("confirm-${order.id}", stringResource(Res.string.order_demo_confirm_button)),
                    onAction = { onConfirm() },
                    modifier = Modifier.fillMaxWidth(),
                )
                // The other honest ending. Without it the only reachable action on a
                // leftover demo order was Storno on the basket screen, which is the
                // wrong verb and — past the edit deadline — refused outright.
                Spacer(modifier = Modifier.height(8.dp))
                // Local to the card rather than hoisted: it confirms an action the buyer
                // started here and is gone the moment they answer, unlike the merge
                // dialog, which the ViewModel raises.
                var confirmingDiscard by remember { mutableStateOf(false) }
                ActionButton(
                    ActionButtonSpec(
                        "discard-${order.id}",
                        stringResource(Res.string.order_demo_discard_button),
                        ButtonVariant.NegativeSecondary,
                    ),
                    onAction = { confirmingDiscard = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirmingDiscard) {
                    DiscardDemoOrderDialog(
                        onConfirm = {
                            confirmingDiscard = false
                            onDiscard()
                        },
                        onDismiss = { confirmingDiscard = false }
                    )
                }
            }
        }
    }
}

/**
 * Confirms removing a demo order, and says what the Demo badge does not: that the seller
 * never saw it, so nothing is being cancelled. A buyer who reads "stornieren" assumes a
 * message went out.
 */
@Composable
private fun DiscardDemoOrderDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "discard-demo",
            title = stringResource(Res.string.order_demo_discard_confirm_title),
            message = stringResource(Res.string.order_demo_discard_confirm_message),
            confirm = ActionButtonSpec("discard", stringResource(Res.string.order_demo_discard_confirm_button), ButtonVariant.Negative),
            others = listOf(ActionButtonSpec("keep", stringResource(Res.string.button_dismiss), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "discard") onConfirm() else onDismiss() },
    )
}

/**
 * Asks before an edit eats an unsent draft.
 *
 * The reorder path has always asked (see [OrderHistoryMergeDialog]); loading a
 * still-upcoming order for editing cleared the basket silently, which cost a buyer
 * their draft on one stray tap. Merging is not offered here on purpose: the result
 * has to stay the order the seller is holding plus the buyer's changes, not that
 * order with an unrelated draft folded into it.
 */
@Composable
private fun DraftOverwriteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "draft-overwrite",
            title = stringResource(Res.string.order_draft_overwrite_title),
            message = stringResource(Res.string.order_draft_overwrite_message),
            confirm = ActionButtonSpec("overwrite", stringResource(Res.string.order_draft_overwrite_confirm)),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "overwrite") onConfirm() else onDismiss() },
    )
}

@Composable
private fun OrderHistoryMergeDialog(
    onMerge: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "history-merge",
            title = stringResource(Res.string.order_history_merge_title),
            message = stringResource(Res.string.order_history_merge_message),
            confirm = ActionButtonSpec("merge", stringResource(Res.string.basket_merge_confirm)),
            others = listOf(
                ActionButtonSpec("discard", stringResource(Res.string.basket_draft_discard_continue), ButtonVariant.Text),
                ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text),
            ),
        ),
        onAction = {
            when (it.part) {
                "merge" -> onMerge()
                "discard" -> onDiscard()
                else -> onCancel()
            }
        },
    )
}

/**
 * Helper function to format date
 */
private fun formatDate(timestamp: Long): String {
    val instant = Instant.fromEpochMilliseconds(timestamp)
    val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val day = dateTime.day.toString().padStart(2, '0')
    val month = dateTime.month.number.toString().padStart(2, '0')
    val year = dateTime.year
    return "$day.$month.$year"
}

/**
 * Helper function to format date key for order lookup
 * Format: yyyyMMdd (matches Firebase storage format)
 */
private fun formatDateKey(timestamp: Long): String {
    val instant = Instant.fromEpochMilliseconds(timestamp)
    val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val day = dateTime.day.toString().padStart(2, '0')
    val month = dateTime.month.number.toString().padStart(2, '0')
    val year = dateTime.year
    return "$year$month$day"
}

/**
 * Helper function to get days until pickup (calendar days, not hours)
 */
private fun getDaysUntilPickup(pickupDate: Long): Long {
    val now = Clock.System.now()
    val pickupInstant = Instant.fromEpochMilliseconds(pickupDate)

    val todayDate = now.toLocalDateTime(TimeZone.currentSystemDefault()).date
    val pickupLocalDate = pickupInstant.toLocalDateTime(TimeZone.currentSystemDefault()).date

    return (pickupLocalDate.toEpochDays() - todayDate.toEpochDays()).toLong()
}
