package com.together.newverse.ui.kit

import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

@Serializable
data class KitDialogSpec(
    val id: String,
    val title: String,
    val message: String? = null,
    /**
     * The answer the dialog asks for. Null when the content is the answer, as in a
     * picker whose options close it when chosen.
     */
    val confirm: ActionButtonSpec? = null,
    /** The other answers, in reading order, before [confirm]; usually one Text button. */
    val others: List<ActionButtonSpec> = emptyList(),
    /** Above the title, decorative: the title says what it means. */
    val icon: IconRef? = null,
    /** Negative for a warning before something that cannot be undone. */
    val iconTone: KitTone = KitTone.Primary,
    /**
     * True: the other answers, Back and outside taps still work while [confirm] is
     * Loading. For a write that waits for the network: offline it never answers, and
     * the person must be able to leave the dialog.
     */
    val dismissWhileBusy: Boolean = false,
)

const val KIT_DIALOG = "KitDialog"
const val PART_DISMISS = "dismiss"

/**
 * A question with its answers. Reports `Invoke(dialogId, buttonId)` for an answer and
 * `Invoke(dialogId, "dismiss")` for a tap outside or Back; the host closes it.
 * The title is a heading, so a screen reader announces what is being asked first.
 *
 * [content] goes below the message, for what a sentence cannot hold: options to pick
 * from, a field, a progress line. [state] is the confirm button's: Loading while the
 * answer is being acted on (Back and outside taps are then ignored too, unless
 * [KitDialogSpec.dismissWhileBusy]), Disabled until it can be given.
 */
@Composable
fun KitDialog(
    spec: KitDialogSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val answer: (KitAction) -> Unit = { onAction(KitAction.Invoke(spec.id, it.id)) }
    val locked = state == KitState.Loading && !spec.dismissWhileBusy
    AlertDialog(
        onDismissRequest = { if (!locked) onAction(KitAction.Invoke(spec.id, PART_DISMISS)) },
        modifier = modifier.kitTag(KIT_DIALOG, spec.id),
        icon = KitIcons.resolve(spec.icon)?.let { image ->
            { Icon(image, contentDescription = null, tint = spec.iconTone.color()) }
        },
        title = { Text(spec.title, modifier = Modifier.semantics { heading() }) },
        text = if (spec.message == null && content == null) null else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)) {
                    spec.message?.let { Text(it) }
                    content?.invoke(this)
                }
            }
        },
        confirmButton = { spec.confirm?.let { ActionButton(it, answer, state = state) } },
        dismissButton = if (spec.others.isEmpty()) null else {
            {
                spec.others.forEach {
                    ActionButton(it, answer, state = if (locked) KitState.Disabled else KitState.Ready)
                }
            }
        },
    )
}
