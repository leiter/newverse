package com.together.newverse.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

/** How the on/off is drawn: a switch after the text (a setting), a box before it (a pick). */
@Serializable
enum class ToggleStyle { Switch, Checkbox }

@Serializable
data class ToggleRowSpec(
    val id: String,
    val label: String,
    val on: Boolean,
    /** A line under the label, read with it. */
    val description: String? = null,
    val style: ToggleStyle = ToggleStyle.Switch,
    /** Decorative, before the text; it takes the primary colour while on. */
    val icon: IconRef? = null,
)

const val TOGGLE_ROW = "ToggleRow"
const val PART_TOGGLE = "toggle"

/**
 * A whole-width row that is one switch or checkbox: label, an optional line under
 * it, and the control drawn but no target of its own. A tap anywhere on the row
 * reports `Toggle(id, "toggle", !on)`. A screen reader hears one stop: the label,
 * the line, the role and the state. At least as tall as the touch floor.
 *
 * Disabled and Loading both take no tap; a row has no skeleton, its text is there
 * before its state is.
 */
@Composable
fun ToggleRow(
    spec: ToggleRowSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val enabled = state == KitState.Ready
    val checkbox = spec.style == ToggleStyle.Checkbox
    val dim = if (enabled) 1f else DISABLED_ALPHA
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .kitTag(TOGGLE_ROW, spec.id)
            .toggleable(
                value = spec.on,
                enabled = enabled,
                role = if (checkbox) Role.Checkbox else Role.Switch,
                onValueChange = { onAction(KitAction.Toggle(spec.id, PART_TOGGLE, it)) },
            )
            .padding(vertical = d.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(d.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checkbox) {
            Checkbox(checked = spec.on, onCheckedChange = null, enabled = enabled, modifier = Modifier.clearAndSetSemantics { })
        }
        KitIcons.resolve(spec.icon)?.let {
            Icon(
                it,
                contentDescription = null,
                tint = (if (spec.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = dim),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                spec.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = dim),
            )
            spec.description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim),
                )
            }
        }
        if (!checkbox) {
            Switch(checked = spec.on, onCheckedChange = null, enabled = enabled, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** Material's disabled content alpha. */
private const val DISABLED_ALPHA = 0.38f
