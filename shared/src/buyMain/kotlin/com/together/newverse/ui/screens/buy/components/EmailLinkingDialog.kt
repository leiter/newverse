package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import newverse.shared.generated.resources.a11y_reason_fill_form
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.error_confirm_password
import newverse.shared.generated.resources.error_email_invalid
import newverse.shared.generated.resources.error_password_length
import newverse.shared.generated.resources.error_password_no_letter
import newverse.shared.generated.resources.error_password_no_number
import newverse.shared.generated.resources.error_passwords_mismatch
import newverse.shared.generated.resources.label_email
import newverse.shared.generated.resources.label_password
import newverse.shared.generated.resources.link_email_dialog_confirm
import newverse.shared.generated.resources.link_email_dialog_message
import newverse.shared.generated.resources.link_email_dialog_title
import newverse.shared.generated.resources.register_confirm_password
import newverse.shared.generated.resources.register_password_hint
import newverse.shared.generated.resources.register_password_match_desc
import org.jetbrains.compose.resources.stringResource

/**
 * Dialog for linking a guest account with email and password credentials.
 * Includes validation for email format and password requirements.
 */
@Composable
fun EmailLinkingDialog(
    email: String,
    password: String,
    confirmPassword: String,
    error: String?,
    isLinking: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {

    // Validation error messages
    val errorEmailInvalid = stringResource(Res.string.error_email_invalid)
    val errorPasswordLength = stringResource(Res.string.error_password_length)
    val errorPasswordNoNumber = stringResource(Res.string.error_password_no_number)
    val errorPasswordNoLetter = stringResource(Res.string.error_password_no_letter)
    stringResource(Res.string.error_confirm_password)
    val errorPasswordsMismatch = stringResource(Res.string.error_passwords_mismatch)

    // Local validation state
    var emailError by remember(email) { mutableStateOf<String?>(null) }
    var passwordError by remember(password) { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember(confirmPassword) { mutableStateOf<String?>(null) }

    // Validation functions
    fun validateEmail(): Boolean {
        emailError = when {
            email.isBlank() -> null // Don't show error for empty field until submit
            !email.contains("@") || !email.contains(".") -> errorEmailInvalid
            else -> null
        }
        return email.isNotBlank() && email.contains("@") && email.contains(".")
    }

    fun validatePassword(): Boolean {
        passwordError = when {
            password.isBlank() -> null // Don't show error for empty field until submit
            password.length < 6 -> errorPasswordLength
            !password.any { it.isDigit() } -> errorPasswordNoNumber
            !password.any { it.isLetter() } -> errorPasswordNoLetter
            else -> null
        }
        return password.length >= 6 && password.any { it.isDigit() } && password.any { it.isLetter() }
    }

    fun validateConfirmPassword(): Boolean {
        confirmPasswordError = when {
            confirmPassword.isBlank() -> null // Don't show error for empty field until submit
            confirmPassword != password -> errorPasswordsMismatch
            else -> null
        }
        return confirmPassword.isNotBlank() && confirmPassword == password
    }

    // Check if form is valid for enabling submit button
    val isFormValid = email.isNotBlank() &&
            email.contains("@") && email.contains(".") &&
            password.length >= 6 &&
            password.any { it.isDigit() } &&
            password.any { it.isLetter() } &&
            confirmPassword == password

    // Track if any field has focus (keyboard is likely showing)
    var anyFieldHasFocus by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    KitDialog(
        KitDialogSpec(
            id = "email-linking",
            title = stringResource(Res.string.link_email_dialog_title),
            confirm = ActionButtonSpec(
                "link",
                stringResource(Res.string.link_email_dialog_confirm),
                disabledReason = stringResource(Res.string.a11y_reason_fill_form),
            ),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
            when (action.part) {
                // Validated again on the tap, which is what puts each field's message up.
                "link" -> if (validateEmail() and validatePassword() and validateConfirmPassword()) onConfirm()
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
        // Loading: the button spins and says so, Cancel and Back are off.
        state = when {
            isLinking -> KitState.Loading
            !isFormValid -> KitState.Disabled
            else -> KitState.Ready
        },
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 400.dp)
                .verticalScroll(scrollState)
        ) {
            // Hide description when keyboard is showing to save space
            AnimatedVisibility(visible = !anyFieldHasFocus) {
                Column {
                    Text(
                        text = stringResource(Res.string.link_email_dialog_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // A focused field means the keyboard is likely up; the description goes.
            val fieldState = if (isLinking) KitState.Disabled else KitState.Ready
            InputField(
                InputFieldSpec(
                    id = "email",
                    label = stringResource(Res.string.label_email),
                    value = email,
                    kind = InputKind.Email,
                    error = emailError,
                    ime = InputIme.Next,
                ),
                onAction = {
                    when (it) {
                        is KitAction.TextChange -> { onEmailChange(it.text); emailError = null }
                        is KitAction.Focus -> if (it.focused) anyFieldHasFocus = true
                        else -> {}
                    }
                },
                state = fieldState,
            )

            Spacer(modifier = Modifier.height(12.dp))

            InputField(
                InputFieldSpec(
                    id = "password",
                    label = stringResource(Res.string.label_password),
                    value = password,
                    kind = InputKind.Password,
                    error = passwordError,
                    supporting = stringResource(Res.string.register_password_hint),
                    ime = InputIme.Next,
                ),
                onAction = {
                    when (it) {
                        is KitAction.TextChange -> {
                            onPasswordChange(it.text)
                            passwordError = null
                            // Also clear confirm password error if passwords now match
                            if (confirmPassword == it.text) confirmPasswordError = null
                        }
                        is KitAction.Focus -> if (it.focused) anyFieldHasFocus = true
                        else -> {}
                    }
                },
                state = fieldState,
            )

            Spacer(modifier = Modifier.height(12.dp))

            InputField(
                InputFieldSpec(
                    id = "confirm-password",
                    label = stringResource(Res.string.register_confirm_password),
                    value = confirmPassword,
                    kind = InputKind.Password,
                    error = confirmPasswordError,
                    // Said in words, not only by a tick, so it is heard as well as seen.
                    supporting = if (confirmPassword.isNotEmpty() && confirmPassword == password) {
                        stringResource(Res.string.register_password_match_desc)
                    } else null,
                    ime = InputIme.Done,
                ),
                onAction = {
                    when (it) {
                        is KitAction.TextChange -> { onConfirmPasswordChange(it.text); confirmPasswordError = null }
                        is KitAction.Focus -> if (it.focused) anyFieldHasFocus = true
                        else -> {}
                    }
                },
                state = fieldState,
            )

            // Server error display
            if (error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }
    }
}
