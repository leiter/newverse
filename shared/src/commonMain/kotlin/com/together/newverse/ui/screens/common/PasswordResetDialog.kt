package com.together.newverse.ui.screens.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.PART_DISMISS
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.error_email_invalid
import newverse.shared.generated.resources.error_email_required
import newverse.shared.generated.resources.label_email
import newverse.shared.generated.resources.login_email_placeholder
import newverse.shared.generated.resources.password_reset_description
import newverse.shared.generated.resources.password_reset_send
import newverse.shared.generated.resources.password_reset_title
import org.jetbrains.compose.resources.stringResource

/**
 * Asks for the address to send a reset link to. Starts with [initialEmail], whatever
 * the login form held when it opened, and checks the address before [onSend].
 * Both login screens show it.
 */
@Composable
fun PasswordResetDialog(
    initialEmail: String,
    isLoading: Boolean,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var email by remember { mutableStateOf(initialEmail) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(Res.string.error_email_required)
    val invalid = stringResource(Res.string.error_email_invalid)

    KitDialog(
        KitDialogSpec(
            id = "password-reset",
            title = stringResource(Res.string.password_reset_title),
            confirm = ActionButtonSpec("send", stringResource(Res.string.password_reset_send)),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
            when (action.part) {
                "send" -> {
                    error = when {
                        email.isBlank() -> required
                        !email.contains("@") -> invalid
                        else -> null
                    }
                    if (error == null) onSend(email)
                }
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
        state = if (isLoading) KitState.Loading else KitState.Ready,
    ) {
        // Scrollable because the keyboard shrinks the dialog window: the field under
        // this line of explanation is otherwise clipped out of reach.
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(Res.string.password_reset_description))
            InputField(
                InputFieldSpec(
                    id = "reset-email",
                    label = stringResource(Res.string.label_email),
                    value = email,
                    kind = InputKind.Email,
                    placeholder = stringResource(Res.string.login_email_placeholder),
                    error = error,
                    ime = InputIme.Done,
                ),
                onAction = { if (it is KitAction.TextChange) { email = it.text; error = null } },
                state = if (isLoading) KitState.Disabled else KitState.Ready,
            )
        }
    }
}
