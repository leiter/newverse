package com.together.newverse.ui.kit

import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.InteractionSource
import com.together.newverse.ui.theme.AppTheme
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/*
 * The component kit's shared base (doc/plans/humus-branch.md, Phase 3).
 *
 * A kit component takes at most four things: `spec` (what it shows, plain data),
 * `onAction` (what the person did, as a [KitAction]), `modifier`, and `state`
 * ([KitState]). It never sees a domain type and never decides what an action
 * means: the screen that hosts it maps a [KitAction] to its own actions.
 */

/** What is happening to a component right now, separate from what it shows. */
enum class KitState {
    Ready,

    /** Shown, but nothing in it can be used. */
    Disabled,

    /** Its content is not there yet: it draws its skeleton. */
    Loading,
}

/**
 * What a person did to a component. [id] is the component's id (its spec's), [part]
 * the piece of it they used, e.g. `add` or `amount`, so a host can tell the parts
 * of one component apart without a callback per part.
 */
sealed interface KitAction {
    val id: String
    val part: String

    /** A button or link was used. */
    data class Invoke(override val id: String, override val part: String) : KitAction

    /** A number was entered or stepped. */
    data class ValueChange(override val id: String, override val part: String, val value: Double) : KitAction

    /** Text was typed, pasted or cleared; [text] is the whole new value. */
    data class TextChange(override val id: String, override val part: String, val text: String) : KitAction

    /** Something with an on and an off was switched to [on]. */
    data class Toggle(override val id: String, override val part: String, val on: Boolean) : KitAction

    /** One option of a list was picked; [part] is the option's id. */
    data class Select(override val id: String, override val part: String) : KitAction

    /** An input gained or lost focus. */
    data class Focus(override val id: String, override val part: String, val focused: Boolean) : KitAction
}

/**
 * The test tag of a kit node: `Component/id`, or `Component/id/part`. The one way
 * kit nodes are tagged, so UI tests and Maestro flows find them by the same names.
 */
fun Modifier.kitTag(component: String, id: String, part: String? = null): Modifier =
    // As a resource id too, on the node itself: a dialog is a window of its own, which
    // the activity's setting never reaches, and Maestro on Android reads resource ids.
    tagsAsResourceIds()
        .testTag(if (part == null) "$component/$id" else "$component/$id/$part")

/** Android: test tags below this node are also resource ids. Elsewhere: nothing to do. */
internal expect fun Modifier.tagsAsResourceIds(): Modifier

/**
 * Draws a ring in the primary colour while the control that reports to [interaction]
 * has focus, so a keyboard, switch or D-pad user can see where they are. Material's own
 * focus state is a faint overlay, too faint on the cream surfaces; touch never moves
 * focus to these controls, so the ring never shows for a tap.
 *
 * The control's own interaction source, not `onFocusChanged`: that reports focus
 * anywhere below it, and a card lit up around a focused text field inside.
 */
fun Modifier.focusRing(shape: Shape, interaction: InteractionSource): Modifier = composed {
    val focused by interaction.collectIsFocusedAsState()
    if (focused) border(AppTheme.dimens.stroke.medium, MaterialTheme.colorScheme.primary, shape) else this
}
