package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_deleting_account
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.delete_account_apple_notice
import newverse.shared.generated.resources.delete_account_confirm
import newverse.shared.generated.resources.delete_account_message
import newverse.shared.generated.resources.delete_account_title
import org.jetbrains.compose.resources.stringResource

/**
 * Confirmation dialog shown when a user attempts to delete their account.
 * Warns about data deletion and order cancellation.
 *
 * @param requiresAppleConfirmation when true, deletion will present Apple's
 *   sign-in sheet - the re-authorisation needed to revoke the Sign in with
 *   Apple token. Announcing it here keeps the sheet from arriving unexplained
 *   after the user has already confirmed.
 */
@Composable
fun DeleteAccountDialog(
    isLoading: Boolean = false,
    requiresAppleConfirmation: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "delete-account",
            title = stringResource(Res.string.delete_account_title),
            message = stringResource(Res.string.delete_account_message),
            confirm = ActionButtonSpec("delete", stringResource(Res.string.delete_account_confirm), ButtonVariant.NegativeSecondary),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            icon = IconRef("warning"),
            iconTone = KitTone.Negative,
        ),
        onAction = { action ->
            when (action.part) {
                "delete" -> onConfirm()
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
        // Loading: the delete button spins, Cancel and Back are off.
        state = if (isLoading) KitState.Loading else KitState.Ready,
    ) {
        if (requiresAppleConfirmation) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = stringResource(Res.string.delete_account_apple_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(AppTheme.dimens.spacing.m)
                )
            }
        }
        // Said as it starts, so a screen reader hears why nothing answers now.
        if (isLoading) {
            Text(
                text = stringResource(Res.string.a11y_deleting_account) + " …",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}
