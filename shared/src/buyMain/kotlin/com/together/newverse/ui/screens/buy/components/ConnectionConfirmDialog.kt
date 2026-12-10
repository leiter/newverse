package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.together.newverse.ui.state.ConnectionConfirmation
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.invitation_accept
import newverse.shared.generated.resources.invitation_confirm_message
import newverse.shared.generated.resources.invitation_confirm_title
import newverse.shared.generated.resources.button_cancel
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConnectionConfirmDialog(
    confirmation: ConnectionConfirmation,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "connection-confirm",
            title = stringResource(Res.string.invitation_confirm_title),
            message = stringResource(Res.string.invitation_confirm_message, confirmation.sellerDisplayName),
            confirm = ActionButtonSpec("accept", stringResource(Res.string.invitation_accept)),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
            when (action.part) {
                "accept" -> onConfirm()
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
    )
}
