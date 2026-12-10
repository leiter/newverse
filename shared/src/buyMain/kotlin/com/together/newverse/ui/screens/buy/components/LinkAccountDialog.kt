package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.link_account_email
import newverse.shared.generated.resources.link_account_google
import newverse.shared.generated.resources.link_account_message
import newverse.shared.generated.resources.link_account_title
import org.jetbrains.compose.resources.stringResource

/**
 * Dialog offering options to link a guest account with a permanent account.
 * Provides Google and Email linking options.
 */
@Composable
fun LinkAccountDialog(
    onDismiss: () -> Unit,
    onLinkWithGoogle: () -> Unit,
    onLinkWithEmail: () -> Unit,
    isLinking: Boolean = false
) {
    // While linking, every answer is off and Back is ignored: the sign-in is under way.
    val state = if (isLinking) KitState.Loading else KitState.Ready
    KitDialog(
        KitDialogSpec(
            id = "link-account",
            title = stringResource(Res.string.link_account_title),
            message = stringResource(Res.string.link_account_message),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { action -> if (action.part == "cancel" || action.part == PART_DISMISS) onDismiss() },
        state = state,
    ) {
        val off = if (isLinking) KitState.Disabled else KitState.Ready
        ActionButton(
            ActionButtonSpec("google", stringResource(Res.string.link_account_google)),
            { onLinkWithGoogle() },
            modifier = Modifier.fillMaxWidth(),
            state = off,
        )
        ActionButton(
            ActionButtonSpec("email", stringResource(Res.string.link_account_email), ButtonVariant.Secondary),
            { onLinkWithEmail() },
            modifier = Modifier.fillMaxWidth(),
            state = off,
        )
    }
}
