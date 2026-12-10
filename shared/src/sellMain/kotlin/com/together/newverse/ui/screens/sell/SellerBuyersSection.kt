package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.ChipChoice
import com.together.newverse.ui.kit.ChipSpec
import com.together.newverse.ui.kit.ChipRowSpec
import com.together.newverse.ui.kit.ChipRow
import androidx.compose.ui.semantics.Role
import com.together.newverse.ui.a11y.speakAs
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.theme.AppTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.AccessRequest
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.Market
import com.together.newverse.ui.kit.CardFold
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.components.QrCodeImage
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.eligibility_title
import newverse.shared.generated.resources.eligibility_summary_all
import newverse.shared.generated.resources.*
import androidx.compose.material3.HorizontalDivider
import com.together.newverse.util.formatString
import org.jetbrains.compose.resources.stringResource

// Who may order: invitations, the buyer link, access requests, and the approved
// and blocked buyer lists.

@Composable
internal fun InvitationCard(
    invitationState: InvitationManagementState,
    onGenerateInvitation: (Int) -> Unit,
    onRevokeInvitation: (String) -> Unit,
    onSendInvitationToBuyer: (String) -> Unit
) {
    var buyerIdInput by remember { mutableStateOf("") }
    var selectedExpiryMinutes by remember { mutableIntStateOf(1440) }

    KitCard(KitCardSpec("invitation"), onAction = {}) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)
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
                ChipRow(
                    ChipRowSpec(
                        id = "invitation-expiry",
                        chips = listOf(
                            60 to Res.string.invitation_expiry_1h,
                            1440 to Res.string.invitation_expiry_24h,
                            2880 to Res.string.invitation_expiry_48h
                        ).map { (minutes, labelRes) ->
                            ChipSpec("$minutes", stringResource(labelRes), selectedExpiryMinutes == minutes)
                        },
                        choice = ChipChoice.Single,
                        wrap = true,
                    ),
                    onAction = { selectedExpiryMinutes = it.part.toInt() },
                    modifier = Modifier.weight(1f),
                )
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
                        ActionButton(
                            ActionButtonSpec("revoke-invitation", stringResource(Res.string.invitation_revoke), ButtonVariant.Secondary),
                            { onRevokeInvitation(invitationState.currentInvitation.id) },
                            modifier = Modifier.weight(1f)
                        )
                        ActionButton(
                            ActionButtonSpec("regenerate-invitation", stringResource(Res.string.invitation_generate)),
                            { onGenerateInvitation(selectedExpiryMinutes) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                ActionButton(
                    ActionButtonSpec("generate-invitation", stringResource(Res.string.invitation_generate)),
                    { onGenerateInvitation(selectedExpiryMinutes) },
                    modifier = Modifier.fillMaxWidth(),
                    state = if (invitationState.isGenerating) KitState.Loading else KitState.Ready
                )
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
                InputField(
                    InputFieldSpec("invite-buyer", stringResource(Res.string.invitation_buyer_id_hint), buyerIdInput, ime = InputIme.Send),
                    { if (it is KitAction.TextChange) buyerIdInput = it.text },
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    ActionButtonSpec("send-invitation", stringResource(Res.string.invitation_send)),
                    {
                        onSendInvitationToBuyer(buyerIdInput.trim())
                        buyerIdInput = ""
                    },
                    state = when {
                        invitationState.isSendingToBuyer -> KitState.Loading
                        buyerIdInput.isNotBlank() -> KitState.Ready
                        else -> KitState.Disabled
                    }
                )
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

@Composable
internal fun GenerateBuyerLinkCard(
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

    KitCard(KitCardSpec("buyer-link"), onAction = {}) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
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
            ActionButton(
                ActionButtonSpec("generate-link", stringResource(Res.string.buyer_link_generate_button)),
                { onGenerateLink() },
                modifier = Modifier.fillMaxWidth()
            )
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
                        ActionButton(
                            ActionButtonSpec(
                                "copy-link",
                                stringResource(if (copied) Res.string.buyer_link_copied else Res.string.buyer_link_copy),
                                ButtonVariant.Secondary
                            ),
                            {
                                clipboardManager.setText(AnnotatedString(generatedLink))
                                copied = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ActionButton(
                            ActionButtonSpec("clear-link", stringResource(Res.string.buyer_link_clear), ButtonVariant.Secondary),
                            { onClearLink() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun formatRelativeTime(epochMillis: Long): String {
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
internal fun AccessRequestsCard(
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
                KitCard(KitCardSpec("request-${request.buyerId}", raised = false, padding = CardPadding.Compact), onAction = {}) {
                    Column {
                        // The request, as one stop; the raw UUID stays visible but is not
                        // read. The buttons below are stops of their own.
                        Column(
                            modifier = Modifier.speakAs(
                                listOfNotNull(
                                    requesterName,
                                    request.note.ifEmpty { null },
                                    marketLine,
                                    requestedAgo
                                ).joinToString(", ")
                            )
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
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Each says whom: "Freischalten, Mandy", not one of many
                            // "Freischalten" down the list.
                            val approveLabel = stringResource(Res.string.access_requests_approve)
                            val blockLabel = stringResource(Res.string.access_requests_block)
                            ActionButton(
                                ActionButtonSpec("approve-${request.buyerId}", approveLabel, spokenLabel = "$approveLabel, $requesterName"),
                                { onApprove(request.buyerId) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                ActionButtonSpec(
                                    "block-${request.buyerId}",
                                    blockLabel,
                                    ButtonVariant.NegativeSecondary,
                                    spokenLabel = "$blockLabel, $requesterName",
                                ),
                                { buyerToBlock = request.buyerId },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Block confirmation dialog
    buyerToBlock?.let { buyerId ->
        KitDialog(
            KitDialogSpec(
                id = "block-buyer",
                title = stringResource(Res.string.access_requests_block_title),
                message = stringResource(Res.string.access_requests_block_message),
                confirm = ActionButtonSpec("block", stringResource(Res.string.access_requests_block), ButtonVariant.Negative),
                others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            ),
            onAction = {
                if (it.part == "block") onBlock(buyerId)
                buyerToBlock = null
            }
        )
    }
}

@Composable
internal fun BuyerListCard(
    title: String,
    buyers: List<BuyerEntry>,
    emptyText: String,
    actionLabel: String,
    actionVariant: ButtonVariant,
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
                    actionVariant = actionVariant,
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
internal fun BuyerListItem(
    entry: BuyerEntry,
    actionLabel: String,
    actionVariant: ButtonVariant,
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
    KitCard(KitCardSpec("buyer-${entry.id}", raised = false, padding = CardPadding.Compact), onAction = {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Name and status are one stop that opens the buyer; the scope line
                // below is a button of its own, so it is outside this stop.
                Column(
                    modifier = Modifier
                        .clickable(onClick = onClick)
                        .speakAs("$buyerName, $statusLabel")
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
                }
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
                        modifier = Modifier.clickable(
                            onClickLabel = stringResource(Res.string.eligibility_title),
                            role = Role.Button,
                        ) { showScope = !showScope }
                    )
                }
            }
            ActionButton(
                ActionButtonSpec("action-${entry.id}", actionLabel, actionVariant, spokenLabel = "$actionLabel, $buyerName"),
                { onAction() },
            )
        }

        if (showScope) {
            MarketScopePicker(
                title = stringResource(Res.string.eligibility_title),
                markets = markets,
                selected = entry.allowedMarkets,
                onSelectedChange = onSetAllowedMarkets,
                modifier = Modifier.padding(top = AppTheme.dimens.spacing.s)
            )
        }
    }
}
