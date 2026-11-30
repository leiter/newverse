package com.together.newverse.ui.screens.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.together.newverse.util.keyboardPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.together.newverse.data.config.Platform
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.state.AuthScreenState
import com.together.newverse.ui.components.AppLogoMark
import com.together.newverse.ui.modifier.clearFocusOnTap
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_signing_in
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.button_continue_guest
import newverse.shared.generated.resources.button_sign_in
import newverse.shared.generated.resources.divider_or
import newverse.shared.generated.resources.error_email_invalid
import newverse.shared.generated.resources.error_email_required
import newverse.shared.generated.resources.error_password_length
import newverse.shared.generated.resources.error_password_required
import newverse.shared.generated.resources.label_email
import newverse.shared.generated.resources.label_password
import newverse.shared.generated.resources.login_apple_icon
import newverse.shared.generated.resources.login_email_placeholder
import newverse.shared.generated.resources.login_forgot_password
import newverse.shared.generated.resources.login_google_icon
import newverse.shared.generated.resources.login_no_account
import newverse.shared.generated.resources.login_password_placeholder
import newverse.shared.generated.resources.login_sign_in_apple
import newverse.shared.generated.resources.login_sign_in_google
import newverse.shared.generated.resources.login_sign_up_link
import newverse.shared.generated.resources.login_subtitle
import newverse.shared.generated.resources.login_success
import newverse.shared.generated.resources.login_title
import newverse.shared.generated.resources.password_reset_description
import newverse.shared.generated.resources.password_reset_send
import newverse.shared.generated.resources.password_reset_title
import newverse.shared.generated.resources.toggle_hide
import newverse.shared.generated.resources.toggle_show
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    authState: AuthScreenState = AuthScreenState(),
    onLogin: (email: String, password: String) -> Unit = { _, _ -> },
    onLoginWithGoogle: () -> Unit = {},
    onLoginWithTwitter: () -> Unit = {},
    onLoginWithApple: () -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
    onNavigateToRegister: () -> Unit = {},
    onRequestPasswordReset: (email: String) -> Unit = {},
    onShowPasswordResetDialog: () -> Unit = {},
    onHidePasswordResetDialog: () -> Unit = {}
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var resetEmail by remember { mutableStateOf("") }
    var resetEmailError by remember { mutableStateOf<String?>(null) }

    val errorEmailRequired = stringResource(Res.string.error_email_required)
    val errorEmailInvalid = stringResource(Res.string.error_email_invalid)
    val errorPasswordRequired = stringResource(Res.string.error_password_required)
    val errorPasswordLength = stringResource(Res.string.error_password_length)
    val signingInLabel = stringResource(Res.string.a11y_signing_in)

    // Validate email format
    fun validateEmail(): Boolean {
        emailError = when {
            email.isBlank() -> errorEmailRequired
            !email.contains("@") -> errorEmailInvalid
            else -> null
        }
        return emailError == null
    }

    // Validate password
    fun validatePassword(): Boolean {
        passwordError = when {
            password.isBlank() -> errorPasswordRequired
            password.length < 6 -> errorPasswordLength
            else -> null
        }
        return passwordError == null
    }

    Surface(
        // Rendered outside the scaffold, so it carries its own tap-to-dismiss. On an
        // iPad there is no system back button to put the keyboard away with.
        modifier = Modifier.fillMaxSize().clearFocusOnTap(),
        color = MaterialTheme.colorScheme.background
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            // Shrinks the scroll viewport by the keyboard, so the password field
            // and the buttons under it can be scrolled up into view.
            .keyboardPadding()
            .padding(24.dp)
            .constrainedContentWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppLogoMark(modifier = Modifier.padding(bottom = 32.dp))

        Text(
            text = stringResource(Res.string.login_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )

        Text(
            text = stringResource(Res.string.login_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
        )

        // Error Message Display
        authState.error?.let { errorMessage ->
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Email Field
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                emailError = null
            },
            label = { Text(stringResource(Res.string.label_email)) },
            placeholder = { Text(stringResource(Res.string.login_email_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !authState.isLoading,
            isError = emailError != null,
            supportingText = emailError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Password Field
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                passwordError = null
            },
            label = { Text(stringResource(Res.string.label_password)) },
            placeholder = { Text(stringResource(Res.string.login_password_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            enabled = !authState.isLoading,
            isError = passwordError != null,
            supportingText = passwordError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                TextButton(
                    onClick = { passwordVisible = !passwordVisible },
                    enabled = !authState.isLoading
                ) {
                    Text(if (passwordVisible) stringResource(Res.string.toggle_hide) else stringResource(Res.string.toggle_show))
                }
            }
        )

        // Forgot Password Link
        TextButton(
            onClick = {
                resetEmail = email // Pre-fill with entered email
                resetEmailError = null
                onShowPasswordResetDialog()
            },
            modifier = Modifier
                .align(Alignment.End)
                .padding(top = 8.dp),
            enabled = !authState.isLoading
        ) {
            Text(stringResource(Res.string.login_forgot_password))
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Sign In Button
        Button(
            onClick = {
                val emailValid = validateEmail()
                val passwordValid = validatePassword()

                if (emailValid && passwordValid) {
                    onLogin(email, password)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .then(
                    if (authState.isLoading) {
                        Modifier.semantics {
                            contentDescription = signingInLabel
                            liveRegion = LiveRegionMode.Polite
                        }
                    } else {
                        Modifier
                    }
                ),
            enabled = !authState.isLoading
        ) {
            if (authState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(stringResource(Res.string.button_sign_in), style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Divider with "OR"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(Res.string.divider_or),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Google Sign-In Button
        OutlinedButton(
            onClick = onLoginWithGoogle,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !authState.isLoading,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            // Google logo placeholder
            Text(
                text = stringResource(Res.string.login_google_icon),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .clearAndSetSemantics { }
            )
            Text(stringResource(Res.string.login_sign_in_google), style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(12.dp))

//        // Twitter Sign-In Button
//        OutlinedButton(
//            onClick = onLoginWithTwitter,
//            modifier = Modifier
//                .fillMaxWidth()
//                .height(56.dp),
//            enabled = !authState.isLoading,
//            colors = ButtonDefaults.outlinedButtonColors(
//                containerColor = MaterialTheme.colorScheme.surface
//            )
//        ) {
//            // Twitter logo placeholder
//            Text(
//                text = stringResource(Res.string.login_twitter_icon),
//                style = MaterialTheme.typography.titleLarge,
//                color = MaterialTheme.colorScheme.primary,
//                modifier = Modifier.padding(end = 12.dp)
//            )
//            Text(stringResource(Res.string.login_sign_in_twitter), style = MaterialTheme.typography.labelLarge)
//        }

        // Apple Sign-In Button (iOS only)
        if (Platform.getCurrentPlatform() == Platform.IOS) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onLoginWithApple,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = !authState.isLoading,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                // Apple logo
                Text(
                    text = stringResource(Res.string.login_apple_icon),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .clearAndSetSemantics { }
                )
                Text(stringResource(Res.string.login_sign_in_apple), style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Continue as Guest Button
        OutlinedButton(
            onClick = onContinueAsGuest,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !authState.isLoading,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Text(stringResource(Res.string.button_continue_guest), style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Sign Up Link
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.login_no_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onNavigateToRegister,
                enabled = !authState.isLoading
            ) {
                Text(stringResource(Res.string.login_sign_up_link))
            }
        }

        // Success Message (if needed)
        if (authState.isSuccess) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(Res.string.login_success),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
    }

    // Password Reset Dialog
    if (authState.showPasswordResetDialog) {
        AlertDialog(
            onDismissRequest = { onHidePasswordResetDialog() },
            title = {
                Text(
                    text = stringResource(Res.string.password_reset_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                // Scrollable because the keyboard shrinks the dialog window: the
                // field under this line of explanation is otherwise clipped out
                // of reach. Same guard the other input dialogs here carry.
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(Res.string.password_reset_description),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = {
                            resetEmail = it
                            resetEmailError = null
                        },
                        label = { Text(stringResource(Res.string.label_email)) },
                        placeholder = { Text(stringResource(Res.string.login_email_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !authState.isLoading,
                        isError = resetEmailError != null,
                        supportingText = resetEmailError?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // Validate email
                        resetEmailError = when {
                            resetEmail.isBlank() -> errorEmailRequired
                            !resetEmail.contains("@") -> errorEmailInvalid
                            else -> null
                        }
                        if (resetEmailError == null) {
                            onRequestPasswordReset(resetEmail)
                        }
                    },
                    enabled = !authState.isLoading
                ) {
                    if (authState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(Res.string.password_reset_send))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onHidePasswordResetDialog() },
                    enabled = !authState.isLoading
                ) {
                    Text(stringResource(Res.string.button_cancel))
                }
            }
        )
    }
}


