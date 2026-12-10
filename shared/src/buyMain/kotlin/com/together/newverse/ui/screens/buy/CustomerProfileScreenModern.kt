package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.theme.AppTheme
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.Invitation
import com.together.newverse.ui.screens.buy.components.AccessRequestSheet
import com.together.newverse.ui.state.AccessRequestDraft
import com.together.newverse.ui.screens.buy.components.ConnectionConfirmDialog
import com.together.newverse.ui.components.ChangePasswordDialog
import com.together.newverse.ui.screens.buy.components.DeleteAccountDialog
import com.together.newverse.ui.screens.buy.components.EmailLinkingDialog
import com.together.newverse.ui.screens.buy.components.LinkAccountDialog
import com.together.newverse.ui.screens.buy.components.LoginStatusCard
import com.together.newverse.ui.screens.buy.components.LogoutWarningDialog
import com.together.newverse.ui.screens.buy.components.PendingInvitationsCard
import com.together.newverse.ui.state.AuthProvider
import com.together.newverse.ui.state.BuyAccountAction
import com.together.newverse.ui.state.BuyUserAction
import com.together.newverse.ui.state.BuyAction
import com.together.newverse.ui.state.BuyProfileAction
import com.together.newverse.ui.state.BuySellerAction
import com.together.newverse.ui.state.ConnectionConfirmation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.button_confirm
import newverse.shared.generated.resources.button_save
import newverse.shared.generated.resources.dialog_save_message
import newverse.shared.generated.resources.dialog_save_title
import newverse.shared.generated.resources.profile_new_customer
import newverse.shared.generated.resources.profile_no_email
import com.together.newverse.domain.model.SellerContact
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.icon
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.together.newverse.ui.state.BuyReminderAction
import com.together.newverse.domain.model.OrderReminderSettings
import com.together.newverse.domain.config.OrderScheduleConfig
import com.together.newverse.domain.reminder.OrderReminderSchedule
import com.together.newverse.domain.model.Market

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerProfileScreenModern(
    state: com.together.newverse.ui.state.CustomerProfileScreenState,
    onAction: (BuyAction) -> Unit,
    onNavigateToAbout: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    isAnonymous: Boolean = true,
    authProvider: AuthProvider = AuthProvider.ANONYMOUS,
    authProviders: List<AuthProvider> = emptyList(),
    userEmail: String? = null,
    connectedSellerId: String = "",
    connectedSellerDisplayName: String = "",
    isDemoMode: Boolean = true,
    /** Non-null while the buyer is composing an access request. */
    accessRequestDraft: AccessRequestDraft? = null,
    accessStatus: AccessStatus = AccessStatus.NONE,
    sellerContacts: List<SellerContact> = emptyList(),
    /**
     * What to do about a contact row the app answers itself rather than handing to
     * the platform -- `ContactChannel.IN_APP_MESSAGE`. Null means there is no thread
     * to address, and such rows are then left out rather than drawn dead. See
     * `sellerConversationRoute`.
     */
    onOpenInAppMessage: (() -> Unit)? = null,
    buyerId: String = "",
    orderReminder: OrderReminderSettings = OrderReminderSettings(),
    /** The ordering week of the buyer's market, which the reminder card describes. */
    reminderSchedule: OrderScheduleConfig = OrderReminderSchedule.DEFAULT,
    onRequestNotificationPermission: () -> Unit = {},
    notificationsBlocked: Boolean = false,
    reminderAvailable: Boolean = true,
    isRequestingAccess: Boolean = false,
    pendingInvitations: List<Invitation> = emptyList(),
    showConnectionConfirmDialog: ConnectionConfirmation? = null,
    onScanQrCode: () -> Unit = {},
    /** The markets this buyer may choose between; one or none hides the row. */
    eligibleMarkets: List<Market> = emptyList(),
    /** The market they stated, if it is still eligible. */
    chosenMarket: Market? = null,
    triggerScrollToAccess: Boolean = false,
    profileViewModel: CustomerProfileViewModel = koinViewModel()
) {
    val profile = state.profile
    val photoUrl = state.photoUrl

    // FormState-based personal info management
    val formState by profileViewModel.formState.collectAsState()
    val isEditingPersonalInfo by profileViewModel.isEditing.collectAsState()
    val displayName = formState.data.displayName
    val email = formState.data.email
    val phone = formState.data.phone
    val street = formState.data.street
    val houseNumber = formState.data.houseNumber

    // Gemüsezeit edit state
    val isEditingPickupTime by profileViewModel.isEditingPickupTime.collectAsState()
    val pickupTime by profileViewModel.pickupTime.collectAsState()
    val pickupTimeError by profileViewModel.pickupTimeError.collectAsState()
    val isSelfPickup by profileViewModel.isSelfPickup.collectAsState()

    // Other local state that's not part of the form
    var isEditing by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val personalInfoViewRequester = remember { BringIntoViewRequester() }

    // Logout Warning Dialog
    if (state.showLogoutWarningDialog) {
        LogoutWarningDialog(
            onDismiss = { onAction(BuyAccountAction.DismissLogoutWarning) },
            onConfirmLogout = { onAction(BuyAccountAction.ConfirmGuestLogout) }
        )
    }

    // Link Account Dialog
    if (state.showLinkAccountDialog) {
        LinkAccountDialog(
            onDismiss = { onAction(BuyAccountAction.DismissLinkAccountDialog) },
            onLinkWithGoogle = { onAction(BuyAccountAction.LinkWithGoogle) },
            onLinkWithEmail = { onAction(BuyAccountAction.ShowEmailLinkingDialog) },
            isLinking = state.isLinkingAccount
        )
    }

    // Email Linking Dialog
    if (state.showEmailLinkingDialog) {
        EmailLinkingDialog(
            email = state.emailLinkingEmail,
            password = state.emailLinkingPassword,
            confirmPassword = state.emailLinkingConfirmPassword,
            error = state.emailLinkingError,
            isLinking = state.isLinkingAccount,
            onEmailChange = { onAction(BuyAccountAction.UpdateEmailLinkingEmail(it)) },
            onPasswordChange = { onAction(BuyAccountAction.UpdateEmailLinkingPassword(it)) },
            onConfirmPasswordChange = { onAction(BuyAccountAction.UpdateEmailLinkingConfirmPassword(it)) },
            onConfirm = {
                onAction(
                    BuyAccountAction.LinkWithEmail(
                        email = state.emailLinkingEmail,
                        password = state.emailLinkingPassword
                    )
                )
            },
            onDismiss = { onAction(BuyAccountAction.DismissEmailLinkingDialog) }
        )
    }

    // Change Password Dialog
    if (state.changePassword.visible) {
        ChangePasswordDialog(
            state = state.changePassword,
            onCurrentPasswordChange = { onAction(BuyAccountAction.UpdateChangePasswordCurrent(it)) },
            onNewPasswordChange = { onAction(BuyAccountAction.UpdateChangePasswordNew(it)) },
            onConfirmPasswordChange = { onAction(BuyAccountAction.UpdateChangePasswordConfirm(it)) },
            onConfirm = { onAction(BuyAccountAction.SubmitChangePassword) },
            onDismiss = { onAction(BuyAccountAction.DismissChangePasswordDialog) }
        )
    }

    // Delete Account Dialog
    if (state.showDeleteAccountDialog) {
        DeleteAccountDialog(
            isLoading = state.isLoading,
            requiresAppleConfirmation = state.deleteRequiresAppleConfirmation,
            onConfirm = { onAction(BuyAccountAction.ConfirmDeleteAccount) },
            onDismiss = { onAction(BuyAccountAction.DismissDeleteAccountDialog) }
        )
    }

    // Connection Confirmation Dialog
    if (showConnectionConfirmDialog != null) {
        ConnectionConfirmDialog(
            confirmation = showConnectionConfirmDialog,
            onConfirm = { onAction(BuySellerAction.ConfirmConnection) },
            onDismiss = { onAction(BuySellerAction.DismissConnectionDialog) }
        )
    }

    // Asking for access: the request is composed here, in a sheet of its own, rather
    // than gated behind a complete profile. See AccessRequestSheet.
    if (accessRequestDraft != null) {
        AccessRequestSheet(
            draft = accessRequestDraft,
            isSubmitting = isRequestingAccess,
            onNameChange = { onAction(BuySellerAction.UpdateAccessRequestName(it)) },
            onNoteChange = { onAction(BuySellerAction.UpdateAccessRequestNote(it)) },
            onSubmit = { onAction(BuySellerAction.SubmitAccessRequest) },
            onDismiss = { onAction(BuySellerAction.DismissAccessRequest) }
        )
    }

    // Re-read the reminder settings whenever this screen is shown. Picks up a
    // notification permission the buyer granted in the system settings since last time,
    // so the "notifications are off" warning does not linger until an app restart.
    LaunchedEffect(Unit) {
        onAction(BuyReminderAction.LoadReminderSettings)
    }

    // Scroll to access card if requested, then reset the trigger
    LaunchedEffect(triggerScrollToAccess) {
        if (triggerScrollToAccess) {
            coroutineScope.launch {
                delay(300) // Allow time for layout after navigation
                bringIntoViewRequester.bringIntoView()
                onAction(com.together.newverse.ui.state.BuyNavigationAction.ScrollToAccessInProfileHandled)
            }
        }
    }

    // Follow the profile in both directions. Clearing on null matters as much as
    // filling on load: this ViewModel survives a sign-out, so without the reset
    // the next user is shown the previous one's name, email and address.
    LaunchedEffect(profile) {
        if (profile != null) {
            profileViewModel.initializeFromProfile(profile)
        } else {
            profileViewModel.reset()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Background gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        // On a tablet in landscape this page is 1280 dp wide, and a
                        // card of profile fields stretched across all of it is a line
                        // of text no one can follow and a label miles from its value.
                        // Capped and centred at the same width as the forms this page
                        // sits beside -- login, register, the seller's own profile --
                        // so the gutters match. A no-op on a phone, which is narrower
                        // than the cap. The gradient banner behind this stays full
                        // width: it is the page's background, not its content.
                        .constrainedContentWidth()
                        .verticalScroll(scrollState)
                        .padding(20.dp)
                        .padding(bottom = if (isEditing) 80.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // No "Profil unvollständig" banner, and no profile data this app
                    // requires of a buyer. It used to warn that a name, a pickup time
                    // and a street address were missing, and gate the access request
                    // on all three. Each is now asked where it means something: the
                    // name in the access request sheet, the address when an order is
                    // to be delivered, the collection time at checkout. A warning in
                    // front of a page that nothing depends on is a nag, so it went
                    // along with `MissingProfileData` and `ProfileIncompleteNotice`.

                    // Profile Header Card
                    ProfileHeaderCard(
                        displayName = displayName.ifEmpty { stringResource(Res.string.profile_new_customer) },
                        email = email.ifEmpty { stringResource(Res.string.profile_no_email) },
                        photoUrl = photoUrl,
                        isVerified = email.isNotEmpty(),
                        authProvider = authProvider,
                        authProviders = authProviders
                    )

                    // Personal Information Card
                    Box(
                        modifier = Modifier
                            .bringIntoViewRequester(personalInfoViewRequester)
                    ) {
                        PersonalInfoCard(
                            displayName = displayName,
                            email = email,
                            phone = phone,
                            street = street,
                            houseNumber = houseNumber,
                            isEditing = isEditingPersonalInfo,
                            isSubmitting = formState.isSubmitting,
                            emailError = formState.getFieldError(ProfileValidation.FIELD_EMAIL),
                            phoneError = formState.getFieldError(ProfileValidation.FIELD_PHONE),
                            onDisplayNameChange = { profileViewModel.onDisplayNameChange(it) },
                            onEmailChange = { profileViewModel.onEmailChange(it) },
                            onPhoneChange = { profileViewModel.onPhoneChange(it) },
                            onStreetChange = { profileViewModel.onStreetChange(it) },
                            onHouseNumberChange = { profileViewModel.onHouseNumberChange(it) },
                            onEditClick = { profileViewModel.startEditing() },
                            onSaveClick = {
                                profileViewModel.saveProfile()
                            },
                            onCancelClick = {
                                profileViewModel.cancelEditing()
                            }
                        )
                    }

                    // Gemüsezeit Card
                    GemusedateCard(
                        pickupTime = pickupTime,
                        pickupTimeError = pickupTimeError,
                        isSelfPickup = isSelfPickup,
                        isEditing = isEditingPickupTime,
                        onEditClick = { profileViewModel.startEditingPickupTime() },
                        onSaveClick = {
                            profileViewModel.savePickupTime { isSelfPickup ->
                                // Lets the app tell the buyer whether a placed order
                                // is affected. It is not re-aimed by a preference.
                                onAction(BuyProfileAction.FulfilmentPreferenceSaved(isSelfPickup))
                            }
                        },
                        onCancelClick = { profileViewModel.cancelEditingPickupTime() },
                        onPickupTimeChange = { profileViewModel.onPickupTimeChange(it) },
                        onSelfPickupToggle = { profileViewModel.onSelfPickupToggle(it) }
                    )

                    // Order reminder — device-local, so it sits apart from the
                    // Firebase-backed profile cards above.
                    if (reminderAvailable) {
                        OrderReminderCard(
                            settings = orderReminder,
                            schedule = reminderSchedule,
                            notificationsBlocked = notificationsBlocked,
                            onEnabledChange = { enabled ->
                                onAction(BuyReminderAction.SetReminderEnabled(enabled))
                                // Ask at the moment the buyer opts in, which is when the
                                // prompt makes sense to them — not at app start.
                                if (enabled) onRequestNotificationPermission()
                            },
                            onDayToggle = { onAction(BuyReminderAction.ToggleReminderDay(it)) },
                            onTimeChange = { hour, minute ->
                                onAction(BuyReminderAction.SetReminderTime(hour, minute))
                            },
                            onOnlyWhenNotOrderedChange = {
                                onAction(BuyReminderAction.SetReminderOnlyWhenNotOrdered(it))
                            }
                        )
                    }

                    // Pending Invitations Card
                    PendingInvitationsCard(
                        invitations = pendingInvitations,
                        onAccept = { invitationId ->
                            onAction(BuySellerAction.AcceptPendingInvitation(invitationId))
                        },
                        onReject = { invitationId ->
                            onAction(BuySellerAction.RejectPendingInvitation(invitationId))
                        }
                    )

                    // Where the buyer collects. Sits above the access card because it
                    // is what the access request asks for: the seller approves the
                    // market that was requested, so changing it here changes what a
                    // later request means. Hidden when there is nothing to choose.
                    if (eligibleMarkets.size > 1) {
                        CollectionPointCard(
                            chosenMarket = chosenMarket,
                            onChange = { onAction(BuySellerAction.ShowMarketPicker) }
                        )
                    }

                    // Access Status Card
                    Box(modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester)) {
                        AccessStatusCard(
                            accessStatus = accessStatus,
                            isDemoMode = isDemoMode,
                            buyerId = buyerId,
                            isRequestingAccess = isRequestingAccess,
                            // Always the seller-level list here: an unapproved buyer
                            // has no market eligibility, so no contextual market.
                            sellerContacts = sellerContacts,
                            onOpenInAppMessage = onOpenInAppMessage,
                            onRequestAccess = {
                                onAction(BuySellerAction.RequestAccess)
                            },
                            onScanQrCode = onScanQrCode
                        )
                    }

                    // Login Status Card - shows guest warning or authenticated status
                    LoginStatusCard(
                        isAnonymous = isAnonymous,
                        userEmail = userEmail ?: email.ifEmpty { null },
                        authProvider = authProvider,
                        authProviders = authProviders,
                        isLinkingAccount = state.isLinkingAccount,
                        onLinkWithGoogle = { onAction(BuyAccountAction.ShowLinkAccountDialog) },
                        onLinkWithEmail = { onAction(BuyAccountAction.ShowLinkAccountDialog) },
                        onLogout = {
                            if (isAnonymous) {
                                onAction(BuyAccountAction.ShowLogoutWarning)
                            } else {
                                onAction(BuyUserAction.Logout)
                            }
                        },
                        onDeleteAccount = { onAction(BuyAccountAction.ShowDeleteAccountDialog) },
                        onChangePassword = { onAction(BuyAccountAction.ShowChangePasswordDialog) }
                    )

                    // Quick Actions
                    if (!isEditing) {
                        QuickActionsCard(
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToFavorites = onNavigateToFavorites,
                            onNavigateToAbout = onNavigateToAbout
                        )
                    }
                }
            }
        }

        // Bottom Bar for Save/Cancel when editing
        if (isEditing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                SaveBottomBar(
                    onSave = { showSaveDialog = true },
                    onCancel = { isEditing = false }
                )
            }
        }

        // Save Confirmation Dialog
        if (showSaveDialog) {
            SaveConfirmationDialog(
                onConfirm = {
                    showSaveDialog = false
                    isEditing = false
                    // Save logic here
                },
                onDismiss = { showSaveDialog = false }
            )
        }
    }
}

@Composable
private fun SaveBottomBar(
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                // The surface behind the bar spans the window -- it carries the
                // shadow that lifts it off the page -- but the two buttons are
                // held to the width of the content they belong to. At weight(1f)
                // across a landscape tablet they were 600 dp wide each.
                .constrainedContentWidth()
                .padding(AppTheme.dimens.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)
        ) {
            ActionButton(
                ActionButtonSpec("cancel-profile", stringResource(Res.string.button_cancel), ButtonVariant.Secondary),
                { onCancel() },
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                ActionButtonSpec("save-profile", stringResource(Res.string.button_save), icon = IconRef("check")),
                { onSave() },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SaveConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "save-profile",
            title = stringResource(Res.string.dialog_save_title),
            message = stringResource(Res.string.dialog_save_message),
            confirm = ActionButtonSpec("confirm", stringResource(Res.string.button_confirm), ButtonVariant.Text),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
        ),
        onAction = { if (it.part == "confirm") onConfirm() else onDismiss() }
    )
}
