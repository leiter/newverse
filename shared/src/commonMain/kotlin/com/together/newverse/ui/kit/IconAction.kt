package com.together.newverse.ui.kit

import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_kit_loading
import org.jetbrains.compose.resources.stringResource

/**
 * A mark on an [IconAction]: a number, or a dot when [count] is null. [spoken] is
 * what a screen reader says for it ("3 neue Nachrichten"), because a bare number on
 * an icon means nothing out of context. The badge draws above 99 as "99+".
 */
@Serializable
data class IconBadge(val spoken: String, val count: Int? = null)

/**
 * An icon that does something. [label] is required: it is all a screen reader has.
 *
 * [selected] makes it a toggle (a favourite heart): non-null means it reports
 * `Toggle(id, "press", on)` instead of `Invoke`, and is read as on or off;
 * [selectedIcon] is drawn while on. [tone] colours the icon from the theme; null
 * keeps the surrounding content colour (a top bar's, for one). [spokenState] replaces
 * the generic on/off a screen reader says for a toggle ("markiert").
 */
@Serializable
data class IconActionSpec(
    val id: String,
    val icon: IconRef,
    val label: String,
    val badge: IconBadge? = null,
    val selected: Boolean? = null,
    val selectedIcon: IconRef? = null,
    val tone: KitTone? = null,
    val spokenState: String? = null,
)

const val ICON_ACTION = "IconAction"

/**
 * The 48 dp touch area comes from Material's minimum interactive size, whatever the
 * icon's size. Loading draws a spinner in the icon's place, takes no presses and says
 * "loading" after the label as it starts. Disabled fades the icon. Focus draws a ring; pressing ripples.
 */
@Composable
fun IconAction(
    spec: IconActionSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val loading = state == KitState.Loading
    val enabled = state == KitState.Ready
    val loadingText = stringResource(Res.string.a11y_kit_loading)
    val interaction = remember { MutableInteractionSource() }
    val on = spec.selected == true
    val image = KitIcons.resolve(if (on && spec.selectedIcon != null) spec.selectedIcon else spec.icon)
    // Set here, so IconButton's own disabled colour never reaches the icon: fade it.
    val tint = (spec.tone?.color() ?: LocalContentColor.current)
        .let { if (state == KitState.Disabled) it.copy(alpha = DISABLED_ALPHA) else it }

    val m = modifier
        .kitTag(ICON_ACTION, spec.id)
        .focusRing(CircleShape, interaction)
        .semantics {
            contentDescription = if (loading) "${spec.label}, $loadingText" else spec.label
            listOfNotNull(spec.spokenState, spec.badge?.spoken).takeIf { it.isNotEmpty() }
                ?.let { stateDescription = it.joinToString(", ") }
            if (loading) liveRegion = LiveRegionMode.Polite
        }

    val glyph: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(Modifier.size(d.spacing.xl), strokeWidth = d.stroke.medium)
        } else {
            BadgedBox(
                badge = {
                    spec.badge?.let { b ->
                        // Said by the action itself (stateDescription); drawn only.
                        Badge(Modifier.clearAndSetSemantics { }) {
                            b.count?.let { Text(if (it > 99) "99+" else it.toString()) }
                        }
                    }
                },
            ) {
                image?.let { Icon(it, contentDescription = null, tint = tint) }
            }
        }
    }

    if (spec.selected != null) {
        IconToggleButton(
            checked = on,
            onCheckedChange = { onAction(KitAction.Toggle(spec.id, PART_PRESS, it)) },
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
        ) { glyph() }
    } else {
        IconButton(
            onClick = { onAction(KitAction.Invoke(spec.id, PART_PRESS)) },
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
        ) { glyph() }
    }
}

/** Material's disabled content alpha. */
private const val DISABLED_ALPHA = 0.38f
