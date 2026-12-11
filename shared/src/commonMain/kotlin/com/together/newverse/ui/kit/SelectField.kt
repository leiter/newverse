package com.together.newverse.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.together.newverse.ui.a11y.speakAs
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_state_selected
import org.jetbrains.compose.resources.stringResource

@Serializable
data class SelectOption(val id: String, val label: String)

@Serializable
data class SelectFieldSpec(
    val id: String,
    val label: String,
    val options: List<SelectOption>,
    /** The picked option's id; null shows an empty field. */
    val selected: String? = null,
    /** Help under the field. */
    val supporting: String? = null,
)

const val SELECT_FIELD = "SelectField"

/**
 * A labelled field that opens a list of options, of which one is picked: Material's
 * read-only field with a menu under it. Reports `Select(id, optionId)` and nothing
 * else; the open menu is the field's own business. A screen reader hears one stop,
 * a drop-down list named "label, value"; the field drawn underneath is silent (a
 * read-only text field would be read as editable). In the menu the picked option
 * carries a check and is said to be selected.
 *
 * A [SelectFieldSpec.selected] that is no option's id is shown as it is, so a value
 * stored before its option was withdrawn is not silently blanked.
 */
@Composable
fun SelectField(
    spec: SelectFieldSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    var open by rememberSaveable(spec.id) { mutableStateOf(false) }
    val enabled = state == KitState.Ready
    val value = spec.selected?.let { id -> spec.options.firstOrNull { it.id == id }?.label ?: id }.orEmpty()
    val selectedState = stringResource(Res.string.a11y_state_selected)

    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(spec.label) },
            supportingText = spec.supporting?.let { { Text(it) } },
            trailingIcon = { KitIcons.resolve(IconRef("dropdown"))?.let { Icon(it, contentDescription = null) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        Box(
            Modifier
                .matchParentSize()
                .kitTag(SELECT_FIELD, spec.id)
                .clickable(enabled = enabled, role = Role.DropdownList) { open = true }
                .speakAs(if (value.isBlank()) spec.label else "${spec.label}, $value")
        )
        DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            spec.options.forEach { option ->
                val picked = option.id == spec.selected
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = if (picked) {
                        { KitIcons.resolve(IconRef("check"))?.let { Icon(it, contentDescription = null) } }
                    } else null,
                    onClick = {
                        open = false
                        onAction(KitAction.Select(spec.id, option.id))
                    },
                    modifier = Modifier
                        .kitTag(SELECT_FIELD, spec.id, option.id)
                        .semantics {
                            selected = picked
                            if (picked) stateDescription = selectedState
                        },
                )
            }
        }
    }
}
