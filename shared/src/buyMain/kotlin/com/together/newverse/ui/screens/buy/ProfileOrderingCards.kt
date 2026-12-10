package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.ChipChoice
import com.together.newverse.ui.kit.ChipSpec
import com.together.newverse.ui.kit.ChipRowSpec
import com.together.newverse.ui.kit.ChipRow
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconAction
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.HeaderSize
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.SectionHeader
import com.together.newverse.ui.kit.SectionHeaderSpec
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.screens.buy.components.TimePickerField
import com.together.newverse.util.formatString
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_state_collapsed
import newverse.shared.generated.resources.a11y_state_expanded
import newverse.shared.generated.resources.a11y_toggle_order_reminder
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.button_edit
import newverse.shared.generated.resources.button_save
import newverse.shared.generated.resources.label_pickup_time
import newverse.shared.generated.resources.label_pickup_time_hint
import newverse.shared.generated.resources.label_self_pickup
import newverse.shared.generated.resources.label_self_pickup_hint
import newverse.shared.generated.resources.pickup_time_empty
import newverse.shared.generated.resources.pickup_time_format
import newverse.shared.generated.resources.pickup_time_invalid_format
import newverse.shared.generated.resources.pickup_time_outside_hours
import newverse.shared.generated.resources.pickup_time_unset
import newverse.shared.generated.resources.pickup_time_unset_hint
import newverse.shared.generated.resources.profile_pickup_time_is_default
import newverse.shared.generated.resources.section_delivery_preferences
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.icon
import org.jetbrains.compose.resources.stringResource
import kotlinx.datetime.DayOfWeek
import com.together.newverse.domain.model.OrderReminderSettings
import com.together.newverse.domain.config.OrderScheduleConfig
import com.together.newverse.domain.reminder.OrderReminderSchedule
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import org.jetbrains.compose.resources.StringResource
import newverse.shared.generated.resources.day_short_friday
import newverse.shared.generated.resources.day_short_monday
import newverse.shared.generated.resources.day_short_saturday
import newverse.shared.generated.resources.day_short_sunday
import newverse.shared.generated.resources.day_short_thursday
import newverse.shared.generated.resources.day_short_tuesday
import newverse.shared.generated.resources.day_short_wednesday
import newverse.shared.generated.resources.order_reminder_days
import newverse.shared.generated.resources.order_reminder_deadline_hint
import newverse.shared.generated.resources.order_reminder_enabled
import newverse.shared.generated.resources.order_reminder_no_days
import newverse.shared.generated.resources.order_reminder_only_when_not_ordered
import newverse.shared.generated.resources.order_reminder_permission_needed
import newverse.shared.generated.resources.order_reminder_section_title
import newverse.shared.generated.resources.order_reminder_time
import com.together.newverse.domain.model.Market
import newverse.shared.generated.resources.market_choice_profile_label
import newverse.shared.generated.resources.market_choice_profile_none
import newverse.shared.generated.resources.market_choice_profile_change
import newverse.shared.generated.resources.order_reminder_time_picker_title

// How the buyer orders: the weekly box, the order reminder, and where they collect.

// isSelfPickup and onSelfPickupToggle are still taken, and still passed by the
// caller, while the toggle that read them is commented out below.
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun GemusedateCard(
    pickupTime: String,
    pickupTimeError: String?,
    isSelfPickup: Boolean,
    isEditing: Boolean,
    onEditClick: () -> Unit,
    onSaveClick: () -> Unit,
    onCancelClick: () -> Unit,
    onPickupTimeChange: (String) -> Unit,
    onSelfPickupToggle: (Boolean) -> Unit
) {
    KitCard(KitCardSpec("weekly-box"), onAction = {}) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Header with Edit Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    SectionHeaderSpec(
                        id = "calendar",
                        title = stringResource(Res.string.section_delivery_preferences),
                        icon = IconRef("calendar"),
                        tone = KitTone.Tertiary,
                        size = HeaderSize.Medium,
                    ),
                )

                if (!isEditing) {
                    IconAction(
                        IconActionSpec("ordering-edit", IconRef("edit"), "${stringResource(Res.string.button_edit)}: ${stringResource(Res.string.section_delivery_preferences)}", tone = KitTone.Tertiary),
                        { onEditClick() },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Pickup Time
            if (isEditing) {
                // An unset time is incomplete, not wrong: a buyer opening the editor
                // for the first time should not meet an error-styled field before
                // typing a character.
                val isPickupTimeValid =
                    pickupTime.isBlank() || ProfileValidation.isTimeInBusinessHours(pickupTime)
                val errorMessage = when {
                    pickupTimeError != null -> when (pickupTimeError) {
                        "pickup_time_empty" -> stringResource(Res.string.pickup_time_empty)
                        "pickup_time_invalid_format" -> stringResource(Res.string.pickup_time_invalid_format)
                        "pickup_time_outside_hours" -> stringResource(Res.string.pickup_time_outside_hours)
                        else -> null
                    }
                    else -> null
                }

                TimePickerField(
                    value = pickupTime,
                    onValueChange = onPickupTimeChange,
                    label = stringResource(Res.string.label_pickup_time),
                    hint = stringResource(Res.string.label_pickup_time_hint),
                    leadingIcon = Icons.Default.DateRange,
                    enabled = true,
                    isValid = isPickupTimeValid,
                    errorMessage = errorMessage
                )

                // What this field is now *for*, said where it is edited. It stopped
                // being a requirement — it gated the access request and no seller
                // screen ever read it — and became the default an order starts from.
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.profile_pickup_time_is_default),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val hasPickupTime = pickupTime.isNotBlank()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    // The pencil in the header is small and easy to miss, so the row
                    // opens the same editor. An unset time holds nothing up any more:
                    // it means an order asks for no time unless the buyer names one
                    // at checkout.
                    onClick = onEditClick
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        // Label + value read as one node ("Abholzeit, 14:00 Uhr")
                        Column(modifier = Modifier.semantics(mergeDescendants = true) { }) {
                            Text(
                                text = stringResource(Res.string.label_pickup_time),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (hasPickupTime) {
                                    formatString(stringResource(Res.string.pickup_time_format), pickupTime)
                                } else {
                                    stringResource(Res.string.pickup_time_unset)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = if (hasPickupTime) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (!hasPickupTime) {
                                Text(
                                    text = stringResource(Res.string.pickup_time_unset_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // The Selbstabholer toggle stood here. Taken out of the card 2026-11-06
            // and left in place rather than deleted: only the control is gone, and
            // `BuyerProfile.isSelfPickup` is still read, still written and still what
            // `Fulfilment.fromProfile` seeds a basket from. The buyer now says how one
            // order reaches them at checkout, where the choice belongs to the order
            // instead of to them. To bring it back, uncomment this and drop the
            // @Suppress on this function; the imports it needs are all still here.
            //
            // Spacer(modifier = Modifier.height(16.dp))
            //
            // // The whole row is one switch so a screen reader hears the label
            // // together with the on/off state.
            // Row(
            //     modifier = Modifier
            //         .fillMaxWidth()
            //         .toggleable(
            //             value = isSelfPickup,
            //             enabled = isEditing,
            //             role = Role.Switch,
            //             onValueChange = onSelfPickupToggle
            //         ),
            //     horizontalArrangement = Arrangement.SpaceBetween,
            //     verticalAlignment = Alignment.CenterVertically
            // ) {
            //     Column(modifier = Modifier.weight(1f)) {
            //         Text(
            //             text = stringResource(Res.string.label_self_pickup),
            //             style = MaterialTheme.typography.bodyLarge,
            //             fontWeight = FontWeight.Medium,
            //             color = MaterialTheme.colorScheme.onSurface
            //         )
            //         Text(
            //             text = stringResource(Res.string.label_self_pickup_hint),
            //             style = MaterialTheme.typography.bodySmall,
            //             color = MaterialTheme.colorScheme.onSurfaceVariant
            //         )
            //     }
            //     Switch(
            //         checked = isSelfPickup,
            //         onCheckedChange = null,
            //         enabled = isEditing,
            //         modifier = Modifier.clearAndSetSemantics { },
            //         colors = SwitchDefaults.colors(
            //             checkedThumbColor = MaterialTheme.colorScheme.surface,
            //             checkedTrackColor = MaterialTheme.colorScheme.tertiary
            //         )
            //     )
            // }

            // Save and Cancel Buttons (only show when editing)
            if (isEditing) {
                Spacer(modifier = Modifier.height(20.dp))

                val canSavePickupTime = ProfileValidation.isTimeInBusinessHours(pickupTime)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ActionButton(
                        ActionButtonSpec("cancel-weekly-box", stringResource(Res.string.button_cancel), ButtonVariant.Secondary),
                        { onCancelClick() },
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        ActionButtonSpec("save-weekly-box", stringResource(Res.string.button_save), icon = IconRef("check")),
                        { onSaveClick() },
                        modifier = Modifier.weight(1f),
                        state = if (canSavePickupTime) KitState.Ready else KitState.Disabled
                    )
                }
            }
        }
    }
}

/**
 * The buyer's order reminder: a switch, the weekdays it may fire on, and the time of day.
 *
 * The ordering week is fixed (deadline Tuesday 23:59, pickup Thursday), so the days are
 * offered in the order they matter for the coming pickup — Saturday through Tuesday —
 * rather than as a full week the buyer has to reason about.
 *
 * Collapsed, the card keeps what the buyer needs at a glance: what it is, and the switch
 * that decides whether it fires at all. The days and the time are the detail behind that
 * decision, so they only cost height once asked for. Anything on the card that is not
 * itself a control is the disclosure — the whole surface toggles, and the switches, chips
 * and the time button consume their own taps, so none of them opens or closes the card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrderReminderCard(
    settings: OrderReminderSettings,
    schedule: OrderScheduleConfig,
    notificationsBlocked: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onDayToggle: (DayOfWeek) -> Unit,
    onTimeChange: (Int, Int) -> Unit,
    onOnlyWhenNotOrderedChange: (Boolean) -> Unit
) {
    var showTimePicker by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val time = "${settings.hour.toString().padStart(2, '0')}:" +
        settings.minute.toString().padStart(2, '0')

    val toggleLabel = stringResource(Res.string.a11y_toggle_order_reminder)
    val toggleState = stringResource(
        if (expanded) Res.string.a11y_state_expanded else Res.string.a11y_state_collapsed
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = toggleLabel,
                role = Role.Button
            ) { expanded = !expanded }
            .semantics { stateDescription = toggleState },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .animateContentSize(animationSpec = spring()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    SectionHeaderSpec(
                        id = "notifications",
                        title = stringResource(Res.string.order_reminder_section_title),
                        icon = IconRef("notifications"),
                        tone = KitTone.Secondary,
                        size = HeaderSize.Medium,
                    ),
                    modifier = Modifier.weight(1f)
                )
                // Visual affordance only; the card itself is the a11y toggle.
                Icon(
                    imageVector = if (expanded) Icons.Default.ArrowDropDown
                    else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }

            Text(
                text = stringResource(
                    Res.string.order_reminder_deadline_hint,
                    schedule.deadlineDay.displayName(),
                    OrderReminderSchedule.deadlineTime(schedule),
                    schedule.pickupDay.displayName()
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // The row is the switch: its text names it, and the whole row takes the tap.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = settings.enabled, role = Role.Switch, onValueChange = onEnabledChange),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.order_reminder_enabled),
                    style = MaterialTheme.typography.bodyLarge
                )
                Switch(checked = settings.enabled, onCheckedChange = null)
            }

            if (notificationsBlocked && settings.enabled) {
                Text(
                    text = stringResource(Res.string.order_reminder_permission_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Stays out of the collapsible part: a reminder that is on with no day
            // chosen never fires, and collapsing that away would hide the reason.
            if (settings.enabled && settings.days.isEmpty()) {
                Text(
                    text = stringResource(Res.string.order_reminder_no_days),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (expanded) {
                // Expanded, the controls stay visible but inert when the reminder is off,
                // so the buyer can see what they are turning on.
                val controlsEnabled = settings.enabled

                Text(
                    text = stringResource(Res.string.order_reminder_days),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )

                val days = OrderReminderSchedule.selectableDays(schedule)
                ChipRow(
                    ChipRowSpec(
                        id = "reminder-days",
                        chips = days.map { ChipSpec(it.name, stringResource(it.shortLabel()), it in settings.days) },
                        wrap = true,
                    ),
                    onAction = { action -> days.firstOrNull { it.name == action.part }?.let(onDayToggle) },
                    modifier = Modifier.fillMaxWidth(),
                    state = if (controlsEnabled) KitState.Ready else KitState.Disabled,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.order_reminder_time),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                    ActionButton(
                        ActionButtonSpec(
                            "pick-time",
                            time,
                            ButtonVariant.Text,
                            spokenLabel = "${stringResource(Res.string.order_reminder_time)}, $time",
                        ),
                        { showTimePicker = true },
                        state = if (controlsEnabled) KitState.Ready else KitState.Disabled,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.order_reminder_only_when_not_ordered),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                    Switch(
                        checked = settings.onlyWhenNotOrdered,
                        onCheckedChange = onOnlyWhenNotOrderedChange,
                        enabled = controlsEnabled
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.hour,
            initialMinute = settings.minute,
            is24Hour = true
        )
        KitDialog(
            KitDialogSpec(
                id = "reminder-time",
                title = stringResource(Res.string.order_reminder_time_picker_title),
                confirm = ActionButtonSpec("save", stringResource(Res.string.button_save), ButtonVariant.Text),
                others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            ),
            onAction = { action ->
                if (action.part == "save") onTimeChange(pickerState.hour, pickerState.minute)
                showTimePicker = false
            },
        ) { TimePicker(state = pickerState) }
    }
}

internal fun DayOfWeek.shortLabel(): StringResource = when (this) {
    DayOfWeek.MONDAY -> Res.string.day_short_monday
    DayOfWeek.TUESDAY -> Res.string.day_short_tuesday
    DayOfWeek.WEDNESDAY -> Res.string.day_short_wednesday
    DayOfWeek.THURSDAY -> Res.string.day_short_thursday
    DayOfWeek.FRIDAY -> Res.string.day_short_friday
    DayOfWeek.SATURDAY -> Res.string.day_short_saturday
    else -> Res.string.day_short_sunday
}

/**
 * The market the buyer collects at, and a way to change it.
 *
 * Only rendered when the seller runs more than one, since a single-market seller
 * gives the buyer nothing to decide. "Not chosen yet" is a real state rather than a
 * blank: a buyer who deferred the onboarding question lands here, and the row is how
 * they find their way back to it.
 */
@Composable
internal fun CollectionPointCard(
    chosenMarket: Market?,
    onChange: () -> Unit,
) {
    KitCard(KitCardSpec("collection-point", tone = CardTone.Muted), onAction = {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.market_choice_profile_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = chosenMarket?.name
                        ?: stringResource(Res.string.market_choice_profile_none),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            ActionButton(
                ActionButtonSpec("change-market", stringResource(Res.string.market_choice_profile_change), ButtonVariant.Text),
                { onChange() }
            )
        }
    }
}
