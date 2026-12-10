package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.components.QrCodeImage
import com.together.newverse.ui.navigation.PlatformAction
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AddBuyerContactScreen(
    onNavigateBack: () -> Unit,
    onPlatformAction: (PlatformAction) -> Unit = {},
    viewModel: BuyerContactsViewModel = koinViewModel()
) {
    val myUserId by viewModel.currentUserId.collectAsState()
    var contactIdInput by remember { mutableStateOf("") }
    var contactNameInput by remember { mutableStateOf("") }

    val deepLink = "newverse://contact?buyerId=$myUserId"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .constrainedContentWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            // Your ID section
            KitCard(KitCardSpec("contacts-your-id", CardTone.Muted, raised = false, padding = CardPadding.None), {}) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(Res.string.contacts_your_id),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )

                    Spacer(Modifier.height(8.dp))

                    // QR Code
                    if (myUserId.isNotEmpty()) {
                        QrCodeImage(
                            content = deepLink,
                            sizeDp = 200
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    val contactIdLabel = stringResource(Res.string.a11y_contact_id, myUserId)
                    Text(
                        text = myUserId,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { contentDescription = contactIdLabel }
                    )

                    Spacer(Modifier.height(8.dp))

                    ActionButton(
                        ActionButtonSpec("share-link", stringResource(Res.string.contacts_share), ButtonVariant.Secondary, IconRef("share")),
                        { onPlatformAction(PlatformAction.ShareText(deepLink)) },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Add contact manually
            KitCard(KitCardSpec("contacts-enter-id", raised = false, padding = CardPadding.None), {}) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.contacts_enter_id),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )

                    InputField(
                        InputFieldSpec("contact-id", stringResource(Res.string.label_id), contactIdInput),
                        onAction = { if (it is KitAction.TextChange) contactIdInput = it.text },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    InputField(
                        InputFieldSpec("contact-name", stringResource(Res.string.label_name), contactNameInput, kind = InputKind.Name),
                        onAction = { if (it is KitAction.TextChange) contactNameInput = it.text },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    ActionButton(
                        ActionButtonSpec("contacts-add", stringResource(Res.string.contacts_add)),
                        {
                            if (contactIdInput.isNotBlank()) {
                                viewModel.addContact(contactIdInput.trim(), contactNameInput.trim())
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        state = if (contactIdInput.isNotBlank()) KitState.Ready else KitState.Disabled,
                    )
                }
            }
        }
}

