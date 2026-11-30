package com.together.newverse.ui.screens.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.state.AuthScreenState
import com.together.newverse.ui.components.AppLogoMark
import com.together.newverse.util.keyboardPadding
import com.together.newverse.ui.modifier.clearFocusOnTap
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    authState: AuthScreenState = AuthScreenState(),
    onRegister: (email: String, password: String, name: String) -> Unit = { _, _, _ -> },
    onNavigateToLogin: () -> Unit = {}
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var acceptTerms by remember { mutableStateOf(false) }

    // Validation error states
    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }

    val errorNameRequired = stringResource(Res.string.error_name_required)
    val errorNameLength = stringResource(Res.string.error_name_length)
    val errorEmailRequired = stringResource(Res.string.error_email_required)
    val errorEmailInvalid = stringResource(Res.string.error_email_invalid)
    val errorPasswordRequired = stringResource(Res.string.error_password_required)
    val errorPasswordLength = stringResource(Res.string.error_password_length)
    val errorPasswordNoNumber = stringResource(Res.string.error_password_no_number)
    val errorPasswordNoLetter = stringResource(Res.string.error_password_no_letter)
    val errorConfirmPassword = stringResource(Res.string.error_confirm_password)
    val errorPasswordsMismatch = stringResource(Res.string.error_passwords_mismatch)
    val errorTermsRequired = stringResource(Res.string.error_terms_required)
    val creatingAccountLabel = stringResource(Res.string.a11y_creating_account)

    // Validation functions
    fun validateName(): Boolean {
        nameError = when {
            name.isBlank() -> errorNameRequired
            name.length < 2 -> errorNameLength
            else -> null
        }
        return nameError == null
    }

    fun validateEmail(): Boolean {
        emailError = when {
            email.isBlank() -> errorEmailRequired
            !email.contains("@") || !email.contains(".") -> errorEmailInvalid
            else -> null
        }
        return emailError == null
    }

    fun validatePassword(): Boolean {
        passwordError = when {
            password.isBlank() -> errorPasswordRequired
            password.length < 6 -> errorPasswordLength
            !password.any { it.isDigit() } -> errorPasswordNoNumber
            !password.any { it.isLetter() } -> errorPasswordNoLetter
            else -> null
        }
        return passwordError == null
    }

    fun validateConfirmPassword(): Boolean {
        confirmPasswordError = when {
            confirmPassword.isBlank() -> errorConfirmPassword
            confirmPassword != password -> errorPasswordsMismatch
            else -> null
        }
        return confirmPasswordError == null
    }

    fun validateTerms(): Boolean {
        termsError = if (!acceptTerms) errorTermsRequired else null
        return termsError == null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Outside the scaffold, so it brings its own tap-to-dismiss; an iPad has
            // no system back button to put the keyboard away with.
            .clearFocusOnTap()
            .padding(paddingValues)
            // consumeWindowInsets first, so the navigation bar inset already in
            // paddingValues is not charged twice against the keyboard.
            .consumeWindowInsets(paddingValues)
            .keyboardPadding()
            .padding(horizontal = 24.dp)
            .constrainedContentWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppLogoMark(
            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
            width = 150.dp
        )

        Text(
            text = stringResource(Res.string.register_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )

        Text(
            text = stringResource(Res.string.register_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )

        // Name Field
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = null
            },
            label = { Text(stringResource(Res.string.label_full_name)) },
            placeholder = { Text(stringResource(Res.string.register_name_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !authState.isLoading,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Email Field
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                emailError = null
            },
            label = { Text(stringResource(Res.string.label_email)) },
            placeholder = { Text(stringResource(Res.string.register_email_placeholder)) },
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
                // Also clear confirm password error if passwords now match
                if (confirmPassword == it) {
                    confirmPasswordError = null
                }
            },
            label = { Text(stringResource(Res.string.label_password)) },
            placeholder = { Text(stringResource(Res.string.register_password_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            enabled = !authState.isLoading,
            isError = passwordError != null,
            supportingText = passwordError?.let { { Text(it) } } ?: {
                Text(stringResource(Res.string.register_password_hint), style = MaterialTheme.typography.bodySmall)
            },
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

        Spacer(modifier = Modifier.height(16.dp))

        // Confirm Password Field
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                confirmPasswordError = null
            },
            label = { Text(stringResource(Res.string.register_confirm_password)) },
            placeholder = { Text(stringResource(Res.string.register_confirm_password_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            enabled = !authState.isLoading,
            isError = confirmPasswordError != null,
            supportingText = confirmPasswordError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                if (confirmPassword.isNotEmpty() && confirmPassword == password) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = stringResource(Res.string.register_password_match_desc),
                        tint = MaterialTheme.colorScheme.primary
                    )
                } else {
                    TextButton(
                        onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                        enabled = !authState.isLoading
                    ) {
                        Text(if (confirmPasswordVisible) stringResource(Res.string.toggle_hide) else stringResource(Res.string.toggle_show))
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Terms and Conditions Checkbox — one toggle node so the label and the
        // checked state are announced together.
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = acceptTerms,
                        enabled = !authState.isLoading,
                        role = Role.Checkbox,
                        onValueChange = {
                            acceptTerms = it
                            termsError = null
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acceptTerms,
                    onCheckedChange = null,
                    enabled = !authState.isLoading,
                    modifier = Modifier.clearAndSetSemantics { }
                )
                Text(
                    text = stringResource(Res.string.register_terms_agreement),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            if (termsError != null) {
                Text(
                    text = termsError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Sign Up Button
        Button(
            onClick = {
                val nameValid = validateName()
                val emailValid = validateEmail()
                val passwordValid = validatePassword()
                val confirmPasswordValid = validateConfirmPassword()
                val termsValid = validateTerms()

                if (nameValid && emailValid && passwordValid && confirmPasswordValid && termsValid) {
                    onRegister(email, password, name)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .then(
                    if (authState.isLoading) {
                        Modifier.semantics {
                            contentDescription = creatingAccountLabel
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
                Text(stringResource(Res.string.button_sign_up), style = MaterialTheme.typography.labelLarge)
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

        // Sign In Link
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.register_already_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onNavigateToLogin,
                enabled = !authState.isLoading
            ) {
                Text(stringResource(Res.string.register_sign_in_link))
            }
        }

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
        }

        // Success Message
        if (authState.isSuccess) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.register_success),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(Res.string.register_verify_email),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
    }
}