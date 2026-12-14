package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Money
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.util.OrderDateUtils
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * The pickup card in the seller's order detail: confirm what was handed over,
 * mark that nobody came, or cancel a booking.
 */
@Composable
fun PickupSection(
    state: PickupUiState,
    onStartConfirm: () -> Unit,
    onQuantityChange: (Int, String) -> Unit,
    onMissing: (Int) -> Unit,
    onBook: () -> Unit,
    onDismissEditor: () -> Unit,
    onMarkNotPickedUp: () -> Unit,
    onUndoNotPickedUp: () -> Unit,
    onCancelBooking: () -> Unit
) {
    if (state.status == PickupStatus.Unavailable || state.status == PickupStatus.Loading) return

    var confirmCancel by remember { mutableStateOf(false) }

    KitCard(KitCardSpec("pickup-title", raised = false, padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(Res.string.pickup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            when (val status = state.status) {
                PickupStatus.Open -> {
                    Text(stringResource(Res.string.pickup_open_hint), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton(
                            ActionButtonSpec("pickup-confirm", stringResource(Res.string.pickup_confirm)),
                            { onStartConfirm() },
                            state = if (state.isSaving) KitState.Disabled else KitState.Ready,
                        )
                        ActionButton(
                            ActionButtonSpec("pickup-mark-not-picked-up", stringResource(Res.string.pickup_mark_not_picked_up), ButtonVariant.Secondary),
                            { onMarkNotPickedUp() },
                            state = if (state.isSaving) KitState.Disabled else KitState.Ready,
                        )
                    }
                }

                is PickupStatus.Booked -> {
                    Text(
                        text = stringResource(
                            Res.string.pickup_booked,
                            OrderDateUtils.formatDisplayDateTime(Instant.fromEpochMilliseconds(status.sale.confirmedAt)),
                            Money.formatCents(status.sale.grossCents)
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ActionButton(
                        ActionButtonSpec("pickup-cancel-booking", stringResource(Res.string.pickup_cancel_booking), ButtonVariant.Secondary),
                        { confirmCancel = true },
                        state = if (state.isSaving) KitState.Disabled else KitState.Ready,
                    )
                }

                PickupStatus.NotPickedUp -> {
                    Text(stringResource(Res.string.pickup_not_picked_up_info), style = MaterialTheme.typography.bodyMedium)
                    ActionButton(
                        ActionButtonSpec("pickup-undo", stringResource(Res.string.pickup_undo), ButtonVariant.Text),
                        { onUndoNotPickedUp() },
                    )
                }

                PickupStatus.Unknown -> Text(
                    stringResource(Res.string.pickup_unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )

                PickupStatus.Loading, PickupStatus.Unavailable -> Unit
            }

            if (state.isSaving) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }

    if (state.isEditing) {
        PickupEditorDialog(
            lines = state.lines,
            isSaving = state.isSaving,
            onQuantityChange = onQuantityChange,
            onMissing = onMissing,
            onBook = onBook,
            onDismiss = onDismissEditor
        )
    }

    if (confirmCancel) {
        KitDialog(
            KitDialogSpec(
                id = "pickup-cancel",
                title = stringResource(Res.string.pickup_cancel_title),
                message = stringResource(Res.string.pickup_cancel_text),
                confirm = ActionButtonSpec("cancel-booking", stringResource(Res.string.pickup_cancel_booking), ButtonVariant.NegativeSecondary),
                others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            ),
            onAction = { action ->
            confirmCancel = false
            if (action.part == "cancel-booking") onCancelBooking()
        },
        )
    }
}

@Composable
private fun PickupEditorDialog(
    lines: List<PickupLine>,
    isSaving: Boolean,
    onQuantityChange: (Int, String) -> Unit,
    onMissing: (Int) -> Unit,
    onBook: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "pickup-editor",
            title = stringResource(Res.string.pickup_editor_title),
            confirm = ActionButtonSpec("book", stringResource(Res.string.pickup_book)),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            dismissWhileBusy = true,
        ),
        onAction = { action ->
        when (action.part) {
            "book" -> onBook()
            "cancel", PART_DISMISS -> onDismiss()
        }
    },
        state = if (isSaving) KitState.Loading else KitState.Ready,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(Res.string.pickup_editor_hint), style = MaterialTheme.typography.bodySmall)
            lines.forEachIndexed { index, line ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // No Copy/Paste popup on a number field.
                        NoTextSelectionMenu {
                            InputField(
                                InputFieldSpec(
                                    id = "pickup-quantity-$index",
                                    // The product names its field: "Feigenbananen, 2", not a bare number.
                                    label = line.name,
                                    value = line.input,
                                    kind = InputKind.Decimal,
                                    suffix = line.unit,
                                    supporting = stringResource(Res.string.pickup_ordered, formatAmount(line.orderedQuantity), line.unit),
                                ),
                                onAction = { if (it is KitAction.TextChange) onQuantityChange(index, it.text) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        // "Fehlt" on every line; each says which product is missing.
                        ActionButton(
                            ActionButtonSpec(
                                "missing-$index",
                                stringResource(Res.string.pickup_missing),
                                ButtonVariant.Text,
                                spokenLabel = stringResource(Res.string.pickup_missing) + ", " + line.name,
                            ),
                            { onMissing(index) },
                        )
                    }
                }
            }
        }

    }
}

private fun formatAmount(quantity: Double): String =
    if (quantity == quantity.toLong().toDouble()) quantity.toLong().toString()
    else quantity.toString().replace('.', ',')
