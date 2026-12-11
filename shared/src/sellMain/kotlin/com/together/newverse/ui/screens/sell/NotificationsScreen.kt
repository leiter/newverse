package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.ToggleRowSpec
import com.together.newverse.ui.kit.ToggleRow
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.ui.state.NotificationAction
import com.together.newverse.ui.state.NotificationSettings
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * Notifications settings screen for sellers
 * @param platformContent Optional platform-specific content (e.g., Android service controls)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationSettings: NotificationSettings,
    onAction: (NotificationAction) -> Unit,
    platformContent: @Composable (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .constrainedContentWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Platform-specific content (e.g., Android notification service controls)
        platformContent?.invoke()

        Spacer(modifier = Modifier.height(8.dp))

        // Order Notifications Card
        NotificationCard(id = "orders", title = stringResource(Res.string.seller_notif_section_orders)) {
            NotificationToggleItem(
                id = "new-orders",
                title = stringResource(Res.string.seller_notif_new_orders),
                description = stringResource(Res.string.seller_notif_new_orders_desc),
                checked = notificationSettings.newOrderNotifications,
                onCheckedChange = { onAction(NotificationAction.ToggleNewOrders(it)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            NotificationToggleItem(
                id = "order-updates",
                title = stringResource(Res.string.seller_notif_order_updates),
                description = stringResource(Res.string.seller_notif_order_updates_desc),
                checked = notificationSettings.orderUpdateNotifications,
                onCheckedChange = { onAction(NotificationAction.ToggleOrderUpdates(it)) }
            )
        }

        // Inventory Notifications Card
        NotificationCard(id = "stock", title = stringResource(Res.string.seller_notif_section_stock)) {
            NotificationToggleItem(
                id = "low-stock",
                title = stringResource(Res.string.seller_notif_low_stock),
                description = stringResource(Res.string.seller_notif_low_stock_desc),
                checked = notificationSettings.lowStockNotifications,
                onCheckedChange = { onAction(NotificationAction.ToggleLowStock(it)) }
            )
        }

        // Marketing Notifications Card
        NotificationCard(id = "marketing", title = stringResource(Res.string.seller_notif_section_marketing)) {
            NotificationToggleItem(
                id = "marketing",
                title = stringResource(Res.string.seller_notif_marketing),
                description = stringResource(Res.string.seller_notif_marketing_desc),
                checked = notificationSettings.marketingNotifications,
                onCheckedChange = { onAction(NotificationAction.ToggleMarketing(it)) }
            )
        }

        // Delivery Methods Card
        NotificationCard(
            id = "delivery",
            title = stringResource(Res.string.seller_notif_section_delivery),
            tone = CardTone.Primary,
        ) {
            NotificationToggleItem(
                id = "email",
                title = stringResource(Res.string.seller_notif_email),
                description = stringResource(Res.string.seller_notif_email_desc),
                checked = notificationSettings.emailNotifications,
                icon = IconRef("email"),
                onCheckedChange = { onAction(NotificationAction.ToggleEmail(it)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            NotificationToggleItem(
                id = "push",
                title = stringResource(Res.string.seller_notif_push),
                description = stringResource(Res.string.seller_notif_push_desc),
                checked = notificationSettings.pushNotifications,
                icon = IconRef("notifications"),
                onCheckedChange = { onAction(NotificationAction.TogglePush(it)) }
            )
        }
    }
}

@Composable
private fun NotificationCard(
    id: String,
    title: String,
    tone: CardTone = CardTone.Muted,
    content: @Composable ColumnScope.() -> Unit
) {
    KitCard(KitCardSpec(id, tone, raised = false, padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                // Let TalkBack's next-heading gesture land on each section
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            content()
        }
    }
}

/** One setting: the whole row is the switch, label and description read with its state. */
@Composable
private fun NotificationToggleItem(
    id: String,
    title: String,
    description: String,
    checked: Boolean,
    icon: IconRef = IconRef("notifications"),
    onCheckedChange: (Boolean) -> Unit
) {
    ToggleRow(
        ToggleRowSpec(id, title, checked, description = description, icon = icon),
        { if (it is KitAction.Toggle) onCheckedChange(it.on) },
    )
}
