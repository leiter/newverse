package com.together.newverse.ui.kit

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.util.formatString
import com.together.newverse.util.rememberKeyboardManager
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.cd_decrease_quantity
import newverse.shared.generated.resources.cd_increase_quantity
import newverse.shared.generated.resources.cd_quantity_input
import newverse.shared.generated.resources.cd_quantity_input_unit
import org.jetbrains.compose.resources.stringResource

/** Compact sits in a card beside a button; Regular stands on its own line. */
@Serializable
enum class StepperSize { Compact, Regular }

/**
 * An amount to order: typed, or stepped by one with − and + for articles sold by
 * the piece. Weight-based articles are typed only, with decimals.
 */
@Serializable
data class QuantityStepperSpec(
    /** Also the component id in tags and actions; the article id where there is one. */
    val id: String,
    val amount: Double,
    val unit: String,
    val weightBased: Boolean,
    val size: StepperSize = StepperSize.Regular,
)

const val QUANTITY_STEPPER = "QuantityStepper"

/**
 * Reports [KitAction.ValueChange] for every accepted edit or step and
 * [KitAction.Focus] for the field, both on part [PART_AMOUNT].
 *
 * The whole container puts the caret in the field and selects what is there, so the
 * first digit typed replaces the old amount; a tap on the digits places the caret as
 * usual. A screen reader goes amount, +, − (the stepper is its own traversal group),
 * and the unit is said with the field's label rather than as a stop of its own.
 */
@Composable
fun QuantityStepper(
    spec: QuantityStepperSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val compact = spec.size == StepperSize.Compact
    val enabled = state == KitState.Ready
    val keyboardManager = rememberKeyboardManager()
    val focusRequester = remember { FocusRequester() }
    val change by rememberUpdatedState { value: Double -> onAction(KitAction.ValueChange(spec.id, PART_AMOUNT, value)) }

    // Rebuilt whenever the amount changes from outside -- −, +, another article --
    // with the caret at the end: typing goes through the same path, and at offset 0
    // the second digit typed would land in front of the first.
    var field by remember(spec.amount, spec.id) {
        val text = formatQuantity(spec.amount, spec.weightBased)
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    // Held in a handle: the pointerInput block is made once and would otherwise keep
    // writing into the `field` of the composition it was made in.
    val focusAndSelectAll by rememberUpdatedState({
        if (enabled) {
            focusRequester.requestFocus()
            field = field.copy(selection = TextRange(0, field.text.length))
        }
    })

    val fieldLabel = if (spec.weightBased) {
        formatString(stringResource(Res.string.cd_quantity_input_unit), spec.unit)
    } else {
        stringResource(Res.string.cd_quantity_input)
    }
    val increaseLabel = stringResource(Res.string.cd_increase_quantity)
    val decreaseLabel = stringResource(Res.string.cd_decrease_quantity)

    val buttonSize = if (compact) d.spacing.x3l + d.spacing.xs else d.spacing.x5l
    // Room kept where − and + would be, so a weight-based field sits where a
    // piece-based one does.
    val sideSlot = if (compact) (if (spec.weightBased) d.spacing.l else buttonSize) else d.spacing.x5l

    Surface(
        shape = RoundedCornerShape(d.radius.m),
        color = if (compact) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .kitTag(QUANTITY_STEPPER, spec.id)
            .semantics { isTraversalGroup = true }
            // pointerInput, not clickable: clickable would add an unlabelled stop
            // around a labelled field, and a ripple a text field does not have.
            .pointerInput(Unit) { detectTapGestures { focusAndSelectAll() } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(if (compact) d.spacing.xs else d.spacing.s),
            horizontalArrangement = if (compact) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(sideSlot), contentAlignment = Alignment.Center) {
                if (!spec.weightBased) {
                    IconButton(
                        onClick = { change((spec.amount - 1.0).coerceAtLeast(0.0)) },
                        enabled = enabled,
                        modifier = Modifier
                            .size(buttonSize)
                            .kitTag(QUANTITY_STEPPER, spec.id, PART_DECREASE)
                            .semantics { traversalIndex = 2f; contentDescription = decreaseLabel },
                    ) {
                        Text(
                            "-",
                            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                }
            }

            Row(
                modifier = if (compact) Modifier.weight(1f) else Modifier,
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // No Copy/Paste popup on a long press: it would cover the buttons,
                // and nobody pastes an amount.
                NoTextSelectionMenu {
                    BasicTextField(
                        value = field,
                        onValueChange = { typed ->
                            val accepted = filterAmountInput(field.text, typed.text) ?: return@BasicTextField
                            // Keep the caret where the edit put it unless something was
                            // filtered out; then the offsets no longer match the text.
                            field = if (accepted == typed.text) typed else TextFieldValue(accepted, TextRange(accepted.length))
                            change(parseAmount(accepted))
                        },
                        enabled = enabled,
                        textStyle = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall).fontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (spec.weightBased) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { keyboardManager.hide() }),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .width(if (compact) d.spacing.x5l else d.spacing.x5l + d.spacing.x3l)
                            .then(if (compact) Modifier.padding(horizontal = d.spacing.xs) else Modifier)
                            .focusRequester(focusRequester)
                            .onFocusChanged { onAction(KitAction.Focus(spec.id, PART_AMOUNT, it.isFocused)) }
                            .kitTag(QUANTITY_STEPPER, spec.id, PART_AMOUNT)
                            .semantics { traversalIndex = 0f; contentDescription = fieldLabel },
                    )
                }
                // Compact names the unit only where it is typed in (kg, g); a piece
                // count reads without it.
                if (!compact || spec.weightBased) {
                    Spacer(Modifier.width(if (compact) d.spacing.xs else d.spacing.s))
                    Text(
                        text = spec.unit,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                        fontWeight = if (compact) FontWeight.Medium else null,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
            }

            Box(Modifier.size(sideSlot), contentAlignment = Alignment.Center) {
                if (!spec.weightBased) {
                    IconButton(
                        onClick = { change(spec.amount + 1.0) },
                        enabled = enabled,
                        modifier = Modifier
                            .size(buttonSize)
                            .kitTag(QUANTITY_STEPPER, spec.id, PART_INCREASE)
                            .semantics { traversalIndex = 1f; contentDescription = increaseLabel },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(d.spacing.xxl))
                    }
                }
            }
        }
    }
}
