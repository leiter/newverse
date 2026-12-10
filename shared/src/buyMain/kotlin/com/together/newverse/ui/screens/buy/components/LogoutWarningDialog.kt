package com.together.newverse.ui.screens.buy.components

import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.action_delete_account
import newverse.shared.generated.resources.button_cancel
import newverse.shared.generated.resources.logout_warning_item_basket
import newverse.shared.generated.resources.logout_warning_item_favorites
import newverse.shared.generated.resources.logout_warning_item_profile
import newverse.shared.generated.resources.logout_warning_message
import newverse.shared.generated.resources.logout_warning_orders_preserved
import newverse.shared.generated.resources.logout_warning_title
import org.jetbrains.compose.resources.stringResource

/**
 * Warning dialog shown when a guest user attempts to log out.
 * Informs them exactly what is deleted before they confirm.
 *
 * The "link your account instead" route is deliberately absent while account
 * linking is hidden; without that, offering it here would put the option
 * straight back.
 */
@Composable
fun LogoutWarningDialog(
    onDismiss: () -> Unit,
    onConfirmLogout: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "logout-warning",
            title = stringResource(Res.string.logout_warning_title),
            message = stringResource(Res.string.logout_warning_message),
            confirm = ActionButtonSpec("logout", stringResource(Res.string.action_delete_account), ButtonVariant.NegativeSecondary),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            icon = IconRef("warning"),
            iconTone = KitTone.Negative,
        ),
        onAction = { action ->
            when (action.part) {
                "logout" -> onConfirmLogout()
                "cancel", PART_DISMISS -> onDismiss()
            }
        },
    ) {
        // What goes with the guest account
        Column {
            BulletItem(stringResource(Res.string.logout_warning_item_favorites))
            BulletItem(stringResource(Res.string.logout_warning_item_profile))
            BulletItem(stringResource(Res.string.logout_warning_item_basket))
        }
        Text(
            text = stringResource(Res.string.logout_warning_orders_preserved),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun BulletItem(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .padding(end = 8.dp)
                .clearAndSetSemantics { }
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
