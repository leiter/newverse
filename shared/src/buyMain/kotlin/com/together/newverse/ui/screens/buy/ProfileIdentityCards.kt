package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.HeaderSize
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.SectionHeader
import com.together.newverse.ui.kit.SectionHeaderSpec
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.state.AuthProvider
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_state_collapsed
import newverse.shared.generated.resources.a11y_state_expanded
import newverse.shared.generated.resources.a11y_toggle_address
import newverse.shared.generated.resources.auth_provider_anonymous
import newverse.shared.generated.resources.auth_provider_apple
import newverse.shared.generated.resources.auth_provider_email
import newverse.shared.generated.resources.auth_provider_google
import newverse.shared.generated.resources.auth_provider_twitter
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.button_edit
import newverse.shared.generated.resources.button_save
import newverse.shared.generated.resources.error_email_format
import newverse.shared.generated.resources.error_phone_format
import newverse.shared.generated.resources.error_phone_invalid_chars
import newverse.shared.generated.resources.label_display_name
import newverse.shared.generated.resources.label_email
import newverse.shared.generated.resources.label_house_number
import newverse.shared.generated.resources.label_phone
import newverse.shared.generated.resources.label_street
import newverse.shared.generated.resources.profile_address_for_delivery
import newverse.shared.generated.resources.profile_picture
import newverse.shared.generated.resources.profile_verified
import newverse.shared.generated.resources.section_personal_info
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.icon
import org.jetbrains.compose.resources.stringResource

// Who the buyer is: the header with sign-in state, and the personal details form.

@Composable
internal fun ProfileHeaderCard(
    displayName: String,
    email: String,
    photoUrl: String?,
    isVerified: Boolean,
    authProvider: AuthProvider = AuthProvider.ANONYMOUS,
    authProviders: List<AuthProvider> = emptyList()
) {
    // One per linked provider; falls back to the single resolved provider while
    // the list is still loading.
    val badges = authProviders.ifEmpty { listOf(authProvider) }

    // The whole card is read as a single node: name, verification, email, providers.
    val verifiedLabel = stringResource(Res.string.profile_verified)
    val providerLabels = badges.map { authProviderLabel(it) }
    val headerSummary = buildString {
        append(displayName)
        if (isVerified) {
            append(", ")
            append(verifiedLabel)
        }
        append(", ")
        append(email)
        if (providerLabels.isNotEmpty()) {
            append(", ")
            append(providerLabels.joinToString(", "))
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Inside the Card, never on it. animateContentSize clips to its own
                // bounds, and a card's elevation shadow is drawn *outside* them: put
                // it on the Card and the shadow is cut to a rectangle, so all that
                // survives is the wedge between the square bounds and the rounded
                // corner -- two grey crescents at the bottom corners, where Material
                // casts the shadow hardest. The card still grows and shrinks with its
                // content, because the Card measures this Box. Same placement as the
                // other three cards on this screen.
                .animateContentSize(animationSpec = spring())
                .clearAndSetSemantics { contentDescription = headerSummary }
        ) {
            // Background pattern
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Profile Picture
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .size(100.dp)
                        .border(4.dp, MaterialTheme.colorScheme.surface, CircleShape)
                ) {
                    if (!photoUrl.isNullOrEmpty()) {
                        // Use Coil AsyncImage to load profile picture
                        coil3.compose.AsyncImage(
                            model = photoUrl,
                            contentDescription = stringResource(Res.string.profile_picture),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        // Fallback to icon if no photo
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Name and verification badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isVerified) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = stringResource(Res.string.profile_verified),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Text(
                    text = email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Auth status badges - one per linked provider. An account can be
                // backed by several (Apple plus a password, say).
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    badges.forEach { provider -> AuthProviderBadge(provider) }
                }
            }
        }
    }
}

@Composable
internal fun PersonalInfoCard(
    displayName: String,
    email: String,
    phone: String,
    street: String,
    houseNumber: String,
    isEditing: Boolean,
    isSubmitting: Boolean = false,
    emailError: String? = null,
    phoneError: String? = null,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onStreetChange: (String) -> Unit,
    onHouseNumberChange: (String) -> Unit,
    onEditClick: () -> Unit,
    onSaveClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    var isAddressExpanded by remember { mutableStateOf(false) }

    // Validation states - use ProfileValidation for real-time validation
    val isEmailValid = ProfileValidation.isValidEmail(email)
    val hasValidPhoneCharacters = ProfileValidation.hasValidPhoneChars(phone)
    val isPhoneValid = hasValidPhoneCharacters && ProfileValidation.isValidPhoneNumber(phone)
    val canSave = isEmailValid && isPhoneValid && !isSubmitting

    // Error messages from FormState or computed
    val emailErrorMessage = stringResource(Res.string.error_email_format)
    val phoneFormatErrorMessage = stringResource(Res.string.error_phone_format)
    val phoneCharsErrorMessage = stringResource(Res.string.error_phone_invalid_chars)

    // Map error keys to localized messages
    val resolvedEmailError = when {
        emailError != null -> emailErrorMessage
        !isEmailValid -> emailErrorMessage
        else -> null
    }
    val resolvedPhoneError = when {
        phoneError == "phone_invalid_chars" -> phoneCharsErrorMessage
        phoneError == "phone_format" -> phoneFormatErrorMessage
        !hasValidPhoneCharacters -> phoneCharsErrorMessage
        !isPhoneValid -> phoneFormatErrorMessage
        else -> null
    }

    // Accessibility labels for the expand/collapse header
    val toggleAddressLabel = stringResource(Res.string.a11y_toggle_address)
    val addressState = stringResource(
        if (isAddressExpanded) Res.string.a11y_state_expanded else Res.string.a11y_state_collapsed
    )

    KitCard(KitCardSpec("personal"), onAction = {}) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Header with Edit Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    SectionHeaderSpec(
                        id = "person",
                        title = stringResource(Res.string.section_personal_info),
                        icon = IconRef("person"),
                        tone = KitTone.Primary,
                        size = HeaderSize.Medium,
                    ),
                    modifier = Modifier
                        .weight(0.7f)
                        .clickable(
                            onClickLabel = toggleAddressLabel,
                            role = Role.Button
                        ) { isAddressExpanded = !isAddressExpanded }
                        .semantics { stateDescription = addressState }
                )

                if (!isEditing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Visual affordance only; the header above is the a11y toggle
                        Icon(
                            if (isAddressExpanded) Icons.Default.ArrowDropDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier
                                .clickable { isAddressExpanded = !isAddressExpanded }
                                .clearAndSetSemantics { },
                            tint = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(Res.string.button_edit),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Collapsible content
            Column(modifier = Modifier.animateContentSize(animationSpec = spring())) {
                if (isAddressExpanded || isEditing) {
                    Spacer(modifier = Modifier.height(20.dp))

                    ModernTextField(
                        value = displayName,
                        onValueChange = onDisplayNameChange,
                        label = stringResource(Res.string.label_display_name),
                        icon = IconRef("person"),
                        enabled = isEditing && !isSubmitting,
                        isValid = displayName.isNotEmpty()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ModernTextField(
                        value = email,
                        onValueChange = onEmailChange,
                        label = stringResource(Res.string.label_email),
                        icon = IconRef("email"),
                        enabled = isEditing && !isSubmitting,
                        kind = InputKind.Email,
                        isValid = isEmailValid,
                        errorMessage = resolvedEmailError
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ModernTextField(
                        value = phone,
                        onValueChange = onPhoneChange,
                        label = stringResource(Res.string.label_phone),
                        icon = IconRef("phone"),
                        enabled = isEditing && !isSubmitting,
                        kind = InputKind.Phone,
                        isValid = isPhoneValid,
                        errorMessage = resolvedPhoneError
                    )

                    // Said for every buyer, not just the self-collectors it used to
                    // address: the street and number stopped being a precondition for
                    // the access request, so an empty address
                    // here is now unremarkable. What it is *for* is the next delivery
                    // order, which seeds its own copy from these fields and can save a
                    // new one back — so this explains why the fields exist rather than
                    // excusing them being blank.
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.profile_address_for_delivery),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ModernTextField(
                        value = street,
                        onValueChange = onStreetChange,
                        label = stringResource(Res.string.label_street),
                        icon = IconRef("location"),
                        enabled = isEditing && !isSubmitting,
                        isValid = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ModernTextField(
                        value = houseNumber,
                        onValueChange = onHouseNumberChange,
                        label = stringResource(Res.string.label_house_number),
                        icon = IconRef("location"),
                        enabled = isEditing && !isSubmitting,
                        isValid = true
                    )
                }
            }

            // Save and Cancel Buttons (only show when editing)
            if (isEditing) {
                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ActionButton(
                        ActionButtonSpec("cancel-personal", stringResource(Res.string.button_cancel), ButtonVariant.Secondary),
                        {
                            onCancelClick()
                            isAddressExpanded = false
                        },
                        modifier = Modifier.weight(1f),
                        state = if (isSubmitting) KitState.Disabled else KitState.Ready
                    )
                    ActionButton(
                        ActionButtonSpec("save-personal", stringResource(Res.string.button_save), icon = IconRef("check")),
                        { onSaveClick() },
                        modifier = Modifier.weight(1f),
                        state = if (canSave) KitState.Ready else KitState.Disabled
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: IconRef,
    enabled: Boolean = true,
    kind: InputKind = InputKind.Text,
    isValid: Boolean = true,
    errorMessage: String? = null
) {
    // Said only once there is something to judge: an empty field is not wrong yet.
    val showError = enabled && value.isNotEmpty() && !isValid && errorMessage != null
    InputField(
        InputFieldSpec(
            id = "profile-${icon.key}-$label",
            label = label,
            value = value,
            kind = kind,
            error = if (showError) errorMessage else null,
            icon = icon,
            ime = InputIme.Next,
        ),
        onAction = { if (it is KitAction.TextChange) onValueChange(it.text) },
        state = if (enabled) KitState.Ready else KitState.Disabled,
    )
}

/** Localized display name for an auth provider, shared by the badge and the header summary. */
@Composable
internal fun authProviderLabel(provider: AuthProvider): String = when (provider) {
    AuthProvider.ANONYMOUS -> stringResource(Res.string.auth_provider_anonymous)
    AuthProvider.GOOGLE -> stringResource(Res.string.auth_provider_google)
    AuthProvider.EMAIL -> stringResource(Res.string.auth_provider_email)
    AuthProvider.TWITTER -> stringResource(Res.string.auth_provider_twitter)
    AuthProvider.APPLE -> stringResource(Res.string.auth_provider_apple)
}

@Composable
internal fun AuthProviderBadge(provider: AuthProvider) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = when (provider) {
            AuthProvider.ANONYMOUS -> MaterialTheme.colorScheme.errorContainer
            AuthProvider.GOOGLE -> MaterialTheme.colorScheme.primaryContainer
            AuthProvider.EMAIL -> MaterialTheme.colorScheme.secondaryContainer
            AuthProvider.TWITTER -> MaterialTheme.colorScheme.tertiaryContainer
            AuthProvider.APPLE -> MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Text(
            text = authProviderLabel(provider),
            style = MaterialTheme.typography.labelMedium,
            color = when (provider) {
                AuthProvider.ANONYMOUS -> MaterialTheme.colorScheme.onErrorContainer
                AuthProvider.GOOGLE -> MaterialTheme.colorScheme.onPrimaryContainer
                AuthProvider.EMAIL -> MaterialTheme.colorScheme.onSecondaryContainer
                AuthProvider.TWITTER -> MaterialTheme.colorScheme.onTertiaryContainer
                AuthProvider.APPLE -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
