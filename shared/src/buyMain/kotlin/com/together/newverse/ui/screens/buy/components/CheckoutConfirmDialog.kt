package com.together.newverse.ui.screens.buy.components

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import newverse.shared.generated.resources.fulfilment_address_required
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.domain.model.Fulfilment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Market
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.timeUntilDeadlineText
import com.together.newverse.util.DeadlineWarningLevel
import com.together.newverse.util.OrderDateUtils
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import kotlin.time.Clock
import kotlin.time.Instant
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.checkout_confirm_change
import newverse.shared.generated.resources.checkout_confirm_deadline
import newverse.shared.generated.resources.checkout_confirm_demo_note
import newverse.shared.generated.resources.checkout_confirm_market
import newverse.shared.generated.resources.checkout_confirm_place
import newverse.shared.generated.resources.checkout_confirm_time_left
import newverse.shared.generated.resources.checkout_confirm_title
import newverse.shared.generated.resources.checkout_confirm_total
import newverse.shared.generated.resources.checkout_confirm_when
import newverse.shared.generated.resources.label_delivery_time
import newverse.shared.generated.resources.label_pickup_time
import newverse.shared.generated.resources.market_choice_profile_label
import newverse.shared.generated.resources.pickup_time_format
import org.jetbrains.compose.resources.stringResource

/**
 * The last look before an order is written: where, when, and until when it can be
 * changed.
 *
 * Confirmation rather than a second picker — the buyer has already chosen a slot, and
 * this is where they see what they chose spelled out. With one market it says the
 * date, the deadline and the time left; with several it names the market too, since
 * that is what decides the prices. The *Ändern* button reopens the slot picker, which
 * is the only place date and market move together, so changing either here goes
 * through the same price-change warning as changing it earlier would.
 *
 * `doc/guides/market-pricing-and-access-design.md` §4 specified this step and noted
 * that `formatTimeUntilDeadline` and `getDeadlineWarningLevel` existed and went unused
 * at exactly this moment. This is where they are used.
 */
@Composable
fun CheckoutConfirmDialog(
    pickupDate: Long,
    market: Market?,
    marketName: String,
    total: Double,
    isDemoMode: Boolean,
    fulfilment: Fulfilment,
    deliveryAddress: DeliveryAddress,
    /** Street and number as the buyer's profile holds them; empty if it holds none. */
    profileAddress: DeliveryAddress,
    /** When the buyer means to collect, `HH:mm`; blank for no answer. */
    pickupTime: String,
    /** Their usual time as the profile holds it; empty if it holds none. */
    profilePickupTime: String,
    /** Who is taking receipt; pre-filled with the buyer's own name. */
    pickupName: String,
    /** A number for this order; blank for none. */
    pickupPhone: String,
    /** The number the profile holds; empty if it holds none. */
    profilePhone: String,
    orderError: String?,
    onFulfilmentChange: (Fulfilment) -> Unit,
    onDeliveryAddressChange: (DeliveryAddress) -> Unit,
    onSaveAddressToProfile: () -> Unit,
    onPickupTimeChange: (String) -> Unit,
    onSavePickupTimeToProfile: () -> Unit,
    onPickupNameChange: (String) -> Unit,
    onPickupPhoneChange: (String) -> Unit,
    onSavePhoneToProfile: () -> Unit,
    onConfirm: () -> Unit,
    onChangeSlot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDelivery = fulfilment == Fulfilment.DELIVERY

    // Whether this stall delivers at all. When it does not there is no choice to
    // present, so the row becomes a statement instead of two chips with one of them
    // permanently out of reach. `Fulfilment.forMarket` has already settled the order's
    // own value, so the chips cannot disagree with what will be written.
    val deliveryOffered = market?.allowsDelivery != false

    // Delivery with nowhere to deliver to. The seller cannot read `buyer_profile`, so
    // such an order has no destination and no way to recover one — hence the confirm
    // button goes off rather than the refusal arriving after the tap. The ViewModel
    // refuses it at the write too; this is the half that explains itself.
    val addressMissing = isDelivery && !deliveryAddress.isComplete

    val pickup = Instant.fromEpochMilliseconds(pickupDate)

    // The market's own schedule. This currently produces the same instant as the
    // app-wide one for every market, and deliberately so rather than by luck:
    // `calculateEditDeadline` takes only the *lead distance* from the config and
    // subtracts it from the actual pickup date, and `Market.scheduleConfig` preserves
    // that distance by construction. Threaded through anyway, because the equivalence
    // holds only while a market cannot set its own lead time or cut-off hour — the day
    // either becomes configurable, this is already correct.
    val config = OrderDateUtils.scheduleConfigFor(market)

    val deadline = OrderDateUtils.calculateEditDeadline(pickup, config = config)
    val timeLeft = timeUntilDeadlineText(pickup, config = config)
    val warning = OrderDateUtils.getDeadlineWarningLevel(pickup, config = config)

    val day = market?.pickupDay?.displayName().orEmpty()
    val whenText = listOf(day, OrderDateUtils.formatDisplayDate(pickup))
        .filter { it.isNotBlank() }
        .joinToString(", ")

    KitDialog(
        KitDialogSpec(
            id = "checkout-confirm",
            title = stringResource(Res.string.checkout_confirm_title),
            confirm = ActionButtonSpec(
                "place",
                stringResource(Res.string.checkout_confirm_place),
                // Said while it is off: the address is what is missing.
                disabledReason = stringResource(Res.string.fulfilment_address_required),
            ),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
            when (action.part) {
                "place" -> onConfirm()
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
        state = if (addressMissing) KitState.Disabled else KitState.Ready,
    ) {
        // Scrollable because the delivery address field opens the keyboard,
        // which shrinks the dialog window around everything below it.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pickup or delivery, for this order. First, because it decides
            // whether the market and date below are even the relevant facts.
            // Same row the basket shows while editing a placed order.
            FulfilmentChoice(
                fulfilment = fulfilment,
                deliveryAddress = deliveryAddress,
                profileAddress = profileAddress,
                deliveryOffered = deliveryOffered,
                showAddressRequired = addressMissing && orderError == null,
                pickupTime = pickupTime,
                profilePickupTime = profilePickupTime,
                onFulfilmentChange = onFulfilmentChange,
                onDeliveryAddressChange = onDeliveryAddressChange,
                onSaveAddressToProfile = onSaveAddressToProfile,
                onPickupTimeChange = onPickupTimeChange,
                onSavePickupTimeToProfile = onSavePickupTimeToProfile
            )

            // Who takes receipt, and on what number. After the pickup-or-delivery
            // choice, which decides whether they are standing at a stall or at
            // their own door, and before the market and date — those are facts
            // about the order, these are about the handover.
            PickupContactFields(
                fulfilment = fulfilment,
                pickupName = pickupName,
                pickupPhone = pickupPhone,
                profilePhone = profilePhone,
                onNameChange = onPickupNameChange,
                onPhoneChange = onPickupPhoneChange,
                onSavePhoneToProfile = onSavePhoneToProfile
            )

            // Named only when there is more than one market to be at: with a
            // single stall the buyer knows where they are collecting and the row
            // is noise. Skipped entirely for a delivery — the market a delivery
            // order is dispatched from is the seller's business, not the buyer's.
            if (marketName.isNotEmpty() && !isDelivery) {
                ConfirmRow(
                    label = stringResource(Res.string.market_choice_profile_label),
                    value = marketName
                )
            }

            ConfirmRow(
                label = stringResource(Res.string.checkout_confirm_when),
                value = whenText
            )

            // Only once the buyer has named one. A row reading "Abholzeit: keine
            // Angabe" would make a non-answer look like an omission, which is how
            // this field became a requirement before. Shown for a delivery too,
            // where it is the time they would like the box brought round.
            if (pickupTime.isNotBlank()) {
                ConfirmRow(
                    label = stringResource(
                        if (isDelivery) Res.string.label_delivery_time
                        else Res.string.label_pickup_time
                    ),
                    value = formatString(
                        stringResource(Res.string.pickup_time_format),
                        pickupTime
                    )
                )
            }

            ConfirmRow(
                label = stringResource(Res.string.checkout_confirm_total),
                value = total.formatPrice() + " €"
            )

            Text(
                text = stringResource(
                    Res.string.checkout_confirm_deadline,
                    OrderDateUtils.formatDisplayDateTime(deadline)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Coloured by how close it is: the same figure reads very differently
            // two days out and forty minutes out.
            Text(
                text = stringResource(Res.string.checkout_confirm_time_left, timeLeft),
                style = MaterialTheme.typography.bodySmall,
                color = when (warning) {
                    DeadlineWarningLevel.URGENT,
                    DeadlineWarningLevel.CRITICAL,
                    DeadlineWarningLevel.EXPIRED -> MaterialTheme.colorScheme.error
                    DeadlineWarningLevel.WARNING -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            if (isDemoMode) {
                Text(
                    text = stringResource(Res.string.checkout_confirm_demo_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Announced as it appears: it answers the tap on "place order".
            orderError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            ActionButton(
                ActionButtonSpec("change-slot", stringResource(Res.string.checkout_confirm_change), ButtonVariant.Text),
                { onChangeSlot() },
            )
        }
    }
}

@Composable
private fun ConfirmRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
