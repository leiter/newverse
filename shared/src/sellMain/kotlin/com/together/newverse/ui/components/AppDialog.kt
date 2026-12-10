package com.together.newverse.ui.components

import androidx.compose.runtime.Composable
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.state.DialogState
import com.together.newverse.ui.state.localizedCancelLabel
import com.together.newverse.ui.state.localizedConfirmLabel
import com.together.newverse.ui.state.localizedDismissLabel
import com.together.newverse.ui.state.localizedRetryLabel
import com.together.newverse.ui.state.localizedTitle

/**
 * The seller app's [DialogState], drawn as a [KitDialog]. The answer that confirms
 * (or retries) calls [onConfirm], or closes when there is none; every other answer
 * and a tap outside close it.
 */
@Composable
fun AppDialog(
    dialog: DialogState?,
    onDismiss: () -> Unit,
    onConfirm: (() -> Unit)? = null
) {
    val spec = when (dialog) {
        is DialogState.Confirmation -> KitDialogSpec(
            id = "confirmation",
            title = dialog.title,
            message = dialog.message,
            confirm = ActionButtonSpec("confirm", dialog.localizedConfirmLabel(), ButtonVariant.Text),
            others = listOf(ActionButtonSpec("cancel", dialog.localizedCancelLabel(), ButtonVariant.Text)),
        )
        is DialogState.Information -> KitDialogSpec(
            id = "information",
            title = dialog.title,
            message = dialog.message,
            confirm = ActionButtonSpec("dismiss-ok", dialog.localizedDismissLabel(), ButtonVariant.Text),
        )
        is DialogState.Error -> KitDialogSpec(
            id = "error",
            title = dialog.localizedTitle(),
            message = dialog.message,
            confirm = ActionButtonSpec("confirm", dialog.localizedRetryLabel(), ButtonVariant.Text),
            others = listOf(ActionButtonSpec("cancel", dialog.localizedDismissLabel(), ButtonVariant.Text)),
        )
        // Not used in the seller app.
        is DialogState.DraftBasketWarning, null -> return
    }
    KitDialog(
        spec,
        onAction = { if (it.part == "confirm") onConfirm?.invoke() ?: onDismiss() else onDismiss() },
    )
}
