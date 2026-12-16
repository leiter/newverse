package com.together.newverse.ui.screens.common

import com.together.newverse.ui.brand.bundledIconPainter
import newverse.shared.generated.resources.debug_brand_switcher
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.ChipSpec
import com.together.newverse.ui.kit.ChipRowSpec
import com.together.newverse.ui.kit.ChipRow
import com.together.newverse.ui.kit.ChipChoice
import com.together.newverse.data.fake.FakeBackendSession
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import newverse.shared.generated.resources.nav_kit_catalogue
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.data.brand.BundledBrands
import com.together.newverse.ui.brand.brandWordmark
import com.together.newverse.ui.brand.brandText
import com.together.newverse.ui.brand.BrandImpressum
import com.together.newverse.ui.brand.LocalBrandIdentity
import com.together.newverse.ui.brand.inLanguage
import androidx.compose.ui.text.intl.Locale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.about_contact_title
import newverse.shared.generated.resources.about_impressum_address_label
import newverse.shared.generated.resources.about_impressum_owner_label
import newverse.shared.generated.resources.about_impressum_represented_label
import newverse.shared.generated.resources.about_impressum_title
import newverse.shared.generated.resources.about_mission_text
import newverse.shared.generated.resources.about_mission_title
import newverse.shared.generated.resources.about_privacy_button
import newverse.shared.generated.resources.about_privacy_description
import newverse.shared.generated.resources.about_privacy_intro
import newverse.shared.generated.resources.about_privacy_title
import newverse.shared.generated.resources.action_call
import newverse.shared.generated.resources.action_email
import newverse.shared.generated.resources.app_established
import newverse.shared.generated.resources.app_tagline_full
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import com.together.newverse.domain.model.ContactChannel
import com.together.newverse.domain.model.SellerContact
import com.together.newverse.domain.model.SellerContactDirectory
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.components.icon
import org.jetbrains.compose.resources.stringResource

@Composable
fun AboutScreenModern(
    onBackClick: () -> Unit = {},
    /**
     * What the seller has published. Empty — not loaded yet, offline, or nothing
     * entered — falls back to the bundled strings, so a cold start on a bad
     * connection still shows a way to get in touch.
     *
     * This is the directory: everything, including each market's own contacts,
     * and shown to every buyer. The top bar is the shortcut and is narrower.
     */
    contacts: SellerContactDirectory = SellerContactDirectory(),
    /**
     * What to do about a contact the app answers itself rather than handing to the
     * platform -- `ContactChannel.IN_APP_MESSAGE`, which opens the buyer's thread
     * with the seller.
     *
     * Null means this build has nowhere to send it, and such rows are then left out
     * of the list entirely rather than drawn as a button that does nothing. That is
     * the sell flavor, which shows this same screen and whose user *is* the seller,
     * and a buy build that has no seller or no signed-in buyer to address a thread
     * with.
     */
    onOpenInAppMessage: (() -> Unit)? = null,
    /** Opens the kit catalogue. Null, as in every release build, hides the way in. */
    onOpenKitCatalogue: (() -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    val uriHandler = LocalUriHandler.current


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
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Hero Section
                HeroSection()

                // Contact Card
                ContactCard(
                    uriHandler = uriHandler,
                    contacts = contacts,
                    onOpenInAppMessage = onOpenInAppMessage,
                )

                // Legal Information Card: the stored identity's Impressum, else the pack's
                (LocalBrandIdentity.current.impressum ?: BundledBrands.current.value.identity.impressum)
                    ?.let { LegalInfoCard(it) }

                // Privacy Policy Card
                PrivacyCard(uriHandler = uriHandler)

                // Mission Statement
                MissionCard()

                onOpenKitCatalogue?.let { open ->
                    ActionButton(
                        ActionButtonSpec("kit-catalogue", stringResource(Res.string.nav_kit_catalogue), ButtonVariant.Text),
                        { open() }
                    )
                }

                // Debug builds in fake mode carry every brand pack: swap between them live.
                if (FakeBackendSession.current != null && BundledBrands.ids.size > 1) {
                    DebugBrandSwitcher()
                }
            }
        }
    }
}

@Composable
private fun HeroSection() {
    KitCard(KitCardSpec("about-hero", padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo/Icon
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Image(
                    painter = bundledIconPainter(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
            }


            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = brandWordmark(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = brandText(LocalBrandIdentity.current.tagline, Res.string.app_tagline_full),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // The founding year, only when the brand names one.
            (LocalBrandIdentity.current.established ?: BundledBrands.current.value.identity.established)?.let { year ->
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(Res.string.app_established, year),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactCard(
    uriHandler: androidx.compose.ui.platform.UriHandler,
    contacts: SellerContactDirectory,
    /** See [AboutScreenModern]; null leaves in-app rows out of the list. */
    onOpenInAppMessage: (() -> Unit)? = null,
) {
    // One decision about a row, made once for the two places that draw one.
    val isShown: (SellerContact) -> Boolean = { contact ->
        contact.isUsable && (!contact.channel.opensInApp || onOpenInAppMessage != null)
    }
    val openContact: (SellerContact) -> Unit = { contact ->
        if (contact.channel.opensInApp) {
            onOpenInAppMessage?.invoke()
        } else {
            uriHandler.openUri(contact.toUri())
        }
    }
    // Whether anything would actually be drawn, which is not the same question as
    // `SellerContactDirectory.isEmpty`: a directory holding nothing but an in-app row
    // is not empty, and yet in a build with nowhere to send one -- the sell flavor,
    // which shows this same screen -- every row would be filtered out and the card
    // would stand there with a heading and no contacts. The fallback numbers belong
    // in that case too.
    val hasShownContacts = contacts.sellerContacts.any(isShown) ||
        contacts.marketContacts.values.any { list -> list.any(isShown) }
    KitCard(KitCardSpec("about-contact-title", CardTone.Muted, padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Default.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                }

                Text(
                    text = stringResource(Res.string.about_contact_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nothing published yet: the brand's own contact, from the stored identity
            // or else the build's pack. Dial what is shown.
            val fallback = LocalBrandIdentity.current.contact ?: BundledBrands.current.value.identity.contact
            val fallbackPhone = fallback?.phone.orEmpty()
            val fallbackEmail = fallback?.email.orEmpty()

            if (!hasShownContacts) {
                if (fallbackPhone.isNotBlank()) {
                    ContactLine(
                        icon = Icons.Default.Phone,
                        text = fallbackPhone,
                        actionLabel = stringResource(Res.string.action_call),
                        onClick = {
                            uriHandler.openUri(
                                ContactChannel.PHONE.scheme + ContactChannel.PHONE.normalize(fallbackPhone)
                            )
                        }
                    )
                }
                if (fallbackPhone.isNotBlank() && fallbackEmail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (fallbackEmail.isNotBlank()) {
                    ContactLine(
                        icon = Icons.Default.Email,
                        text = fallbackEmail,
                        actionLabel = stringResource(Res.string.action_email),
                        onClick = { uriHandler.openUri(ContactChannel.EMAIL.scheme + fallbackEmail) }
                    )
                }
            } else {
                contacts.sellerContacts.filter(isShown).forEach { contact ->
                    ContactLine(
                        icon = contact.channel.icon(),
                        // An in-app row stores no value, so the channel's own name is
                        // all there is to fall back on when the seller left the label
                        // blank -- a row reading "" would otherwise be a blank line.
                        text = contact.label.ifBlank {
                            contact.value.ifBlank { contact.channel.displayName() }
                        },
                        actionLabel = contact.channel.displayName(),
                        onClick = { openContact(contact) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Each market as its own group — a stall's number only means
                // something next to the stall's name.
                contacts.marketContacts.forEach { (marketId, marketContacts) ->
                    val usable = marketContacts.filter(isShown)
                    if (usable.isEmpty()) return@forEach
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = contacts.marketNames[marketId].orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    usable.forEach { contact ->
                        ContactLine(
                            icon = contact.channel.icon(),
                            text = contact.label.ifBlank {
                                contact.value.ifBlank { contact.channel.displayName() }
                            },
                            actionLabel = contact.channel.displayName(),
                            onClick = { openContact(contact) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

        }
    }
}

@Composable
private fun LegalInfoCard(impressum: BrandImpressum) {
    KitCard(KitCardSpec("about-impressum-title", padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                }

                Text(
                    text = stringResource(Res.string.about_impressum_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            InfoSection(
                title = stringResource(Res.string.about_impressum_owner_label),
                content = impressum.owner
            )

            Spacer(modifier = Modifier.height(12.dp))

            InfoSection(
                title = stringResource(Res.string.about_impressum_address_label),
                content = impressum.address
            )

            if (impressum.representedBy.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))

                InfoSection(
                    title = stringResource(Res.string.about_impressum_represented_label),
                    content = impressum.representedBy
                )
            }
        }
    }
}

@Composable
private fun PrivacyCard(uriHandler: androidx.compose.ui.platform.UriHandler) {
    KitCard(KitCardSpec("about-privacy-title", padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                }

                Text(
                    text = stringResource(Res.string.about_privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(Res.string.about_privacy_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.about_privacy_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            // The brand's policy in this language, else the bundled one.
            val privacyUrl = LocalBrandIdentity.current.privacyUrl.inLanguage(Locale.current.language)
                ?: BundledBrands.current.value.identity.privacyUrl.inLanguage(Locale.current.language)
                ?: ""
            OutlinedButton(
                onClick = {
                    if (privacyUrl.isNotEmpty()) uriHandler.openUri(privacyUrl)
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = ButtonDefaults.outlinedButtonBorder.copy(
                    brush = Brush.linearGradient(
                        colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
                    )
                )
            ) {
                Text(stringResource(Res.string.about_privacy_button))
            }
        }
    }
}

@Composable
private fun MissionCard() {
    KitCard(KitCardSpec("about-mission-title", CardTone.Primary, padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.Favorite,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(Res.string.about_mission_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = brandText(LocalBrandIdentity.current.mission, Res.string.about_mission_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun ContactRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoSection(
    title: String,
    content: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 22.sp
        )
    }
}

/**
 * One tappable way to reach the seller.
 *
 * Extracted because the published list, each market's group and the bundled
 * fallback are the same row three times, and they used to drift: the dialled
 * number was a literal that no longer matched the number on screen.
 */
@Composable
private fun ContactLine(
    icon: ImageVector,
    text: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp)
        )
    }
}

/**
 * Swaps the bundled brand pack while the app runs (debug builds, fake mode only):
 * theme, name, logo and Impressum change at once; what a seller stored in Firebase
 * would still win, but fake mode stores none. See brands/README.md.
 */
@Composable
private fun DebugBrandSwitcher() {
    val current by BundledBrands.current.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.debug_brand_switcher),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        ChipRow(
            ChipRowSpec(
                id = "debug-brand",
                chips = BundledBrands.ids.map { id ->
                    ChipSpec(id, BundledBrands.pack(id)?.identity?.displayName ?: id, selected = id == current.id)
                },
                choice = ChipChoice.Single,
                wrap = true,
            ),
            { action -> if (action is KitAction.Toggle && action.on) BundledBrands.select(action.part) },
        )
    }
}
