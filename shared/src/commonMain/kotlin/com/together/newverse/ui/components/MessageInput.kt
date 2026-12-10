package com.together.newverse.ui.components

import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconAction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.cd_message
import newverse.shared.generated.resources.messaging_input_hint
import newverse.shared.generated.resources.messaging_send
import org.jetbrains.compose.resources.stringResource

@Composable
fun MessageInput(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val inputLabel = stringResource(Res.string.cd_message)
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = inputLabel },
                placeholder = {
                    Text(stringResource(Res.string.messaging_input_hint))
                },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                enabled = enabled
            )

            IconAction(
                IconActionSpec("message-send", IconRef("send"), stringResource(Res.string.messaging_send), tone = KitTone.Primary),
                { onSend() },
                state = if (enabled && text.isNotBlank()) KitState.Ready else KitState.Disabled,
            )
        }
    }
}
