package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.together.newverse.util.OrderDateUtils
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import com.together.newverse.domain.model.PickupSlot
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.timeUntilDeadlineText
import org.jetbrains.compose.resources.stringResource
import com.together.newverse.util.formatString

// Choosing a pickup date, for a new order and for a reorder.

// ===== Date Picker Components =====

/**
 * Pickup Date Selector Card
 * Shows selected date or prompts user to select one
 */
@Composable
fun PickupDateSelector(
    selectedDate: Long?,
    onShowPicker: () -> Unit
) {
    KitCard(
        KitCardSpec(
            "pickup-date",
            tone = if (selectedDate != null) CardTone.Primary else CardTone.Secondary,
            raised = false,
            clickLabel = stringResource(Res.string.basket_choose_date)
        ),
        onAction = { if (it.part == PART_OPEN) onShowPicker() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(Res.string.basket_pickup_date),
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))

                if (selectedDate != null) {
                    val instant = Instant.fromEpochMilliseconds(selectedDate)
                    val formatted = OrderDateUtils.formatDisplayDate(instant)
                    val deadline = OrderDateUtils.calculateEditDeadline(instant)
                    val deadlineFormatted = OrderDateUtils.formatDisplayDateTime(deadline)

                    Text(
                        text = "${instant.toLocalDateTime(TimeZone.currentSystemDefault()).dayOfWeek.displayName()}, $formatted",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xxs))
                    Text(
                        text = formatString(stringResource(Res.string.basket_orderable_until), deadlineFormatted),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(
                        text = stringResource(Res.string.basket_select_date),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xxs))
                    Text(
                        text = stringResource(Res.string.basket_select_date_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Icon(
                imageVector = if (selectedDate != null) Icons.Default.Edit else Icons.Default.DateRange,
                contentDescription = null
            )
        }
    }
}

/**
 * Date Picker Dialog
 * Shows available pickup dates with deadlines
 */
@Composable
fun DatePickerDialog(
    availableDates: List<Long>,
    selectedDate: Long?,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
    /** Slot per offered date, when the seller runs more than one market. */
    slots: List<PickupSlot> = emptyList(),
    marketNames: Map<String, String> = emptyMap(),
    /** Markets that do not deliver. Empty when every market does, or none. */
    pickupOnlyMarketIds: Set<String> = emptySet(),
    /** Whether any offered market delivers — see [showPickupOnly]. */
    anyMarketDelivers: Boolean = false,
) {
    // The stall only earns a line when there is a choice to be made about it.
    val showMarket = slots.map { it.marketId }.filter { it.isNotEmpty() }.distinct().size > 1
    // Same rule for the delivery note: it is worth saying "pickup only" about one stall
    // only when another one delivers. A seller who delivers nowhere would otherwise have
    // the words stamped on every date they offer, which tells the buyer nothing.
    val showPickupOnly = anyMarketDelivers && pickupOnlyMarketIds.isNotEmpty()
    KitDialog(
        KitDialogSpec(
            id = "pickup-date",
            title = stringResource(Res.string.basket_choose_pickup_date),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { onDismiss() }
    ) {
        if (availableDates.isEmpty()) {
            // No dates available
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.basket_no_dates_available),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        } else {
            // Show available dates
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
            ) {
                items(availableDates) { date ->
                    val marketId = slots.firstOrNull { it.date == date }?.marketId
                    DateOption(
                        date = date,
                        isSelected = date == selectedDate,
                        onSelected = { onDateSelected(date) },
                        marketName = if (showMarket) marketNames[marketId].orEmpty() else "",
                        pickupOnly = showPickupOnly && marketId in pickupOnlyMarketIds
                    )
                }
            }
        }
    }
}

/**
 * Individual date option card in the picker
 */
@Composable
private fun DateOption(
    date: Long,
    isSelected: Boolean,
    onSelected: () -> Unit,
    /** The stall this date belongs to. Empty, or a lone market, draws no name. */
    marketName: String = "",
    /** This stall does not deliver, and another one does. */
    pickupOnly: Boolean = false,
) {
    val instant = Instant.fromEpochMilliseconds(date)
    val formatted = OrderDateUtils.formatDisplayDate(instant)
    // Derived from the date, not assumed: each market keeps its own pickup day, so
    // this row is no longer always a Thursday.
    val weekday = instant.toLocalDateTime(TimeZone.currentSystemDefault()).dayOfWeek.displayName()
    val deadline = OrderDateUtils.calculateEditDeadline(instant)
    val deadlineFormatted = OrderDateUtils.formatDisplayDateTime(deadline)
    val timeRemaining = timeUntilDeadlineText(instant)

    KitCard(
        KitCardSpec(
            "date-$date",
            tone = if (isSelected) CardTone.Primary else CardTone.Surface,
            raised = false,
            clickLabel = stringResource(Res.string.basket_choose_date),
            selected = isSelected
        ),
        onAction = { if (it.part == PART_OPEN) onSelected() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$weekday, $formatted",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (marketName.isNotBlank()) {
                        Text(
                            text = marketName,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    // Before the slot is chosen, not at the checkout: a buyer who wants
                    // delivery should be able to pick a date that can be delivered.
                    if (pickupOnly) {
                        Text(
                            text = stringResource(Res.string.market_pickup_only),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (isSelected) {
                    // Selection is conveyed by the option's semantics; icon is decorative
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))

            Text(
                text = formatString(stringResource(Res.string.basket_orderable_until), deadlineFormatted),
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = formatString(stringResource(Res.string.basket_time_remaining), timeRemaining),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/**
 * Reorder Date Picker Dialog
 * Shows available pickup dates for creating a new order from an existing one
 */
@Composable
fun ReorderDatePickerDialog(
    availableDates: List<Long>,
    isReordering: Boolean,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "reorder-date",
            title = stringResource(Res.string.basket_choose_new_date),
            message = stringResource(Res.string.basket_reorder_info),
            others = if (isReordering) emptyList()
            else listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { if (!isReordering) onDismiss() }
    ) {
        if (isReordering) {
            // Show loading state
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))
                Text(
                    text = stringResource(Res.string.basket_updating_prices),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        } else if (availableDates.isEmpty()) {
            // No dates available
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.basket_no_dates_available),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        } else {
            // Show available dates
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
            ) {
                items(availableDates) { date ->
                    ReorderDateOption(
                        date = date,
                        onSelected = { onDateSelected(date) }
                    )
                }
            }
        }
    }
}

/**
 * Individual date option card for reorder picker
 */
@Composable
private fun ReorderDateOption(
    date: Long,
    onSelected: () -> Unit
) {
    val instant = Instant.fromEpochMilliseconds(date)
    val formatted = OrderDateUtils.formatDisplayDate(instant)
    val deadline = OrderDateUtils.calculateEditDeadline(instant)
    val deadlineFormatted = OrderDateUtils.formatDisplayDateTime(deadline)

    KitCard(
        KitCardSpec("reorder-date-$date", raised = false, clickLabel = stringResource(Res.string.basket_choose_date)),
        onAction = { if (it.part == PART_OPEN) onSelected() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${instant.toLocalDateTime(TimeZone.currentSystemDefault()).dayOfWeek.displayName()}, $formatted",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))

            Text(
                text = formatString(stringResource(Res.string.basket_orderable_until), deadlineFormatted),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
