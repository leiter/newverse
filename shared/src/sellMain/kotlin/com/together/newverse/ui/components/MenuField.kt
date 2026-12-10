package com.together.newverse.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.together.newverse.ui.a11y.speakAs

/**
 * A read-only field that opens a menu. The field only shows label and value, and is
 * silent; the layer over it takes the tap and is the one screen-reader stop, a
 * dropdown named by both. (A disabled field made clickable was read as "disabled".)
 */
@Composable
fun MenuField(label: String, value: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(role = Role.DropdownList, onClick = onOpen)
                .speakAs(if (value.isBlank()) label else "$label, $value")
        )
    }
}
