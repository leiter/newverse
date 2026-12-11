package com.together.newverse.ui.navigation.frame

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.together.newverse.ui.components.ChoicePickerIcon
import com.together.newverse.ui.components.vector
import com.together.newverse.ui.kit.IconAction
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.PART_PRESS
import com.together.newverse.ui.kit.kitTag
import com.together.newverse.ui.navigation.topBarActionTransition
import com.together.newverse.ui.theme.LocalBarColors
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_seller_actions
import newverse.shared.generated.resources.collapsed_row_expand
import newverse.shared.generated.resources.collapsed_row_hint
import org.jetbrains.compose.resources.stringResource

/** Tag prefix of the frame's own items (`FrameItem/{id}[/part]`). */
const val FRAME_ITEM = "FrameItem"

/**
 * The seller's items in the bar's trailing slot: the icons left by collapsed rows,
 * the choice picker's icon, then the published buttons. Drawn inboard of the app's
 * own icons, so a seller publishing something never moves an icon the buyer has
 * learned the position of. Pure: draws [frame], reports every tap as a `KitAction`
 * whose meaning the host reads with [TopBarFrame.intentFor].
 */
@Composable
fun TopBarFrameActions(frame: TopBarFrame, onAction: (KitAction) -> Unit) {
    frame.collapsed.forEach { CollapsedRowIcon(it, onAction) }

    // An icon rather than the title slot, which is what lets a picker and an
    // announcement both be published: they are not competing for the same row.
    frame.choice?.let { choice ->
        ChoicePickerIcon(
            onClick = { onAction(KitAction.Invoke(TopBarFrame.choiceId(choice.slot), PART_PRESS)) },
            // The seller's icon, or the kind's. An icon this version does not know has
            // already become the default by here, rather than taking the picker away.
            icon = choice.icon.vector(),
            modifier = Modifier.kitTag(FRAME_ITEM, TopBarFrame.choiceId(choice.slot)),
        )
    }

    PublishedButtons(frame.published, onAction)
}

/**
 * A row this buyer has collapsed, as the icon it left behind: a tap brings it back,
 * a long press puts it away for good. Closing used to be permanent, so a × caught by
 * accident lost that announcement until the seller reworded it; the icon is the way
 * back. A Box with combinedClickable rather than an IconButton, which has no long
 * press, sized and shaped like the bar's other icons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollapsedRowIcon(row: CollapsedRowSpec, onAction: (KitAction) -> Unit) {
    val id = TopBarFrame.collapsedId(row.slot)
    val expandLabel = stringResource(Res.string.collapsed_row_expand)
    val dismissLabel = stringResource(Res.string.collapsed_row_hint)
    Box(
        modifier = Modifier
            .size(COLLAPSED_ICON)
            .clip(CircleShape)
            .kitTag(FRAME_ITEM, id)
            .combinedClickable(
                onClick = { onAction(KitAction.Invoke(id, TopBarFrame.PART_EXPAND)) },
                onLongClick = { onAction(KitAction.Invoke(id, TopBarFrame.PART_DISMISS_ROW)) },
                // Both gestures named: an icon with a second meaning a reader cannot
                // hear has one meaning.
                onClickLabel = expandLabel,
                onLongClickLabel = dismissLabel,
            )
            .semantics { contentDescription = expandLabel },
        contentAlignment = Alignment.Center,
    ) {
        // What tapping it does, not what it depicts, is its name: the seller may have
        // chosen the drawing, and a reader needs the behaviour.
        Icon(row.icon.vector(), contentDescription = null, tint = LocalBarColors.current.content)
    }
}

/**
 * One published button is its own labelled button, because the label is the whole
 * point ("Wünsche" says what an icon could not); more collapse into a menu rather
 * than eat the title. Animated: a seller publishes while the buyer looks, and a button
 * that blinks into existence under a moving finger is a tap on something that was not
 * there. The empty case is a state of its own so a withdrawal animates too.
 * `doc/guides/seller-ui-actions.md`.
 */
@Composable
private fun PublishedButtons(published: List<PublishedButtonSpec>, onAction: (KitAction) -> Unit) {
    val content = LocalBarColors.current.content
    AnimatedContent(
        targetState = published,
        transitionSpec = { topBarActionTransition() },
        label = "publishedActions",
    ) { buttons ->
        when {
            buttons.isEmpty() -> Unit
            buttons.size == 1 -> {
                val button = buttons.first()
                // A text button in the bar's own colour; the kit's text variant takes
                // the primary role, which has no contrast on the brown bar.
                TextButton(
                    onClick = { onAction(KitAction.Invoke(button.id, PART_PRESS)) },
                    modifier = Modifier.kitTag(FRAME_ITEM, button.id),
                ) {
                    Text(text = button.label, color = content)
                }
            }
            else -> {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconAction(
                        IconActionSpec("seller-actions", IconRef("more"), stringResource(Res.string.a11y_seller_actions)),
                        { open = true },
                    )
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        buttons.forEach { button ->
                            DropdownMenuItem(
                                text = { Text(button.label) },
                                onClick = {
                                    open = false
                                    onAction(KitAction.Invoke(button.id, PART_PRESS))
                                },
                                modifier = Modifier.kitTag(FRAME_ITEM, button.id),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The bar's icon size, matching its other icons. */
private val COLLAPSED_ICON = Dp(40f)
