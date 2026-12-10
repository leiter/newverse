package com.together.newverse.ui.kit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_state_selected
import newverse.shared.generated.resources.a11y_state_unselected
import org.jetbrains.compose.resources.stringResource

/**
 * One chip. [icon] leads it while it is on (a check when not given; a chip that is on
 * but subtracting says so with its own icon *and* label). [spokenLabel] replaces the
 * label for a screen reader when the label alone is too short ("Alle 16" → "Alle,
 * 16 Artikel").
 */
@Serializable
data class ChipSpec(
    val id: String,
    val label: String,
    val selected: Boolean,
    val icon: IconRef? = null,
    val spokenLabel: String? = null,
)

/**
 * Single: one answer to one question, read as a group of radio buttons ("1 of 3").
 * Multi: independent switches, read as checkboxes, never as "1 of n".
 */
@Serializable
enum class ChipChoice { Single, Multi }

@Serializable
data class ChipRowSpec(
    val id: String,
    val chips: List<ChipSpec>,
    val choice: ChipChoice = ChipChoice.Multi,
    /** True: the chips wrap onto more lines. False: one line that scrolls sideways. */
    val wrap: Boolean = false,
)

const val CHIP_ROW = "ChipRow"

/**
 * A row of filter or choice chips. A tap reports `Toggle(rowId, chipId, on)` with
 * the state the chip asks for; what that means (a single choice ignoring "off", a
 * filter cycling) is the host's. A chip that is on is filled in the primary role and
 * led by its icon, so it does not depend on colour alone. Disabled and Loading take
 * no taps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(
    spec: ChipRowSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val single = spec.choice == ChipChoice.Single
    val rowModifier = modifier
        .kitTag(CHIP_ROW, spec.id)
        .then(if (single) Modifier.selectableGroup() else Modifier)
    val chips: @Composable () -> Unit = {
        spec.chips.forEach { chip -> Chip(spec.id, chip, single, state == KitState.Ready, onAction) }
    }
    if (spec.wrap) {
        FlowRow(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(d.spacing.s),
        ) { chips() }
    } else {
        Row(
            modifier = rowModifier.horizontalScroll(rememberScrollState()).padding(PaddingValues(horizontal = d.spacing.xs)),
            horizontalArrangement = Arrangement.spacedBy(d.spacing.s),
        ) { chips() }
    }
}

@Composable
private fun Chip(rowId: String, chip: ChipSpec, single: Boolean, enabled: Boolean, onAction: (KitAction) -> Unit) {
    val d = AppTheme.dimens
    val selectedState = stringResource(Res.string.a11y_state_selected)
    val unselectedState = stringResource(Res.string.a11y_state_unselected)
    val interaction = remember { MutableInteractionSource() }
    val shape = FilterChipDefaults.shape
    FilterChip(
        selected = chip.selected,
        onClick = { onAction(KitAction.Toggle(rowId, chip.id, !chip.selected)) },
        enabled = enabled,
        label = { Text(chip.label) },
        leadingIcon = if (chip.selected) {
            {
                KitIcons.resolve(chip.icon ?: IconRef("check"))?.let {
                    Icon(it, contentDescription = null, modifier = Modifier.size(d.spacing.l))
                }
            }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        interactionSource = interaction,
        modifier = Modifier
            .focusRing(shape, interaction)
            .kitTag(CHIP_ROW, rowId, chip.id)
            .semantics {
                if (single) role = Role.RadioButton
                // Words, not the platform's "checkbox, not checked".
                stateDescription = if (chip.selected) selectedState else unselectedState
                chip.spokenLabel?.let { contentDescription = it }
            },
    )
}
