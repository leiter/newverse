package com.together.newverse.ui.screens.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.together.newverse.util.keyboardPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.state.AuthScreenState
import com.together.newverse.ui.components.AppLogoMark
import com.together.newverse.ui.modifier.clearFocusOnTap
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_signing_in
import newverse.shared.generated.resources.button_sign_in
import newverse.shared.generated.resources.divider_or
import newverse.shared.generated.resources.error_email_invalid
import newverse.shared.generated.resources.error_email_required
import newverse.shared.generated.resources.error_password_length
import newverse.shared.generated.resources.error_password_required
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.label_email
import newverse.shared.generated.resources.label_password
import newverse.shared.generated.resources.login_email_placeholder
import newverse.shared.generated.resources.login_forgot_password
import newverse.shared.generated.resources.login_password_placeholder
import newverse.shared.generated.resources.login_sign_in_google
import newverse.shared.generated.resources.password_reset_description
import newverse.shared.generated.resources.password_reset_send
import newverse.shared.generated.resources.password_reset_title
import newverse.shared.generated.resources.seller_login_account_required
import newverse.shared.generated.resources.seller_login_secure
import newverse.shared.generated.resources.seller_login_subtitle
import newverse.shared.generated.resources.seller_login_title
import org.jetbrains.compose.resources.stringResource

/**
 * Forced Login Screen for Seller Flavor
 *
 * A visually appealing full-screen login screen that MUST be completed
 * before accessing the seller app. No guest/skip option.
 *
 * Features:
 * - Modern gradient background
 * - App branding with logo
 * - Clear messaging about seller requirements
 * - Email/password login
 * - Google Sign-In
 * - Form validation
 * - Loading states
 * - No escape/skip option
 */
@Composable
fun ForcedLoginScreen(
    authState: AuthScreenState = AuthScreenState(),
    onLogin: (email: String, password: String) -> Unit = { _, _ -> },
    onLoginWithGoogle: () -> Unit = {},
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

    // Use authState.isLoading from the ViewModel
    val isLoading = authState.isLoading

    // Animated scale for logo
    val logoScale by animateFloatAsState(
        targetValue = if (isLoading) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
    )

    // String resources for validation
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

    // Handle login button click
    fun handleLogin() {
        val emailValid = validateEmail()
        val passwordValid = validatePassword()

        if (emailValid && passwordValid) {
            onLogin(email, password)
        }
    }

    // Gradient background
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Outside the scaffold, so it brings its own tap-to-dismiss; an iPad has
            // no system back button to put the keyboard away with.
            .clearFocusOnTap()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Before verticalScroll, so it shrinks the viewport the fields
                // are scrolled inside rather than riding along with them.
                .keyboardPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .constrainedContentWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(0.2f))

            // Logo/Branding Section. The entry animation stays on the mark itself:
            // the circle it used to sit in held an emoji placeholder, and a tinted
            // mark needs no plate behind it.
            AppLogoMark(modifier = Modifier.scale(logoScale))

            Spacer(modifier = Modifier.height(32.dp))

            // Welcome Message
            Text(
                text = stringResource(Res.string.seller_login_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.seller_login_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Login Form Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Email Field
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            emailError = null
                        },
                        label = { Text(stringResource(Res.string.label_email)) },
                        placeholder = { Text(stringResource(Res.string.login_email_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = emailError != null,
                        supportingText = emailError?.let { { Text(it) } },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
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
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            // Password visibility toggle (icons need to be imported)
                            // TODO: Add visibility toggle icons
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (passwordVisible)
                            VisualTransformation.None
                        else
                            PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = passwordError != null,
                        supportingText = passwordError?.let { { Text(it) } },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    )

                    // Forgot Password Link
                    TextButton(
                        onClick = {
                            resetEmail = email // Pre-fill with entered email
                            resetEmailError = null
                            onShowPasswordResetDialog()
                        },
                        modifier = Modifier.align(Alignment.End),
                        enabled = !isLoading
                    ) {
                        Text(stringResource(Res.string.login_forgot_password))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Sign In Button
                    Button(
                        onClick = { handleLogin() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .then(
                                if (isLoading) {
                                    Modifier.semantics {
                                        contentDescription = signingInLabel
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(Res.string.button_sign_in),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Divider with "ODER"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.divider_or),
                            modifier = Modifier.padding(horizontal = 16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Google Sign-In Button
                    OutlinedButton(
                        onClick = onLoginWithGoogle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Google icon placeholder (you can replace with actual icon)
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(
                                        Color(0xFFDB4437),
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(Res.string.login_sign_in_google),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    // Error Message Display
                    if (authState.error != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = authState.error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.3f))

            // Security/Info Footer
            AnimatedVisibility(
                visible = !isLoading,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(0.7f)
                        .semantics(mergeDescendants = true) { }
                ) {
                    Text(
                        text = stringResource(Res.string.seller_login_secure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.seller_login_account_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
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
