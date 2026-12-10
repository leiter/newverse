package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.domain.model.Fulfilment
import com.together.newverse.domain.model.Order
import com.together.newverse.util.OrderDateUtils
import com.together.newverse.util.OrderWindowStatus
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import com.together.newverse.ui.screens.buy.components.FulfilmentChoice
import com.together.newverse.ui.screens.buy.components.PickupContactFields
import org.jetbrains.compose.resources.stringResource
import com.together.newverse.util.formatString
import kotlinx.datetime.DayOfWeek

// The order the basket belongs to: its dates, status and the cancel confirmation.

@Composable
internal fun OrderInfoCard(
    orderId: String,
    pickupDate: Long,
    createdDate: Long,
    canEdit: Boolean,
    hasChanges: Boolean,
    orderStatus: OrderWindowStatus,
    isEditMode: Boolean,
    fulfilment: Fulfilment,
    deliveryAddress: DeliveryAddress,
    /** Street and number as the buyer's profile holds them; empty if it holds none. */
    profileAddress: DeliveryAddress,
    /** When the buyer means to collect this order, `HH:mm`; blank for no answer. */
    pickupTime: String,
    /** Their usual time as the profile holds it; empty if it holds none. */
    profilePickupTime: String,
    /** Who is taking receipt of this order; pre-filled with the buyer's own name. */
    pickupName: String,
    /** A number for this order; blank for none. */
    pickupPhone: String,
    /** The number the profile holds; empty if it holds none. */
    profilePhone: String,
    /** The buyer's own name; a pickup name matching it means they come themselves. */
    profileName: String,
    /** Whether this order's stall delivers at all. */
    deliveryOffered: Boolean,
    /** A delivery with no address: nothing may be saved while this holds. */
    addressMissing: Boolean,
    onFulfilmentChange: (Fulfilment) -> Unit,
    onDeliveryAddressChange: (DeliveryAddress) -> Unit,
    onSaveAddressToProfile: () -> Unit,
    onPickupTimeChange: (String) -> Unit,
    onSavePickupTimeToProfile: () -> Unit,
    onPickupNameChange: (String) -> Unit,
    onPickupPhoneChange: (String) -> Unit,
    onSavePhoneToProfile: () -> Unit,
    onEnableEditing: () -> Unit,
    onDisableEditing: () -> Unit,
    onUpdateOrder: () -> Unit,
    /** A leftover demo order: the destructive action removes it rather than cancelling it. */
    awaitsConfirmation: Boolean,
    onCancelOrder: () -> Unit,
    onShowReorderDatePicker: () -> Unit
) {
    val pickupDateFormatted = formatDate(pickupDate, "EEEE, dd.MM.yyyy")
    val createdDateFormatted = formatDate(createdDate)
    val daysUntilPickup = getDaysUntilPickup(pickupDate)

    KitCard(
        KitCardSpec("order-info", tone = if (hasChanges) CardTone.Primary else CardTone.Muted, raised = false),
        onAction = {}
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasChanges) stringResource(Res.string.basket_order_modified) else stringResource(Res.string.basket_order_details),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.m))

            HorizontalDivider()

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.m))

            // Pickup or delivery date - Most prominent. Labelled by the order's own
            // fulfilment: calling a delivery an Abholung is how a buyer ends up at a
            // stall waiting for an order that is on its way to their door.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (fulfilment == Fulfilment.DELIVERY) Res.string.basket_delivery
                        else Res.string.basket_pickup
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = pickupDateFormatted,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when {
                            daysUntilPickup == 0L -> stringResource(Res.string.basket_today)
                            daysUntilPickup == 1L -> stringResource(Res.string.basket_tomorrow)
                            daysUntilPickup > 0 -> formatString(stringResource(Res.string.basket_in_days), daysUntilPickup.toInt())
                            else -> stringResource(Res.string.basket_past)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // The time the buyer asked for, while they are not editing it. Shown only
            // when they named one: an absent time is an answer, not a gap, and a row
            // saying so would read as something still to be filled in. On a delivery
            // it is when they would like it brought round.
            if (pickupTime.isNotBlank()) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))
                OrderInfoRow(
                    label = stringResource(
                        if (fulfilment == Fulfilment.DELIVERY) Res.string.label_delivery_time
                        else Res.string.label_pickup_time
                    ),
                    value = formatString(
                        stringResource(Res.string.pickup_time_format),
                        pickupTime
                    )
                )
            }

            // Who is coming for it, when that is not the buyer. Their own name adds
            // nothing — the order is theirs — and a row stating it would make the
            // ordinary case look like something was filled in.
            val collector = pickupName.trim()
                .takeIf { it.isNotEmpty() && it != profileName.trim() }
            if (collector != null) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))
                OrderInfoRow(
                    label = stringResource(
                        if (fulfilment == Fulfilment.DELIVERY) {
                            Res.string.pickup_contact_delivery_who
                        } else {
                            Res.string.pickup_contact_pickup_who
                        }
                    ),
                    value = collector
                )
            }

            // Shown back because it is what the seller will see, and the buyer is
            // entitled to know which number they handed over with this order.
            if (pickupPhone.isNotBlank()) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))
                OrderInfoRow(
                    label = stringResource(Res.string.pickup_contact_phone_short),
                    value = pickupPhone
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))

            // Order ID
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.basket_order_number),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = orderId.takeLast(8),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Created Date
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.basket_created),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = createdDateFormatted,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Edit deadline warning
            if (orderStatus == OrderWindowStatus.OPEN) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))
                val editDeadline = OrderDateUtils.calculateEditDeadline(Instant.fromEpochMilliseconds(pickupDate))
                val editDeadlineDate = formatDate(editDeadline.toEpochMilliseconds())
                Text(
                    text = formatString(stringResource(Res.string.basket_editable_until), editDeadlineDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            // Show message when there are unsaved changes
            if (hasChanges) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))
                KitCard(KitCardSpec("unsaved-changes", raised = false, padding = CardPadding.Compact), onAction = {}) {
                    Text(
                        text = stringResource(Res.string.basket_unsaved_changes_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // How this order reaches the buyer, changeable for as long as the order
            // is. The same row the checkout confirmation shows, because this is the
            // same decision taken again: a buyer who collected last week and wants it
            // brought this week had no way to say so, and every untouched profile
            // reads as delivery, so it is the common case rather than a corner.
            //
            // Shown outside edit mode too when the address is missing, which an order
            // placed before `deliveryAddress` existed can be: the save button is off
            // until there is one, and the *Bearbeiten* button is hidden while there
            // are changes to save, so without this the buyer has no way to supply it.
            if ((isEditMode || addressMissing) && orderStatus == OrderWindowStatus.OPEN) {
                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.l))
                FulfilmentChoice(
                    fulfilment = fulfilment,
                    deliveryAddress = deliveryAddress,
                    profileAddress = profileAddress,
                    deliveryOffered = deliveryOffered,
                    showAddressRequired = addressMissing,
                    pickupTime = pickupTime,
                    profilePickupTime = profilePickupTime,
                    onFulfilmentChange = onFulfilmentChange,
                    onDeliveryAddressChange = onDeliveryAddressChange,
                    onSaveAddressToProfile = onSaveAddressToProfile,
                    onPickupTimeChange = onPickupTimeChange,
                    onSavePickupTimeToProfile = onSavePickupTimeToProfile
                )

                Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.m))

                PickupContactFields(
                    fulfilment = fulfilment,
                    pickupName = pickupName,
                    pickupPhone = pickupPhone,
                    profilePhone = profilePhone,
                    onNameChange = onPickupNameChange,
                    onPhoneChange = onPickupPhoneChange,
                    onSavePhoneToProfile = onSavePhoneToProfile
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.l))

            // Action Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s),
                horizontalAlignment = Alignment.End
            ) {
                val wide = Modifier.fillMaxWidth()
                when (orderStatus) {
                    OrderWindowStatus.OPEN -> {
                        if (hasChanges) {
                            ActionButton(
                                ActionButtonSpec("update-order", stringResource(Res.string.basket_update_order)),
                                { onUpdateOrder() },
                                modifier = wide,
                                state = if (addressMissing) KitState.Disabled else KitState.Ready
                            )
                        } else {
                            ActionButton(
                                ActionButtonSpec(
                                    "edit-order",
                                    if (isEditMode) stringResource(Res.string.basket_finish_editing) else stringResource(Res.string.basket_edit_order),
                                    ButtonVariant.Secondary
                                ),
                                { if (isEditMode) onDisableEditing() else onEnableEditing() },
                                modifier = wide
                            )
                            ActionButton(
                                ActionButtonSpec(
                                    "cancel-order",
                                    if (awaitsConfirmation) stringResource(Res.string.order_demo_discard_button)
                                    else stringResource(Res.string.basket_cancel_order),
                                    ButtonVariant.Secondary
                                ),
                                { onCancelOrder() },
                                modifier = wide
                            )
                        }
                    }
                    OrderWindowStatus.DEADLINE_PASSED -> {
                        ActionButton(
                            ActionButtonSpec("no-changes", stringResource(Res.string.basket_no_changes)),
                            {},
                            modifier = wide,
                            state = KitState.Disabled
                        )
                    }
                    OrderWindowStatus.PICKUP_PASSED -> {
                        ActionButton(
                            ActionButtonSpec("reorder", stringResource(Res.string.basket_reorder)),
                            { onShowReorderDatePicker() },
                            modifier = wide
                        )
                    }
                }
            }
        }
    }
}

/** Label and value, read as one node by a screen reader ("Abholzeit, 14:00 Uhr"). */
@Composable
private fun OrderInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Helper function to format date
 */
@Composable
private fun formatDate(timestamp: Long, pattern: String = "dd.MM.yyyy"): String {
    val instant = Instant.fromEpochMilliseconds(timestamp)
    val dateTime = instant.toLocalDateTime(TimeZone.of("Europe/Berlin"))

    // Basic formatting, consider a date formatting library for more complex needs
    return when (pattern) {
        "EEEE, dd.MM.yyyy" -> {
            val dayOfWeek = when (dateTime.dayOfWeek) {
                DayOfWeek.MONDAY -> stringResource(Res.string.day_monday)
                DayOfWeek.TUESDAY -> stringResource(Res.string.day_tuesday)
                DayOfWeek.WEDNESDAY -> stringResource(Res.string.day_wednesday)
                DayOfWeek.THURSDAY -> stringResource(Res.string.day_thursday)
                DayOfWeek.FRIDAY -> stringResource(Res.string.day_friday)
                DayOfWeek.SATURDAY -> stringResource(Res.string.day_saturday)
                DayOfWeek.SUNDAY -> stringResource(Res.string.day_sunday)
            }
            val day = dateTime.dayOfMonth.toString().padStart(2, '0')
            val month = dateTime.monthNumber.toString().padStart(2, '0')
            val year = dateTime.year
            "$dayOfWeek, $day.$month.$year"
        }
        else -> {
            val day = dateTime.dayOfMonth.toString().padStart(2, '0')
            val month = dateTime.monthNumber.toString().padStart(2, '0')
            val year = dateTime.year
            "$day.$month.$year"
        }
    }
}


/**
 * Helper function to get days until pickup (calendar days, not hours)
 */
private fun getDaysUntilPickup(pickupDate: Long): Long {
    val now = Clock.System.now()
    val pickupInstant = Instant.fromEpochMilliseconds(pickupDate)

    // Define a consistent timezone for calculations
    val timezone = TimeZone.of("Europe/Berlin")

    val todayDate = now.toLocalDateTime(timezone).date
    val pickupLocalDate = pickupInstant.toLocalDateTime(timezone).date

    return (pickupLocalDate.toEpochDays() - todayDate.toEpochDays())
}

/**
 * Confirms the destructive action on a placed order.
 *
 * Two wordings, one dialog. [isDiscard] is a leftover demo order, which is **deleted**
 * and was never seen by anybody: telling that buyer their order has been "storniert"
 * implies a message went to a seller who never had it.
 */
@Composable
internal fun CancelOrderDialog(
    isDiscard: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "cancel-order",
            title = if (isDiscard) stringResource(Res.string.order_demo_discard_confirm_title)
            else stringResource(Res.string.basket_cancel_confirm_title),
            message = if (isDiscard) stringResource(Res.string.order_demo_discard_confirm_message)
            else stringResource(Res.string.basket_cancel_confirm_message),
            confirm = ActionButtonSpec(
                "confirm",
                if (isDiscard) stringResource(Res.string.order_demo_discard_confirm_button)
                else stringResource(Res.string.basket_cancel_confirm_button),
                ButtonVariant.Negative
            ),
            others = listOf(ActionButtonSpec("dismiss", stringResource(Res.string.button_dismiss), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "confirm") onConfirm() else onDismiss() }
    )
}
