package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Invitation
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_invitation_accept_from
import newverse.shared.generated.resources.a11y_invitation_reject_from
import newverse.shared.generated.resources.invitation_accept
import newverse.shared.generated.resources.invitation_from
import newverse.shared.generated.resources.invitation_pending_title
import newverse.shared.generated.resources.invitation_reject
import org.jetbrains.compose.resources.stringResource

@Composable
fun PendingInvitationsCard(
    invitations: List<Invitation>,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit
) {
    if (invitations.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(Res.string.invitation_pending_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() }
                )
            }

            invitations.forEach { invitation ->
                val sellerName = invitation.sellerDisplayName.ifEmpty { invitation.sellerId }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.invitation_from, sellerName),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val rejectLabel = stringResource(Res.string.a11y_invitation_reject_from, sellerName)
                            val acceptLabel = stringResource(Res.string.a11y_invitation_accept_from, sellerName)
                            ActionButton(
                                ActionButtonSpec("invitation-reject", stringResource(Res.string.invitation_reject), ButtonVariant.Secondary),
                                { onReject(invitation.id) },
                                modifier = Modifier
                                                                .weight(1f)
                                                                .semantics { contentDescription = rejectLabel },
                            )
                            ActionButton(
                                ActionButtonSpec("invitation-accept", stringResource(Res.string.invitation_accept)),
                                { onAccept(invitation.id) },
                                modifier = Modifier
                                                                .weight(1f)
                                                                .semantics { contentDescription = acceptLabel },
                            )
                        }
                    }
                }
            }
        }
    }
}
