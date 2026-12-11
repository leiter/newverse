package com.together.newverse.ui.screens.sell

import newverse.shared.generated.resources.nav_kit_catalogue
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.PART_RETRY
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.StateViewSpec
import com.together.newverse.ui.state.toErrorState
import com.together.newverse.ui.state.toStateViewSpec
import com.together.newverse.ui.theme.AppTheme
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.AccessRequest
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.Invitation
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.SellerArticle
import com.together.newverse.domain.model.SellerProfile
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.components.ChangePasswordDialog
import com.together.newverse.ui.kit.CardFold
import com.together.newverse.ui.kit.CardHeaderAction
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.PART_HEADER_ACTION
import com.together.newverse.ui.components.QrCodeImage
import com.together.newverse.ui.state.ChangePasswordState
import com.together.newverse.ui.state.core.AsyncState
import newverse.shared.generated.resources.brand_editor_title
import newverse.shared.generated.resources.home_editor_title
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_save
import newverse.shared.generated.resources.contact_section_market
import newverse.shared.generated.resources.conversations_open
import newverse.shared.generated.resources.contact_section_seller
import newverse.shared.generated.resources.eligibility_title
import newverse.shared.generated.resources.eligibility_summary_all
import newverse.shared.generated.resources.*
import androidx.compose.material3.HorizontalDivider
import com.together.newverse.domain.model.MarketClosure
import com.together.newverse.util.formatString
import com.together.newverse.domain.model.SellerContact
import com.together.newverse.domain.model.SellerUiAction
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Composable
fun SellerProfileScreen(
    profileState: AsyncState<SellerProfile>,
    statsState: ProfileStats,
    dialogState: ProfileDialogState,
    /** Catalogue with purchase prices; empty hides the price preview and warning. */
    pricingArticles: List<SellerArticle> = emptyList(),
    customerState: CustomerManagementState = CustomerManagementState(),
    invitationState: InvitationManagementState = InvitationManagementState(),
    isSaving: Boolean = false,
    onNotificationSettingsClick: () -> Unit = {},
    /** Opens the brand editor: name, texts and colour the buy app shows. */
    onBrandClick: () -> Unit = {},
    onHomeEditorClick: () -> Unit = {},
    /** Opens what customers have sent through a published message box. */
    onOpenInbox: () -> Unit = {},
    /**
     * Open the seller's conversation list. Separate from [onOpenInbox]: that one is
     * the wishbox, which the seller can only read and delete, while this is the
     * two-way thread a buyer opens from an `IN_APP_MESSAGE` contact row.
     */
    onOpenConversations: () -> Unit = {},
    /** Opens the kit catalogue. Null, as in every release build, hides the way in. */
    onOpenKitCatalogue: (() -> Unit)? = null,
    onLogout: () -> Unit = {},
    /** Hidden unless the account is backed by a password. */
    canChangePassword: Boolean = false,
    changePasswordState: ChangePasswordState = ChangePasswordState(),
    onShowChangePassword: () -> Unit = {},
    onDismissChangePassword: () -> Unit = {},
    onChangePasswordCurrent: (String) -> Unit = {},
    onChangePasswordNew: (String) -> Unit = {},
    onChangePasswordConfirm: (String) -> Unit = {},
    onSubmitChangePassword: () -> Unit = {},
    onShowPaymentInfo: () -> Unit = {},
    onHidePaymentInfo: () -> Unit = {},
    onShowMarketDialog: (Market?) -> Unit = {},
    onHideMarketDialog: () -> Unit = {},
    onSaveMarket: (Market) -> Unit = {},
    onDeleteMarket: (String) -> Unit = {},
    onSaveSellerContacts: (List<SellerContact>) -> Unit = {},
    /** The buttons this seller publishes into the buy app, and how to change them. */
    uiActions: List<SellerUiAction> = emptyList(),
    onSaveUiAction: (SellerUiAction) -> Unit = {},
    onRemoveUiAction: (String) -> Unit = {},
    uiActionError: String? = null,
    onSaveClosures: (List<MarketClosure>) -> Unit = {},
    onSetAllowedMarkets: (String, List<String>) -> Unit = { _, _ -> },
    ordersByCycle: Map<String, Int> = emptyMap(),
    onGenerateInvitation: (Int) -> Unit = {},
    onSendInvitationToBuyer: (String) -> Unit = {},
    onRevokeInvitation: (String) -> Unit = {},
    accessRequests: List<AccessRequest> = emptyList(),
    generatedBuyerLink: String? = null,
    onGenerateBuyerLink: () -> Unit = {},
    onApproveRequest: (String) -> Unit = {},
    onBlockBuyer: (String) -> Unit = {},
    onBlockApprovedBuyer: (String) -> Unit = {},
    onUnblockApprovedBuyer: (String) -> Unit = {},
    onClearGeneratedLink: () -> Unit = {},
    onRetry: () -> Unit = {},
    onBuyerClick: (BuyerEntry) -> Unit = {}
) {
    // Extract profile from state
    val profile = (profileState as? AsyncState.Success)?.data

    Box(modifier = Modifier.fillMaxSize()) {
        when (profileState) {
            is AsyncState.Loading -> {
                StateView(
                    StateViewSpec("profile", StateKind.Loading, stringResource(Res.string.seller_profile_title)),
                    {},
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is AsyncState.Error -> {
                StateView(
                    profileState.toErrorState().toStateViewSpec("profile"),
                    { if (it.part == PART_RETRY) onRetry() },
                    modifier = Modifier.align(Alignment.Center).padding(AppTheme.dimens.spacing.l)
                )
            }
            is AsyncState.Success, is AsyncState.Initial -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AppTheme.dimens.spacing.l)
                        .constrainedContentWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.l)
                ) {
                    Text(
                        text = stringResource(Res.string.seller_profile_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() }
                    )

                    // Which list cards are open. Hoisted here rather than kept inside
                    // each card so the screen can decide what a fresh visit looks
                    // like, and rememberSaveable so a rotation does not fold
                    // everything the seller just opened.
                    //
                    // Collapsed is the default: the lists are long, the cards carry
                    // their counts in the header, and the seller came for one of them,
                    // not all of them.
                    var contactsExpanded by rememberSaveable { mutableStateOf(false) }
                    var uiActionsExpanded by rememberSaveable { mutableStateOf(false) }
                    var closuresExpanded by rememberSaveable { mutableStateOf(false) }
                    var marketsExpanded by rememberSaveable { mutableStateOf(false) }
                    var approvedExpanded by rememberSaveable { mutableStateOf(false) }
                    var blockedExpanded by rememberSaveable { mutableStateOf(false) }

                    // Access requests are the exception, because they are the one card
                    // with something that has to be acted on, and they arrive
                    // asynchronously — a default computed at first composition would
                    // always see an empty list and stay shut.
                    //
                    // null means the seller has not touched it, and the card follows
                    // the data: open while requests are pending, shut when there are
                    // none. The first tap writes a real value and their choice wins
                    // from then on.
                    var accessChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
                    val accessExpanded = accessChoice ?: accessRequests.isNotEmpty()

                    // Profile info card — name, phone and address as one stop.
                    val profileName = profile?.displayName ?: stringResource(Res.string.seller_profile_placeholder_name)
                    val profileLines = listOfNotNull(
                        profile?.telephoneNumber?.takeIf { it.isNotEmpty() },
                        profile?.takeIf { it.city.isNotEmpty() }?.let { "${it.street} ${it.houseNumber}, ${it.zipCode} ${it.city}" },
                    )
                    KitCard(
                        KitCardSpec("identity", tone = CardTone.Secondary, description = (listOf(profileName) + profileLines).joinToString(", ")),
                        onAction = {},
                    ) {
                        Text(text = profileName, style = MaterialTheme.typography.titleLarge)
                        profileLines.forEach { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
                    }

                    SellerContactsCard(
                        contacts = profile?.contacts ?: emptyList(),
                        isSaving = isSaving,
                        expanded = contactsExpanded,
                        onExpandedChange = { contactsExpanded = it },
                        onSave = onSaveSellerContacts,
                        onOpenConversations = onOpenConversations
                    )

                    // Sits beside the contacts, since both are things the seller
                    // publishes into the buy app rather than facts about the business.
                    KitCard(
                        KitCardSpec(
                            id = "actions",
                            fold = CardFold(stringResource(Res.string.seller_actions_title), uiActionsExpanded, uiActions.size),
                        ),
                        onAction = { if (it is KitAction.Toggle) uiActionsExpanded = it.on },
                    ) {
                        UiActionListEditor(
                            actions = uiActions,
                            onSave = onSaveUiAction,
                            onRemove = onRemoveUiAction,
                            isSaving = isSaving,
                            errorMessage = uiActionError,
                            // The card's header is the heading now.
                            showTitle = false
                        )

                        // The answers, where the question is. A message box the
                        // seller publishes here sends what customers type to the
                        // inbox, and a published question with no visible way to
                        // the replies is a question nobody reads.
                        HorizontalDivider(modifier = Modifier.padding(vertical = AppTheme.dimens.spacing.m))
                        ActionButton(
                            ActionButtonSpec("inbox", stringResource(Res.string.inbox_open), ButtonVariant.Text, IconRef("email")),
                            { onOpenInbox() }
                        )
                    }

                    MarketClosuresCard(
                        closures = profile?.closures ?: emptyList(),
                        markets = profile?.markets ?: emptyList(),
                        isSaving = isSaving,
                        ordersByCycle = ordersByCycle,
                        expanded = closuresExpanded,
                        onExpandedChange = { closuresExpanded = it },
                        onSave = onSaveClosures
                    )

                    Text(
                        text = stringResource(Res.string.seller_profile_stats_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
                    ) {
                        StatCard(stringResource(Res.string.seller_profile_stat_products), statsState.productCount.toString(), Modifier.weight(1f))
                        StatCard(stringResource(Res.string.seller_profile_stat_orders), statsState.orderCount.toString(), Modifier.weight(1f))
                    }

                    Text(
                        text = stringResource(Res.string.seller_profile_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )

                    // Edit Profile - Markets Section
                    //
                    // The whole card used to be one tap target that opened the add
                    // dialog, which cannot coexist with a header that folds the card.
                    // Add is now its own button: a deliberate target rather than the
                    // consequence of touching the card anywhere.
                    val addMarketLabel = stringResource(Res.string.seller_profile_add_market)
                    val markets = profile?.markets ?: emptyList()
                    KitCard(
                        KitCardSpec(
                            id = "markets",
                            fold = CardFold(stringResource(Res.string.seller_profile_markets), marketsExpanded, markets.size),
                            headerAction = CardHeaderAction(addMarketLabel, IconRef("add")),
                        ),
                        onAction = {
                            when {
                                it is KitAction.Toggle -> marketsExpanded = it.on
                                it.part == PART_HEADER_ACTION -> onShowMarketDialog(null)
                            }
                        },
                    ) {
                        if (markets.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.seller_profile_no_markets),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            markets.forEach { market ->
                                MarketListItem(
                                    market = market,
                                    onEdit = { onShowMarketDialog(market) },
                                    onDelete = { onDeleteMarket(market.id) }
                                )
                            }
                        }
                    }

                    // Payment Settings - Cash Only Info
                    LinkCard("payment", stringResource(Res.string.seller_profile_payment), onShowPaymentInfo)

                    // Invitation-based QR Code Card
                    if (profile != null) {
                        InvitationCard(
                            invitationState = invitationState,
                            onGenerateInvitation = onGenerateInvitation,
                            onRevokeInvitation = onRevokeInvitation,
                            onSendInvitationToBuyer = onSendInvitationToBuyer
                        )
                    }

                    // The approved and blocked lists below cover every customer, with
                    // real names rather than bare uids, so there is no separate
                    // "connected clients" card any more.

                    // Generate Buyer Link Card
                    GenerateBuyerLinkCard(
                        generatedLink = generatedBuyerLink,
                        onGenerateLink = onGenerateBuyerLink,
                        onClearLink = onClearGeneratedLink
                    )

                    // Access Requests Card
                    AccessRequestsCard(
                        requests = accessRequests,
                        // Named, not shown as an id: the request asks to collect at a
                        // particular stall and approving it grants that stall, so the
                        // seller should be able to read which.
                        marketNames = (profile?.markets ?: emptyList())
                            .associate { it.id to it.name },
                        expanded = accessExpanded,
                        onExpandedChange = { accessChoice = it },
                        onApprove = onApproveRequest,
                        onBlock = onBlockBuyer
                    )

                    // Approved Buyers Card
                    BuyerListCard(
                        title = stringResource(Res.string.approved_buyers_title),
                        buyers = customerState.approvedBuyers,
                        emptyText = stringResource(Res.string.approved_buyers_empty),
                        actionLabel = stringResource(Res.string.customer_management_block),
                        actionVariant = ButtonVariant.NegativeSecondary,
                        expanded = approvedExpanded,
                        onExpandedChange = { approvedExpanded = it },
                        onAction = onBlockApprovedBuyer,
                        onBuyerClick = onBuyerClick,
                        markets = profile?.markets ?: emptyList(),
                        onSetAllowedMarkets = onSetAllowedMarkets
                    )

                    // Blocked Buyers Card
                    if (customerState.blockedBuyers.isNotEmpty()) {
                        BuyerListCard(
                            title = stringResource(Res.string.blocked_buyers_title),
                            buyers = customerState.blockedBuyers,
                            emptyText = "",
                            actionLabel = stringResource(Res.string.customer_management_unblock),
                            actionVariant = ButtonVariant.Secondary,
                            expanded = blockedExpanded,
                            onExpandedChange = { blockedExpanded = it },
                            onAction = onUnblockApprovedBuyer,
                            onBuyerClick = onBuyerClick
                        )
                    }

                    // The brand the buy app shows: name, texts, colour.
                    LinkCard("brand", stringResource(Res.string.brand_editor_title), onBrandClick)
                    // The buyer's home screen: its sections and their order.
                    LinkCard("home-editor", stringResource(Res.string.home_editor_title), onHomeEditorClick)
                    LinkCard("notifications", stringResource(Res.string.nav_notification_settings), onNotificationSettingsClick)
                    onOpenKitCatalogue?.let { LinkCard("kit-catalogue", stringResource(Res.string.nav_kit_catalogue), it) }

                    Spacer(modifier = Modifier.weight(1f))

                    // Above sign-out, because it is the gentler of the two and
                    // the one more likely to be wanted on purpose.
                    if (canChangePassword) {
                        ActionButton(
                            ActionButtonSpec("change-password", stringResource(Res.string.action_change_password), ButtonVariant.Secondary),
                            { onShowChangePassword() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ActionButton(
                        ActionButtonSpec("sign-out", stringResource(Res.string.button_sign_out), ButtonVariant.Secondary),
                        { onLogout() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Saving overlay
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    // Change Password Dialog
    if (changePasswordState.visible) {
        ChangePasswordDialog(
            state = changePasswordState,
            onCurrentPasswordChange = onChangePasswordCurrent,
            onNewPasswordChange = onChangePasswordNew,
            onConfirmPasswordChange = onChangePasswordConfirm,
            onConfirm = onSubmitChangePassword,
            onDismiss = onDismissChangePassword
        )
    }

    // Payment Info Dialog
    if (dialogState.showPaymentInfo) {
        KitDialog(
            KitDialogSpec(
                id = "payment",
                title = stringResource(Res.string.seller_profile_payment),
                message = stringResource(Res.string.seller_profile_payment_cash_only),
                confirm = ActionButtonSpec("ok", stringResource(Res.string.button_ok), ButtonVariant.Text),
            ),
            onAction = { onHidePaymentInfo() }
        )
    }

    // Market Edit Dialog
    if (dialogState.showMarketDialog) {
        MarketEditDialog(
            market = dialogState.editingMarket,
            onDismiss = onHideMarketDialog,
            onSave = onSaveMarket,
            pricingArticles = pricingArticles
        )
    }
}

/**
 * The business's own contacts — the ones shown for every market.
 *
 * A market's own number is set in [MarketEditDialog] instead; this card is the
 * default those add to.
 */
@Composable
private fun SellerContactsCard(
    contacts: List<SellerContact>,
    isSaving: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSave: (List<SellerContact>) -> Unit,
    onOpenConversations: () -> Unit = {},
) {
    // Re-seeded whenever the stored list changes, so a save elsewhere is picked up
    // rather than silently overwritten by a stale draft.
    //
    // Folding the card takes this with it: `remember` does not survive leaving
    // composition, so unsaved edits are gone when it reopens. Known and accepted
    // for now — making the draft outlive a collapse means hoisting it or giving it
    // a Saver.
    var draft by remember(contacts) { mutableStateOf(contacts) }

    KitCard(
        KitCardSpec(
            id = "contacts",
            fold = CardFold(stringResource(Res.string.contact_section_seller), expanded, contacts.size),
        ),
        onAction = { if (it is KitAction.Toggle) onExpandedChange(it.on) },
    ) {
        ContactListEditor(
            // The card's header is the heading now.
            title = "",
            contacts = draft,
            onContactsChange = { draft = it }
        )

        ActionButton(
            ActionButtonSpec("save-contacts", stringResource(Res.string.button_save)),
            { onSave(draft.normalizedForSave()) },
            modifier = Modifier.align(Alignment.End),
            state = when {
                isSaving -> KitState.Loading
                draft.normalizedForSave() != contacts -> KitState.Ready
                else -> KitState.Disabled
            }
        )

        // The replies, where the contact row that invites them is -- the same
        // reasoning that puts the wishbox button inside the published-actions card.
        // A "Nachricht in der App" row the seller publishes sends buyers into a
        // thread, and until this button existed the thread was unreachable: the
        // destination was registered in the nav graph with nothing navigating to it,
        // and `AppDrawer`, which once listed every route, is no longer used by
        // either flavor. The seller was being written to and could not answer.
        HorizontalDivider(modifier = Modifier.padding(vertical = AppTheme.dimens.spacing.m))
        ActionButton(
            ActionButtonSpec("conversations", stringResource(Res.string.conversations_open), ButtonVariant.Text, IconRef("message")),
            { onOpenConversations() }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    KitCard(KitCardSpec("stat-$label", tone = CardTone.Highlight, description = "$label: $value"), onAction = {}, modifier = modifier) {
        Text(text = value, style = MaterialTheme.typography.headlineSmall)
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

// Backwards compatible version without ViewModel
@Suppress("DEPRECATION")
@Composable
fun SellerProfileScreen(
    onNotificationSettingsClick: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    SellerProfileScreen(
        profileState = AsyncState.Initial,
        statsState = ProfileStats(),
        dialogState = ProfileDialogState(),
        onNotificationSettingsClick = onNotificationSettingsClick,
        onLogout = onLogout
    )
}

/**
 * A card that is one way somewhere else: its title, an arrow, and the whole card as
 * the button.
 */
@Composable
private fun LinkCard(id: String, title: String, onClick: () -> Unit) {
    KitCard(
        KitCardSpec(id, raised = false, tone = CardTone.Muted, clickLabel = title),
        onAction = { if (it.part == PART_OPEN) onClick() },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
