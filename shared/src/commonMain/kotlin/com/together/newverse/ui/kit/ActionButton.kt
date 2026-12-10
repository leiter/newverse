package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_kit_loading
import org.jetbrains.compose.resources.stringResource

/**
 * Primary: the one thing to do here, filled. Secondary: an alternative, outlined.
 * Text: a quiet way out (cancel, dismiss). Negative: something that cannot be undone,
 * filled in the error role. NegativeSecondary: offered beside a primary, outlined in
 * the error role. NegativeText: a quiet destructive way out, in the error role ("delete
 * account" under a sign-out).
 */
@Serializable
enum class ButtonVariant { Primary, Secondary, Text, Negative, NegativeSecondary, NegativeText }

@Serializable
data class ActionButtonSpec(
    val id: String,
    val label: String,
    val variant: ButtonVariant = ButtonVariant.Primary,
    val icon: IconRef? = null,
    /**
     * Said after the label while the button is disabled, so a screen-reader user
     * hears why ("Add to basket, choose an amount first"). Shown nowhere.
     */
    val disabledReason: String? = null,
    /**
     * What a screen reader says instead of [label], when the label alone is too
     * short out of context ("Remove" → "Remove apples"). Shown nowhere.
     */
    val spokenLabel: String? = null,
)

const val ACTION_BUTTON = "ActionButton"
const val PART_PRESS = "press"

/**
 * A labelled button. Reports `Invoke(id, "press")`. Loading shows a spinner in place
 * of the icon, takes no presses, and says "loading" after the label, announced as it
 * starts (a polite live region).
 */
@Composable
fun ActionButton(
    spec: ActionButtonSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val enabled = state == KitState.Ready
    val loading = state == KitState.Loading
    val loadingText = stringResource(Res.string.a11y_kit_loading)
    val name = spec.spokenLabel ?: spec.label
    val description = when {
        loading -> "$name, $loadingText"
        !enabled && spec.disabledReason != null -> "$name, ${spec.disabledReason}"
        else -> spec.spokenLabel
    }
    val interaction = remember { MutableInteractionSource() }
    val m = modifier
        .focusRing(if (spec.variant == ButtonVariant.Text || spec.variant == ButtonVariant.NegativeText) ButtonDefaults.textShape else ButtonDefaults.shape, interaction)
        .kitTag(ACTION_BUTTON, spec.id)
        .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
        // Polite while busy, so the change to "…, loading" is heard without moving to it.
        .then(if (loading) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
    val onClick = { onAction(KitAction.Invoke(spec.id, PART_PRESS)) }
    // With a description, the label inside goes silent: iOS appends a merged child's
    // text to the description ("In den Korb, …, In den Korb"); Android does not.
    val content: @Composable RowScope.() -> Unit = { ButtonContent(spec, loading, silent = description != null) }
    val error = MaterialTheme.colorScheme.error
    when (spec.variant) {
        ButtonVariant.Primary -> Button(onClick, m, enabled, interactionSource = interaction, content = content)
        ButtonVariant.Negative -> Button(
            onClick, m, enabled, interactionSource = interaction,
            colors = ButtonDefaults.buttonColors(containerColor = error, contentColor = MaterialTheme.colorScheme.onError),
            content = content,
        )
        ButtonVariant.Secondary -> OutlinedButton(onClick, m, enabled, interactionSource = interaction, content = content)
        ButtonVariant.NegativeSecondary -> OutlinedButton(
            onClick, m, enabled, interactionSource = interaction,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
            content = content,
        )
        ButtonVariant.Text -> TextButton(onClick, m, enabled, interactionSource = interaction, content = content)
        ButtonVariant.NegativeText -> TextButton(
            onClick, m, enabled, interactionSource = interaction,
            colors = ButtonDefaults.textButtonColors(contentColor = error),
            content = content,
        )
    }
}

@Composable
private fun ButtonContent(spec: ActionButtonSpec, loading: Boolean, silent: Boolean) {
    val d = AppTheme.dimens
    val iconSize = d.spacing.l + d.spacing.xxs
    when {
        loading -> CircularProgressIndicator(
            modifier = Modifier.size(iconSize),
            strokeWidth = d.stroke.medium,
            color = LocalContentColor.current,
        )
        else -> KitIcons.resolve(spec.icon)?.let { Icon(it, contentDescription = null, modifier = Modifier.size(iconSize)) }
    }
    if (loading || KitIcons.resolve(spec.icon) != null) Spacer(Modifier.width(d.spacing.s))
    // Wraps for a long translation or a large font, but stops before it pushes the
    // rest of the screen away.
    Text(
        spec.label,
        maxLines = BUTTON_LABEL_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = if (silent) Modifier.clearAndSetSemantics { } else Modifier,
    )
}

private const val BUTTON_LABEL_MAX_LINES = 3
