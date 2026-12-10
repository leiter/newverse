package com.together.newverse.ui.screens.common

import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconAction
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitState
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
                    IconAction(
                        IconActionSpec("back", IconRef("back"), stringResource(Res.string.back)),
                        { onNavigateToLogin() },
                    )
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
        InputField(
            InputFieldSpec(
                id = "name",
                label = stringResource(Res.string.label_full_name),
                value = name,
                kind = InputKind.Name,
                placeholder = stringResource(Res.string.register_name_placeholder),
                error = nameError,
                ime = InputIme.Next,
            ),
            onAction = { if (it is KitAction.TextChange) { name = it.text; nameError = null } },
            state = if (authState.isLoading) KitState.Disabled else KitState.Ready,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Email Field
        InputField(
            InputFieldSpec(
                id = "email",
                label = stringResource(Res.string.label_email),
                value = email,
                kind = InputKind.Email,
                placeholder = stringResource(Res.string.register_email_placeholder),
                error = emailError,
                ime = InputIme.Next,
            ),
            onAction = { if (it is KitAction.TextChange) { email = it.text; emailError = null } },
            state = if (authState.isLoading) KitState.Disabled else KitState.Ready,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Password Field
        InputField(
            InputFieldSpec(
                id = "password",
                label = stringResource(Res.string.label_password),
                value = password,
                kind = InputKind.Password,
                placeholder = stringResource(Res.string.register_password_placeholder),
                error = passwordError,
                supporting = stringResource(Res.string.register_password_hint),
                ime = InputIme.Next,
            ),
            onAction = { if (it is KitAction.TextChange) { password = it.text; passwordError = null; if (confirmPassword == it.text) confirmPasswordError = null } },
            state = if (authState.isLoading) KitState.Disabled else KitState.Ready,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Confirm Password Field
        InputField(
            InputFieldSpec(
                id = "confirm-password",
                label = stringResource(Res.string.register_confirm_password),
                value = confirmPassword,
                kind = InputKind.Password,
                placeholder = stringResource(Res.string.register_confirm_password_placeholder),
                error = confirmPasswordError,
                // Said in words, not only by a tick, so it is heard as well as seen.
                supporting = if (confirmPassword.isNotEmpty() && confirmPassword == password) stringResource(Res.string.register_password_match_desc) else null,
                ime = InputIme.Done,
            ),
            onAction = { if (it is KitAction.TextChange) { confirmPassword = it.text; confirmPasswordError = null } },
            state = if (authState.isLoading) KitState.Disabled else KitState.Ready,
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
            ActionButton(
                ActionButtonSpec("register-sign-in-link", stringResource(Res.string.register_sign_in_link), ButtonVariant.Text),
                { onNavigateToLogin() },
                state = if (authState.isLoading) KitState.Disabled else KitState.Ready,
            )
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