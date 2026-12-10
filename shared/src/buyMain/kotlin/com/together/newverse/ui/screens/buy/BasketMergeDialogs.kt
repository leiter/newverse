package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.CardPadding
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import com.together.newverse.domain.model.Order
import com.together.newverse.ui.state.MergeConflict
import com.together.newverse.ui.state.MergeConflictType
import com.together.newverse.ui.state.MergeResolution
import com.together.newverse.util.formatPrice
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import com.together.newverse.ui.components.formatEuro
import com.together.newverse.ui.state.PendingSlotPriceChange
import newverse.shared.generated.resources.price_change_body
import newverse.shared.generated.resources.price_change_confirm
import newverse.shared.generated.resources.price_change_title
import org.jetbrains.compose.resources.stringResource
import com.together.newverse.util.formatString

// When the basket and a stored order disagree: merging, a stale draft, a changed price.

// ===== Merge Dialog Components =====

/**
 * Dialog for merging basket items with an existing order
 */
@Composable
fun OrderMergeDialog(
    existingOrder: Order,
    conflicts: List<MergeConflict>,
    isMerging: Boolean,
    onResolveConflict: (productId: String, resolution: MergeResolution) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "merge",
            title = stringResource(Res.string.basket_merge_title),
            confirm = ActionButtonSpec("merge", stringResource(Res.string.basket_merge_confirm)),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "merge") onConfirm() else onDismiss() },
        state = when {
            isMerging -> KitState.Loading
            conflicts.any { it.resolution == MergeResolution.UNDECIDED } -> KitState.Disabled
            else -> KitState.Ready
        }
    ) {
    // Existing order summary
    KitCard(KitCardSpec("merge-existing", tone = CardTone.Secondary, raised = false, padding = CardPadding.Compact), onAction = {}) {
        Column {
            Text(
                text = stringResource(Res.string.basket_merge_existing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.xs))
            val itemCountLabel = pluralStringResource(
                Res.plurals.a11y_basket_item_count,
                existingOrder.articles.size,
                existingOrder.articles.size
            )
            val totalPrice = existingOrder.articles.sumOf { it.price * it.amountCount }.formatPrice()
            Text(
                text = "$itemCountLabel, $totalPrice €",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }

    if (isMerging) {
        // The confirm button spins; this says what it is doing.
        Text(
            text = stringResource(Res.string.basket_merging),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    } else if (conflicts.isEmpty()) {
        // No conflicts - auto-merge message
        Text(
            text = stringResource(Res.string.basket_merge_no_conflicts),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    } else {
        // Show conflicts
        Text(
            text = stringResource(Res.string.basket_merge_conflicts),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
        ) {
            items(conflicts) { conflict ->
                MergeConflictItem(
                    conflict = conflict,
                    onResolve = { resolution ->
                        onResolveConflict(conflict.productId, resolution)
                    }
                )
            }
        }
    }
    }
}

/**
 * Individual conflict item with resolution options
 */
@Composable
private fun MergeConflictItem(
    conflict: MergeConflict,
    onResolve: (MergeResolution) -> Unit
) {
    KitCard(KitCardSpec("conflict-${conflict.productId}", tone = CardTone.Muted, raised = false, padding = CardPadding.Compact), onAction = {}) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
        ) {
            // Product name with conflict type indicator — read as one node
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = conflict.productName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when (conflict.conflictType) {
                        MergeConflictType.ITEM_ADDED -> stringResource(Res.string.basket_conflict_type_added)
                        MergeConflictType.ITEM_REMOVED -> stringResource(Res.string.basket_conflict_type_removed)
                        MergeConflictType.QUANTITY_CHANGED -> stringResource(Res.string.basket_conflict_type_changed)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when (conflict.conflictType) {
                        MergeConflictType.ITEM_ADDED -> MaterialTheme.colorScheme.primary
                        MergeConflictType.ITEM_REMOVED -> MaterialTheme.colorScheme.error
                        MergeConflictType.QUANTITY_CHANGED -> MaterialTheme.colorScheme.tertiary
                    }
                )
            }

            // Resolution options based on conflict type
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xs)
            ) {
                when (conflict.conflictType) {
                    MergeConflictType.ITEM_ADDED -> {
                        // Item added: Add to order or skip
                        ResolutionOption(
                            label = formatString(stringResource(Res.string.basket_conflict_add_item), conflict.newQuantity.formatPrice(), conflict.unit),
                            selected = conflict.resolution == MergeResolution.USE_NEW,
                            onClick = { onResolve(MergeResolution.USE_NEW) }
                        )
                        ResolutionOption(
                            label = stringResource(Res.string.basket_conflict_skip_item),
                            selected = conflict.resolution == MergeResolution.KEEP_EXISTING,
                            onClick = { onResolve(MergeResolution.KEEP_EXISTING) }
                        )
                    }
                    MergeConflictType.ITEM_REMOVED -> {
                        // Item removed: Keep existing or remove
                        ResolutionOption(
                            label = formatString(stringResource(Res.string.basket_conflict_keep), conflict.existingQuantity.formatPrice(), conflict.unit),
                            selected = conflict.resolution == MergeResolution.KEEP_EXISTING,
                            onClick = { onResolve(MergeResolution.KEEP_EXISTING) }
                        )
                        ResolutionOption(
                            label = stringResource(Res.string.basket_conflict_remove_item),
                            selected = conflict.resolution == MergeResolution.USE_NEW,
                            onClick = { onResolve(MergeResolution.USE_NEW) }
                        )
                    }
                    MergeConflictType.QUANTITY_CHANGED -> {
                        // Quantity changed: Keep, Use New, or Add
                        ResolutionOption(
                            label = formatString(stringResource(Res.string.basket_conflict_keep), conflict.existingQuantity.formatPrice(), conflict.unit),
                            selected = conflict.resolution == MergeResolution.KEEP_EXISTING,
                            onClick = { onResolve(MergeResolution.KEEP_EXISTING) }
                        )
                        ResolutionOption(
                            label = formatString(stringResource(Res.string.basket_conflict_new), conflict.newQuantity.formatPrice(), conflict.unit),
                            selected = conflict.resolution == MergeResolution.USE_NEW,
                            onClick = { onResolve(MergeResolution.USE_NEW) }
                        )
                        ResolutionOption(
                            label = formatString(stringResource(Res.string.basket_conflict_add), (conflict.existingQuantity + conflict.newQuantity).formatPrice(), conflict.unit),
                            selected = conflict.resolution == MergeResolution.ADD,
                            onClick = { onResolve(MergeResolution.ADD) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Single resolution option button
 */
@Composable
private fun ResolutionOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    KitCard(
        KitCardSpec(
            "resolution-$label",
            tone = if (selected) CardTone.Primary else CardTone.Surface,
            raised = false,
            padding = CardPadding.Compact,
            clickLabel = label,
            selected = selected
        ),
        onAction = { if (it.part == PART_OPEN) onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            if (selected) {
                // Selection is conveyed by the option's semantics; icon is decorative
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ===== Draft Warning Dialog =====

/**
 * Dialog warning about unsaved draft basket when loading an order
 */
@Composable
fun DraftWarningDialog(
    draftItemCount: Int,
    onSaveAndContinue: () -> Unit,
    onDiscardAndContinue: () -> Unit,
    onCancel: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "draft-warning",
            title = stringResource(Res.string.basket_draft_warning_title),
            message = formatString(
                stringResource(Res.string.basket_draft_warning_message),
                draftItemCount.toString()
            ),
            confirm = ActionButtonSpec("save", stringResource(Res.string.basket_draft_save_continue)),
            others = listOf(
                ActionButtonSpec("cancel", stringResource(Res.string.basket_draft_cancel), ButtonVariant.Text),
                ActionButtonSpec("discard", stringResource(Res.string.basket_draft_discard_continue), ButtonVariant.Secondary),
            ),
        ),
        onAction = {
            when (it.part) {
                "save" -> onSaveAndContinue()
                "discard" -> onDiscardAndContinue()
                else -> onCancel()
            }
        }
    )
}

/**
 * What switching market does to the basket, before it is done.
 *
 * The buyer has already read a total, so a different stall's prices are shown as
 * a change they accept rather than applied underneath them. Each line names the
 * article and what it moves from and to, because "4 items changed" without the
 * figures is not something anyone can agree to.
 */
@Composable
internal fun PriceChangeDialog(
    pending: PendingSlotPriceChange,
    marketName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    KitDialog(
        KitDialogSpec(
            id = "price-change",
            title = stringResource(Res.string.price_change_title),
            message = formatString(stringResource(Res.string.price_change_body), pending.changes.size),
            confirm = ActionButtonSpec("confirm", stringResource(Res.string.price_change_confirm), ButtonVariant.Text),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "confirm") onConfirm() else onDismiss() }
    ) {
    if (marketName.isNotBlank()) {
        Text(
            text = marketName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xs)
    ) {
        items(pending.changes) { change ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = change.article.productName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatEuro(change.from.gross)} \u2192 ${formatEuro(change.to.gross)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (change.isIncrease) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
    }
}
