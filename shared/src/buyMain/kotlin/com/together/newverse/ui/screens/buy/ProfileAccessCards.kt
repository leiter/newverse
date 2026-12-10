package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.PART_OPEN
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.util.formatString
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_access_id
import newverse.shared.generated.resources.a11y_current_mode
import newverse.shared.generated.resources.a11y_sending
import newverse.shared.generated.resources.access_request_button
import newverse.shared.generated.resources.access_status_approved
import newverse.shared.generated.resources.access_status_blocked
import newverse.shared.generated.resources.access_status_none
import newverse.shared.generated.resources.access_status_pending
import newverse.shared.generated.resources.action_favorites
import newverse.shared.generated.resources.action_orders
import newverse.shared.generated.resources.action_payment
import newverse.shared.generated.resources.action_help
import newverse.shared.generated.resources.button_ok
import newverse.shared.generated.resources.payment_cash_only_info
import newverse.shared.generated.resources.mode_demo
import newverse.shared.generated.resources.mode_production
import newverse.shared.generated.resources.quick_actions_title
import newverse.shared.generated.resources.seller_connection_scan_qr
import com.together.newverse.domain.model.SellerContact
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.icon
import org.jetbrains.compose.resources.stringResource

// Whether this buyer may order from the seller, and the quick actions.


@Composable
internal fun AccessStatusCard(
    accessStatus: AccessStatus,
    isDemoMode: Boolean,
    buyerId: String,
    isRequestingAccess: Boolean = false,
    sellerContacts: List<SellerContact> = emptyList(),
    /** See [CustomerProfileScreenModern]; null leaves in-app rows out. */
    onOpenInAppMessage: (() -> Unit)? = null,
    onRequestAccess: () -> Unit = {},
    onScanQrCode: () -> Unit = {}
) {
    val statusNone = stringResource(Res.string.access_status_none)
    val statusPending = stringResource(Res.string.access_status_pending)
    val statusApproved = stringResource(Res.string.access_status_approved)
    val statusBlocked = stringResource(Res.string.access_status_blocked)

    val (containerColor, contentColor, message) = when (accessStatus) {
        AccessStatus.NONE -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            statusNone
        )
        AccessStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            statusPending
        )
        AccessStatus.APPROVED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            statusApproved
        )
        AccessStatus.BLOCKED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            statusBlocked
        )
    }

    // Demo mode is simply "access not yet approved", so this card is also the
    // mode indicator - there is no second source for it.
    val modeText = if (isDemoMode) {
        stringResource(Res.string.mode_demo)
    } else {
        stringResource(Res.string.mode_production)
    }
    val modeDescription = formatString(stringResource(Res.string.a11y_current_mode), modeText)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = modeText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                // Named as a mode, and announced when it flips while the screen is open.
                modifier = Modifier.semantics {
                    contentDescription = modeDescription
                    liveRegion = LiveRegionMode.Polite
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when (accessStatus) {
                        AccessStatus.APPROVED -> Icons.Filled.CheckCircle
                        AccessStatus.BLOCKED -> Icons.Filled.Close
                        else -> Icons.Filled.Info
                    },
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    // Status changes (e.g. after requesting access) are announced.
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            if (buyerId.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                val accessIdLabel = stringResource(Res.string.a11y_access_id, buyerId)
                Text(
                    text = buyerId,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.7f),
                    // Frame the raw id so a screen reader does not just spell it out unlabelled.
                    modifier = Modifier.semantics { contentDescription = accessIdLabel }
                )
            }
            // The buyer who most needs to reach the seller is the one who cannot
            // order yet and wants to ask how to become a customer — and they are
            // exactly who the top-bar shortcut is hidden from. Put it here, where
            // the question arises, rather than leaving them to find About.
            // A row the app answers itself is only worth drawing when there is
            // somewhere to send it. Deliberately offered to an unapproved buyer:
            // this card exists for the person who cannot order yet and wants to ask
            // how to become a customer, and a thread they can be answered in is
            // exactly what they need -- and is far less exposed than the seller's
            // phone number, since it lives in the app and can be blocked.
            val shownContacts = sellerContacts.filter {
                !it.channel.opensInApp || onOpenInAppMessage != null
            }
            if (accessStatus != AccessStatus.APPROVED && shownContacts.isNotEmpty()) {
                val uriHandler = LocalUriHandler.current
                Spacer(modifier = Modifier.height(8.dp))
                // FlowRow, not Row: the seller sets how many contact channels
                // there are and how long each label is, so a single line is a
                // promise this card cannot keep -- anything past the card's width
                // was simply cut off, with no scroll to reach it. Wrapping keeps
                // every channel tappable at any count and any font scale.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    // Keeps what the Row stated: within a line, centre the items
                    // on each other rather than hanging them from the top.
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    shownContacts.forEach { contact ->
                        val label = contact.label.ifBlank { contact.channel.displayName() }
                        val open: () -> Unit = {
                            if (contact.channel.opensInApp) {
                                onOpenInAppMessage?.invoke()
                            } else {
                                uriHandler.openUri(contact.toUri())
                            }
                        }
                        TextButton(onClick = open) {
                            Icon(
                                contact.channel.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = contentColor
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, color = contentColor)
                        }
                    }
                }
            }

            // Nothing stated here any more about profile data the request "still
            // needs". It does not need any: tapping the button opens a sheet that asks
            // for the name and the optional note the seller's decision actually rests
            // on, and that sheet is where a missing name is raised. Telling the buyer
            // in advance what a form will ask them was only ever necessary because the
            // form was somewhere else.
            if (accessStatus != AccessStatus.APPROVED) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (accessStatus == AccessStatus.NONE) {
                        val sendingLabel = stringResource(Res.string.a11y_sending)
                        Button(
                            onClick = onRequestAccess,
                            enabled = !isRequestingAccess,
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    if (isRequestingAccess) stateDescription = sendingLabel
                                }
                        ) {
                            if (isRequestingAccess) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(Res.string.access_request_button))
                        }
                    }
                    OutlinedButton(
                        onClick = onScanQrCode
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBox,
                            contentDescription = stringResource(Res.string.seller_connection_scan_qr)
                        )
                    }
                }
            }
        }
    }
}

// ... (rest of the file is unchanged) ...

@Composable
internal fun QuickActionsCard(
    onNavigateToOrders: () -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {}
) {
    var showPaymentDialog by remember { mutableStateOf(false) }

    // Payment info dialog
    if (showPaymentDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = {
                Text(
                    text = stringResource(Res.string.action_payment),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(stringResource(Res.string.payment_cash_only_info))
            },
            confirmButton = {
                TextButton(onClick = { showPaymentDialog = false }) {
                    Text(stringResource(Res.string.button_ok))
                }
            }
        )
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(Res.string.quick_actions_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionRow(
                icon = Icons.AutoMirrored.Default.List,
                text = stringResource(Res.string.action_orders),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            ) { onNavigateToOrders() }

            QuickActionRow(
                icon = Icons.Outlined.FavoriteBorder,
                text = stringResource(Res.string.action_favorites),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            ) { onNavigateToFavorites() }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionRow(
                icon = Icons.Default.AccountBox,
                text = stringResource(Res.string.action_payment),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            ) { showPaymentDialog = true }

            QuickActionRow(
                icon = Icons.Default.Info,
                text = stringResource(Res.string.action_help),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                modifier = Modifier.weight(1f)
            ) { onNavigateToAbout() }
        }
    }
}

@Composable
internal fun QuickActionRow(
    icon: ImageVector,
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    KitCard(
        KitCardSpec("quick-$text", clickLabel = text),
        onAction = { if (it.part == PART_OPEN) onClick() },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
