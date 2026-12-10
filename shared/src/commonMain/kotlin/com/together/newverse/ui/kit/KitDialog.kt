package com.together.newverse.ui.kit

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.serialization.Serializable

@Serializable
data class KitDialogSpec(
    val id: String,
    val title: String,
    val message: String? = null,
    /** The answer the dialog asks for. */
    val confirm: ActionButtonSpec,
    /** The other answers, in reading order, before [confirm]; usually one Text button. */
    val others: List<ActionButtonSpec> = emptyList(),
)

const val KIT_DIALOG = "KitDialog"
const val PART_DISMISS = "dismiss"

/**
 * A question with its answers. Reports `Invoke(dialogId, buttonId)` for an answer and
 * `Invoke(dialogId, "dismiss")` for a tap outside or Back; the host closes it.
 * The title is a heading, so a screen reader announces what is being asked first.
 */
@Composable
fun KitDialog(
    spec: KitDialogSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val answer: (KitAction) -> Unit = { onAction(KitAction.Invoke(spec.id, it.id)) }
    AlertDialog(
        onDismissRequest = { onAction(KitAction.Invoke(spec.id, PART_DISMISS)) },
        modifier = modifier.kitTag(KIT_DIALOG, spec.id),
        title = { Text(spec.title, modifier = Modifier.semantics { heading() }) },
        text = spec.message?.let { { Text(it) } },
        confirmButton = { ActionButton(spec.confirm, answer) },
        dismissButton = if (spec.others.isEmpty()) null else {
            { spec.others.forEach { ActionButton(it, answer) } }
        },
    )
}
