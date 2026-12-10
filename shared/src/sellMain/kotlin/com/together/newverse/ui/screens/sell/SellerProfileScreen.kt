package com.together.newverse.ui.screens.sell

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
    /** Opens what customers have sent through a published message box. */
    onOpenInbox: () -> Unit = {},
    /**
     * Open the seller's conversation list. Separate from [onOpenInbox]: that one is
     * the wishbox, which the seller can only read and delete, while this is the
     * two-way thread a buyer opens from an `IN_APP_MESSAGE` contact row.
     */
    onOpenConversations: () -> Unit = {},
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
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is AsyncState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = profileState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRetry) {
                        Text(stringResource(Res.string.button_retry))
                    }
                }
            }
            is AsyncState.Success, is AsyncState.Initial -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .constrainedContentWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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

                    // Profile info card — merge name, phone and address into one stop.
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = profile?.displayName ?: stringResource(Res.string.seller_profile_placeholder_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (profile?.telephoneNumber?.isNotEmpty() == true) {
                                Text(
                                    text = profile.telephoneNumber,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (profile?.city?.isNotEmpty() == true) {
                                Text(
                                    text = "${profile.street} ${profile.houseNumber}, ${profile.zipCode} ${profile.city}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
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
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                        TextButton(onClick = onOpenInbox) {
                            Icon(
                                Icons.Default.Email,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(Res.string.inbox_open))
                        }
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    OutlinedCard(
                        onClick = onShowPaymentInfo,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(Res.string.seller_profile_payment),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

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
                        actionColor = MaterialTheme.colorScheme.error,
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
                            actionColor = MaterialTheme.colorScheme.primary,
                            expanded = blockedExpanded,
                            onExpandedChange = { blockedExpanded = it },
                            onAction = onUnblockApprovedBuyer,
                            onBuyerClick = onBuyerClick
                        )
                    }

                    // The brand the buy app shows: name, texts, colour.
                    OutlinedCard(
                        onClick = onBrandClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(Res.string.brand_editor_title),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    // Notification Settings
                    OutlinedCard(
                        onClick = onNotificationSettingsClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(Res.string.nav_notification_settings),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Above sign-out, because it is the gentler of the two and
                    // the one more likely to be wanted on purpose.
                    if (canChangePassword) {
                        OutlinedButton(
                            onClick = onShowChangePassword,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(Res.string.action_change_password))
                        }
                    }

                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(Res.string.button_sign_out))
                    }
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
        AlertDialog(
            onDismissRequest = onHidePaymentInfo,
            title = { Text(stringResource(Res.string.seller_profile_payment)) },
            text = { Text(stringResource(Res.string.seller_profile_payment_cash_only)) },
            confirmButton = {
                TextButton(onClick = onHidePaymentInfo) {
                    Text(stringResource(Res.string.button_ok))
                }
            }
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

@Composable
private fun MarketListItem(
    market: Market,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val marketDescription = "${market.name}, " +
                "${market.dayOfWeek}, ${market.begin} - ${market.end}, " +
                "${market.street} ${market.houseNumber}, ${market.zipCode} ${market.city}"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) { contentDescription = marketDescription }
            ) {
                Text(
                    text = market.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${market.dayOfWeek}, ${market.begin} - ${market.end}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${market.street} ${market.houseNumber}, ${market.zipCode} ${market.city}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "${stringResource(Res.string.market_edit)}: ${market.name}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "${stringResource(Res.string.market_delete)}: ${market.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerListItem(
    buyerId: String,
    displayName: String = "",
    isBlocked: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isBlocked) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val customerName = displayName.ifBlank { buyerId.take(16) + "\u2026" }
            val customerStatus = if (isBlocked) {
                stringResource(Res.string.customer_management_blocked)
            } else {
                stringResource(Res.string.customer_management_active)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$customerName, $customerStatus"
                    }
            ) {
                Text(
                    text = customerName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
                Text(
                    text = customerStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlocked) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            if (isBlocked) {
                TextButton(onClick = onUnblock) {
                    Text(stringResource(Res.string.customer_management_unblock))
                }
            } else {
                TextButton(onClick = onBlock) {
                    Text(
                        text = stringResource(Res.string.customer_management_block),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun InvitationCard(
    invitationState: InvitationManagementState,
    onGenerateInvitation: (Int) -> Unit,
    onRevokeInvitation: (String) -> Unit,
    onSendInvitationToBuyer: (String) -> Unit
) {
    var buyerIdInput by remember { mutableStateOf("") }
    var selectedExpiryMinutes by remember { mutableIntStateOf(1440) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(Res.string.seller_connection_share_qr),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )

            // Expiry selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(Res.string.invitation_expiry_label),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                listOf(
                    60 to Res.string.invitation_expiry_1h,
                    1440 to Res.string.invitation_expiry_24h,
                    2880 to Res.string.invitation_expiry_48h
                ).forEach { (minutes, labelRes) ->
                    FilterChip(
                        selected = selectedExpiryMinutes == minutes,
                        onClick = { selectedExpiryMinutes = minutes },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            // Generate button or current QR
            if (invitationState.currentInvitation != null && invitationState.deepLink != null) {
                // Show QR code with current invitation
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QrCodeImage(
                        content = invitationState.deepLink,
                        sizeDp = 200
                    )
                    Text(
                        text = stringResource(Res.string.seller_connection_qr_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Expiry info
                    val expiresAt = invitationState.currentInvitation.expiresAt
                    val remainingMinutes = ((expiresAt - kotlin.time.Clock.System.now().toEpochMilliseconds()) / 60000).coerceAtLeast(0)
                    val expiryText = when {
                        remainingMinutes > 60 -> "${remainingMinutes / 60}h ${remainingMinutes % 60}min"
                        remainingMinutes > 0 -> "${remainingMinutes}min"
                        else -> stringResource(Res.string.invitation_expired)
                    }
                    Text(
                        text = stringResource(Res.string.invitation_expires, expiryText),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remainingMinutes <= 0) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Revoke + Regenerate buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onRevokeInvitation(invitationState.currentInvitation.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(Res.string.invitation_revoke))
                        }
                        Button(
                            onClick = { onGenerateInvitation(selectedExpiryMinutes) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(Res.string.invitation_generate))
                        }
                    }
                }
            } else {
                // Generate button
                Button(
                    onClick = { onGenerateInvitation(selectedExpiryMinutes) },
                    enabled = !invitationState.isGenerating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (invitationState.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (invitationState.isGenerating) {
                            stringResource(Res.string.invitation_generating)
                        } else {
                            stringResource(Res.string.invitation_generate)
                        }
                    )
                }
            }

            HorizontalDivider()

            // Send invitation to specific buyer
            Text(
                text = stringResource(Res.string.invitation_send_to_buyer),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = buyerIdInput,
                    onValueChange = { buyerIdInput = it },
                    label = { Text(stringResource(Res.string.invitation_buyer_id_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onSendInvitationToBuyer(buyerIdInput.trim())
                        buyerIdInput = ""
                    },
                    enabled = buyerIdInput.isNotBlank() && !invitationState.isSendingToBuyer
                ) {
                    Text(stringResource(Res.string.invitation_send))
                }
            }

            // Show last sent confirmation
            invitationState.lastSentInvitation?.let { sent ->
                Text(
                    text = "${stringResource(Res.string.invitation_sent)}: ${sent.buyerId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalUuidApi::class)
@Composable
private fun MarketEditDialog(
    market: Market?,
    onDismiss: () -> Unit,
    onSave: (Market) -> Unit,
    /** Catalogue with purchase prices, for the price preview and below-cost warning. */
    pricingArticles: List<SellerArticle> = emptyList()
) {
    var name by remember { mutableStateOf(market?.name ?: "") }
    var street by remember { mutableStateOf(market?.street ?: "") }
    var houseNumber by remember { mutableStateOf(market?.houseNumber ?: "") }
    var zipCode by remember { mutableStateOf(market?.zipCode ?: "") }
    var city by remember { mutableStateOf(market?.city ?: "") }
    var dayOfWeek by remember { mutableStateOf(market?.dayOfWeek ?: "") }
    var dayIndex by remember { mutableIntStateOf(market?.dayIndex ?: -1) }
    var begin by remember { mutableStateOf(market?.begin ?: "") }
    var end by remember { mutableStateOf(market?.end ?: "") }
    var showDayPicker by remember { mutableStateOf(false) }
    var allowsDelivery by remember { mutableStateOf(market?.allowsDelivery ?: true) }
    var contacts by remember { mutableStateOf(market?.contacts ?: emptyList()) }
    var priceConditions by remember { mutableStateOf(market?.priceConditions ?: emptyList()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val errorFillAll = stringResource(Res.string.market_validation_fill_all)
    val errorTimeOrder = stringResource(Res.string.market_validation_time)

    val days = listOf(
        stringResource(Res.string.day_monday) to 0,
        stringResource(Res.string.day_tuesday) to 1,
        stringResource(Res.string.day_wednesday) to 2,
        stringResource(Res.string.day_thursday) to 3,
        stringResource(Res.string.day_friday) to 4,
        stringResource(Res.string.day_saturday) to 5,
        stringResource(Res.string.day_sunday) to 6
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (market == null) stringResource(Res.string.seller_profile_add_market)
                else stringResource(Res.string.market_edit)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.market_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text(stringResource(Res.string.market_street)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = houseNumber,
                        onValueChange = { houseNumber = it },
                        label = { Text(stringResource(Res.string.market_house_number)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = zipCode,
                        onValueChange = { zipCode = it },
                        label = { Text(stringResource(Res.string.market_zip_code)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text(stringResource(Res.string.market_city)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Day picker
                OutlinedTextField(
                    value = dayOfWeek,
                    onValueChange = { },
                    label = { Text(stringResource(Res.string.market_day)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDayPicker = true },
                    readOnly = true,
                    enabled = false
                )

                // Day selection chips
                if (showDayPicker) {
                    Column {
                        days.forEach { (day, index) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        dayOfWeek = day
                                        dayIndex = index
                                        showDayPicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = dayIndex == index,
                                    onClick = {
                                        dayOfWeek = day
                                        dayIndex = index
                                        showDayPicker = false
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(day)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = begin,
                        onValueChange = { begin = it },
                        label = { Text(stringResource(Res.string.market_begin)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("09:00") }
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = { Text(stringResource(Res.string.market_end)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("14:00") }
                    )
                }

                // Whether the round that goes with this market day exists at all. A
                // buyer at a stall with this off can only collect — see
                // `Fulfilment.forMarket`.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.market_allows_delivery),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(
                                if (allowsDelivery) Res.string.market_delivery_allowed
                                else Res.string.market_pickup_only
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = allowsDelivery,
                        onCheckedChange = { allowsDelivery = it }
                    )
                }

                HorizontalDivider()

                ContactListEditor(
                    title = stringResource(Res.string.contact_section_market),
                    contacts = contacts,
                    onContactsChange = { contacts = it }
                )

                HorizontalDivider()

                PriceConditionEditor(
                    conditions = priceConditions,
                    onConditionsChange = { priceConditions = it },
                    articles = pricingArticles
                )

                validationError?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    // Validation
                    when {
                        name.isBlank() || street.isBlank() || houseNumber.isBlank() ||
                        zipCode.isBlank() || city.isBlank() || dayOfWeek.isBlank() ||
                        begin.isBlank() || end.isBlank() -> {
                            validationError = errorFillAll
                        }
                        begin >= end -> {
                            validationError = errorTimeOrder
                        }
                        else -> {
                            val newMarket = Market(
                                id = market?.id ?: Uuid.random().toString(),
                                name = name.trim(),
                                street = street.trim(),
                                houseNumber = houseNumber.trim(),
                                city = city.trim(),
                                zipCode = zipCode.trim(),
                                dayOfWeek = dayOfWeek,
                                begin = begin.trim(),
                                end = end.trim(),
                                dayIndex = dayIndex,
                                contacts = contacts.normalizedForSave(),
                                priceConditions = priceConditions.normalizedForSave(),
                                // Bumped whenever the conditions actually differ, so
                                // an order can be told apart from what the same
                                // basket would cost under today's prices.
                                pricingRevision = (market?.pricingRevision ?: 0L).let { current ->
                                    if (priceConditions.normalizedForSave() == market?.priceConditions) current
                                    else current + 1
                                },
                                active = market?.active ?: true,
                                allowsDelivery = allowsDelivery
                            )
                            onSave(newMarket)
                            onDismiss()
                        }
                    }
                }
            ) {
                Text(stringResource(Res.string.market_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.button_cancel))
            }
        }
    )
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

        Button(
            onClick = { onSave(draft.normalizedForSave()) },
            enabled = !isSaving && draft.normalizedForSave() != contacts,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(stringResource(Res.string.button_save))
        }

        // The replies, where the contact row that invites them is -- the same
        // reasoning that puts the wishbox button inside the published-actions card.
        // A "Nachricht in der App" row the seller publishes sends buyers into a
        // thread, and until this button existed the thread was unreachable: the
        // destination was registered in the nav graph with nothing navigating to it,
        // and `AppDrawer`, which once listed every route, is no longer used by
        // either flavor. The seller was being written to and could not answer.
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        TextButton(onClick = onOpenConversations) {
            Icon(
                Icons.AutoMirrored.Filled.Message,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.conversations_open))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .semantics(mergeDescendants = true) { contentDescription = "$label: $value" }
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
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

@Composable
private fun GenerateBuyerLinkCard(
    generatedLink: String?,
    onGenerateLink: () -> Unit,
    onClearLink: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    // Auto-copy to clipboard whenever a new link is generated
    LaunchedEffect(generatedLink) {
        if (generatedLink != null) {
            clipboardManager.setText(AnnotatedString(generatedLink))
            copied = true
        } else {
            copied = false
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(Res.string.buyer_link_card_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(Res.string.buyer_link_card_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onGenerateLink,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(Res.string.buyer_link_generate_button))
            }
            if (generatedLink != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QrCodeImage(
                        content = generatedLink,
                        sizeDp = 200
                    )
                    Text(
                        text = generatedLink,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(generatedLink))
                                copied = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (copied) stringResource(Res.string.buyer_link_copied) else stringResource(Res.string.buyer_link_copy))
                        }
                        OutlinedButton(
                            onClick = { onClearLink() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(Res.string.buyer_link_clear))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatRelativeTime(epochMillis: Long): String {
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    val diffMinutes = ((now - epochMillis) / 60_000).toInt()
    val diffHours = diffMinutes / 60
    val diffDays = diffHours / 24
    return when {
        diffMinutes < 1 -> stringResource(Res.string.time_just_now)
        diffMinutes < 60 -> stringResource(Res.string.time_minutes_ago, diffMinutes)
        diffHours < 24 -> stringResource(Res.string.time_hours_ago, diffHours)
        else -> stringResource(Res.string.time_days_ago, diffDays)
    }
}

@Composable
private fun AccessRequestsCard(
    requests: List<AccessRequest>,
    /** Market id to display name, for naming the stall a request asks about. */
    marketNames: Map<String, String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onApprove: (String) -> Unit,
    onBlock: (String) -> Unit
) {
    var buyerToBlock by remember { mutableStateOf<String?>(null) }

    // The title string carries the count itself, so no `count` here.
    KitCard(
        KitCardSpec(
            id = "requests",
            fold = CardFold(stringResource(Res.string.access_requests_title, requests.size), expanded),
        ),
        onAction = { if (it is KitAction.Toggle) onExpandedChange(it.on) },
    ) {
        if (requests.isEmpty()) {
            Text(
                text = stringResource(Res.string.access_requests_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            requests.forEach { request ->
                val requesterName = request.buyerDisplayName.ifEmpty { stringResource(Res.string.access_requests_anonymous) }
                val requestedAgo = if (request.requestedAt > 0) formatRelativeTime(request.requestedAt) else null
                // An empty marketId means "anywhere" — a single-market seller, or a
                // buyer who deferred the question. An id with no market behind it any
                // more falls back to the id, which is at least traceable.
                val marketLine = if (request.marketId.isEmpty()) {
                    stringResource(Res.string.access_requests_market_any)
                } else {
                    formatString(
                        stringResource(Res.string.access_requests_market_label),
                        marketNames[request.marketId] ?: request.marketId
                    )
                }
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            // Merge name + "requested X ago"; the raw UUID stays visible
                            // but is read out separately only on demand.
                            .semantics(mergeDescendants = true) {
                                contentDescription = listOfNotNull(
                                    requesterName,
                                    request.note.ifEmpty { null },
                                    marketLine,
                                    requestedAgo
                                ).joinToString(", ")
                            }
                    ) {
                        Text(
                            text = requesterName,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        // The buyer's own words, and the heart of this card: a
                        // display name and a UUID are not a person the seller can
                        // recognise, and recognising them is the whole decision.
                        if (request.note.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(Res.string.access_requests_note_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = request.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = marketLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = request.buyerId,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                        if (request.requestedAt > 0) {
                            Text(
                                text = formatRelativeTime(request.requestedAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onApprove(request.buyerId) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(Res.string.access_requests_approve))
                            }
                            OutlinedButton(
                                onClick = { buyerToBlock = request.buyerId },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text(stringResource(Res.string.access_requests_block))
                            }
                        }
                    }
                }
            }
        }
    }

    // Block confirmation dialog
    buyerToBlock?.let { buyerId ->
        AlertDialog(
            onDismissRequest = { buyerToBlock = null },
            title = { Text(stringResource(Res.string.access_requests_block_title)) },
            text = { Text(stringResource(Res.string.access_requests_block_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBlock(buyerId)
                        buyerToBlock = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(Res.string.access_requests_block))
                }
            },
            dismissButton = {
                TextButton(onClick = { buyerToBlock = null }) {
                    Text(stringResource(Res.string.button_cancel))
                }
            }
        )
    }
}

@Composable
private fun BuyerListCard(
    title: String,
    buyers: List<BuyerEntry>,
    emptyText: String,
    actionLabel: String,
    actionColor: androidx.compose.ui.graphics.Color,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAction: (String) -> Unit,
    onBuyerClick: (BuyerEntry) -> Unit = {},
    markets: List<Market> = emptyList(),
    onSetAllowedMarkets: (String, List<String>) -> Unit = { _, _ -> },
) {
    KitCard(
        KitCardSpec(
            id = "buyers-$title",
            fold = CardFold(title, expanded, buyers.size),
        ),
        onAction = { if (it is KitAction.Toggle) onExpandedChange(it.on) },
    ) {
        if (buyers.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            buyers.forEach { entry ->
                BuyerListItem(
                    entry = entry,
                    actionLabel = actionLabel,
                    actionColor = actionColor,
                    onAction = { onAction(entry.id) },
                    onClick = { onBuyerClick(entry) },
                    markets = markets,
                    onSetAllowedMarkets = { scope -> onSetAllowedMarkets(entry.id, scope) }
                )
            }
        }
    }
}

@Composable
private fun BuyerListItem(
    entry: BuyerEntry,
    actionLabel: String,
    actionColor: androidx.compose.ui.graphics.Color,
    onAction: () -> Unit,
    onClick: () -> Unit = {},
    /** The seller's markets, so an approved buyer's eligibility can be edited here. */
    markets: List<Market> = emptyList(),
    onSetAllowedMarkets: (List<String>) -> Unit = {},
) {
    var showScope by remember { mutableStateOf(false) }
    val statusColor = when (entry.status) {
        AccessStatus.APPROVED -> MaterialTheme.colorScheme.primary
        AccessStatus.BLOCKED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (entry.status) {
        AccessStatus.APPROVED -> stringResource(Res.string.buyer_status_approved)
        AccessStatus.BLOCKED -> stringResource(Res.string.buyer_status_blocked)
        AccessStatus.PENDING -> stringResource(Res.string.buyer_status_pending)
        AccessStatus.NONE -> stringResource(Res.string.buyer_status_none)
    }
    val buyerName = entry.displayName.ifBlank { entry.id.take(16) + "\u2026" }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$buyerName, $statusLabel"
                    }
            ) {
                Text(
                    text = buyerName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
                Text(
                    text = if (entry.displayName.isNotBlank()) {
                        "$statusLabel \u00b7 ${entry.id.take(8)}\u2026"
                    } else {
                        statusLabel
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )
                // Only an approved buyer has anywhere to be scoped to, and only
                // when the seller actually runs more than one stall.
                if (entry.status == AccessStatus.APPROVED && markets.size > 1) {
                    Text(
                        text = if (entry.allowedMarkets.isEmpty()) {
                            stringResource(Res.string.eligibility_summary_all)
                        } else {
                            markets.filter { it.id in entry.allowedMarkets }
                                .joinToString(", ") { it.name }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { showScope = !showScope }
                    )
                }
            }
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    color = actionColor
                )
            }
        }

        if (showScope) {
            MarketScopePicker(
                title = stringResource(Res.string.eligibility_title),
                markets = markets,
                selected = entry.allowedMarkets,
                onSelectedChange = onSetAllowedMarkets,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            )
        }
    }
}

// Legacy overload for backward compatibility
@Suppress("DEPRECATION")
@Deprecated("Use the version with separate state flows")
@Composable
fun SellerProfileScreen(
    uiState: SellerProfileUiState,
    onNotificationSettingsClick: () -> Unit = {},
    onLogout: () -> Unit = {},
    onShowPaymentInfo: () -> Unit = {},
    onHidePaymentInfo: () -> Unit = {},
    onShowMarketDialog: (Market?) -> Unit = {},
    onHideMarketDialog: () -> Unit = {},
    onSaveMarket: (Market) -> Unit = {},
    onDeleteMarket: (String) -> Unit = {}
) {
    // Convert legacy state to new state format
    val profileState: AsyncState<SellerProfile> = when {
        uiState.isLoading -> AsyncState.Loading
        uiState.error != null -> AsyncState.Error(uiState.error)
        uiState.profile != null -> AsyncState.Success(uiState.profile)
        else -> AsyncState.Initial
    }

    SellerProfileScreen(
        profileState = profileState,
        statsState = ProfileStats(
            productCount = uiState.productCount,
            orderCount = uiState.orderCount
        ),
        dialogState = ProfileDialogState(
            showMarketDialog = uiState.showMarketDialog,
            editingMarket = uiState.editingMarket,
            showPaymentInfo = uiState.showPaymentInfo
        ),
        isSaving = false,
        onNotificationSettingsClick = onNotificationSettingsClick,
        onLogout = onLogout,
        onShowPaymentInfo = onShowPaymentInfo,
        onHidePaymentInfo = onHidePaymentInfo,
        onShowMarketDialog = onShowMarketDialog,
        onHideMarketDialog = onHideMarketDialog,
        onSaveMarket = onSaveMarket,
        onDeleteMarket = onDeleteMarket
    )
}
