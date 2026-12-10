package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.together.newverse.ui.components.SkeletonBox
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_kit_loading
import newverse.shared.generated.resources.a11y_state_collapsed
import newverse.shared.generated.resources.a11y_state_expanded
import newverse.shared.generated.resources.a11y_toggle_section
import org.jetbrains.compose.resources.stringResource

/**
 * The surface a card sits on, as a container role the theme pairs with a content
 * colour: Surface (the default), Muted (secondary information), Primary (the thing
 * the screen is about), Secondary, Highlight (demo, today), Negative (a problem).
 */
@Serializable
enum class CardTone { Surface, Muted, Primary, Secondary, Highlight, Negative }

/** How much room the card leaves around its content. */
@Serializable
enum class CardPadding { None, Compact, Regular }

/**
 * A header that folds the card's body away. Collapsed, the body is not composed at
 * all, so a list of eighty rows costs nothing until it is opened. [count] is said
 * as "Title (3)" so a folded card still tells what is inside. Because a folded body
 * leaves composition, half-typed input in it must live in state hoisted above the
 * card (or keyed `remember` that may be lost on purpose), never in a bare `remember`.
 */
@Serializable
data class CardFold(
    val title: String,
    val expanded: Boolean,
    val count: Int? = null,
)

/**
 * Something else a one-stop card can do, offered to a screen reader as an action of
 * the card ("Aktionen verfügbar"), because the card's content is silent and a
 * button inside it could not be reached. Reported as `Invoke(cardId, id)`. The
 * button drawn inside stays as it is, for touch.
 */
@Serializable
data class CardAction(val id: String, val label: String)

/** A button in a folding card's header, outside the fold's click target. */
@Serializable
data class CardHeaderAction(val label: String, val icon: IconRef)

@Serializable
data class KitCardSpec(
    val id: String,
    val tone: CardTone = CardTone.Surface,
    val raised: Boolean = true,
    val padding: CardPadding = CardPadding.Regular,
    /** Set, the whole card is one button reporting `Invoke(id, "open")`, read as "[clickLabel]". */
    val clickLabel: String? = null,
    /** Read for the whole card instead of its children, for a card that is one stop. */
    val description: String? = null,
    val fold: CardFold? = null,
    val headerAction: CardHeaderAction? = null,
    /**
     * Set on a clickable card, it is one option of several: read as a radio button,
     * selected or not, and outlined while selected.
     */
    val selected: Boolean? = null,
    val actions: List<CardAction> = emptyList(),
)

const val KIT_CARD = "KitCard"
const val PART_OPEN = "open"
const val PART_FOLD = "fold"
const val PART_HEADER_ACTION = "headerAction"

/** Material's disabled-content opacity. */
private const val DISABLED_ALPHA = 0.38f

/**
 * A card. Reports `Invoke(id, "open")` when [KitCardSpec.clickLabel] makes it
 * clickable, `Toggle(id, "fold", expanded)` from a folding header, and
 * `Invoke(id, "headerAction")` from that header's button. Loading draws a shimmer
 * in place of the content and says "loading" once.
 */
@Composable
fun KitCard(
    spec: KitCardSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
    content: @Composable ColumnScope.() -> Unit,
) {
    val d = AppTheme.dimens
    val (container, onContainer) = MaterialTheme.colorScheme.cardPair(spec.tone)
    val enabled = state == KitState.Ready
    val inner = spec.padding.dp()
    val description = spec.description
    val interaction = remember { MutableInteractionSource() }
    val m = modifier
        .fillMaxWidth()
        .focusRing(RoundedCornerShape(d.radius.l), interaction)
        .kitTag(KIT_CARD, spec.id)
        .then(
            if (spec.clickLabel != null && spec.fold == null) {
                val isOption = spec.selected != null
                Modifier
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        enabled = enabled,
                        onClickLabel = spec.clickLabel,
                        role = if (isOption) Role.RadioButton else Role.Button
                    ) {
                        onAction(KitAction.Invoke(spec.id, PART_OPEN))
                    }
                    .then(if (isOption) Modifier.semantics { selected = spec.selected == true } else Modifier)
            } else Modifier
        )
        .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
        .then(
            if (spec.actions.isEmpty()) Modifier else Modifier.semantics {
                customActions = spec.actions.map { a ->
                    CustomAccessibilityAction(a.label) { onAction(KitAction.Invoke(spec.id, a.id)); true }
                }
            }
        )

    Card(
        modifier = m,
        shape = RoundedCornerShape(d.radius.l),
        // Disabled: the content fades as a disabled control's does, so a card that
        // takes no tap does not look like one that does.
        colors = CardDefaults.cardColors(
            containerColor = container,
            contentColor = if (state == KitState.Disabled) onContainer.copy(alpha = DISABLED_ALPHA) else onContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (spec.raised) d.elevation.low else d.elevation.none),
        border = when {
            spec.selected == true -> BorderStroke(d.stroke.medium, MaterialTheme.colorScheme.primary)
            // The surface is the page's colour, or near it (in the dark scheme it is
            // the same): without a line the card has no edge.
            spec.tone == CardTone.Surface -> BorderStroke(d.stroke.thin, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
    ) {
        if (state == KitState.Loading) {
            CardSkeleton(inner)
            return@Card
        }
        val fold = spec.fold
        if (fold == null) {
            // No arrangement: a plain card's content lays itself out. A card with a
            // description is one stop that says just that, so its content goes silent
            // (iOS would otherwise read the description and then the content). A
            // control inside must then be offered through `actions`.
            val silent = description != null
            Column(
                modifier = Modifier.fillMaxWidth().padding(inner)
                    .then(if (silent) Modifier.clearAndSetSemantics { } else Modifier),
                content = content,
            )
        } else {
            Column(Modifier.fillMaxWidth().animateContentSize(animationSpec = spring())) {
                FoldHeader(spec, fold, enabled, onAction)
                if (fold.expanded) {
                    Column(
                        // No top padding: the header's already separates them.
                        modifier = Modifier.fillMaxWidth().padding(start = inner, end = inner, bottom = inner),
                        verticalArrangement = Arrangement.spacedBy(d.spacing.s),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldHeader(spec: KitCardSpec, fold: CardFold, enabled: Boolean, onAction: (KitAction) -> Unit) {
    val d = AppTheme.dimens
    val toggleLabel = stringResource(Res.string.a11y_toggle_section)
    val toggleState = stringResource(if (fold.expanded) Res.string.a11y_state_expanded else Res.string.a11y_state_collapsed)
    val title = if (fold.count != null) "${fold.title} (${fold.count})" else fold.title
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kitTag(KIT_CARD, spec.id, PART_FOLD)
            .clickable(enabled = enabled, onClickLabel = toggleLabel, role = Role.Button) {
                onAction(KitAction.Toggle(spec.id, PART_FOLD, !fold.expanded))
            }
            .semantics { stateDescription = toggleState }
            .padding(spec.padding.dp().coerceAtLeastSpacing(d.spacing.l)),
        horizontalArrangement = Arrangement.spacedBy(d.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        spec.headerAction?.let { action ->
            IconButton(
                onClick = { onAction(KitAction.Invoke(spec.id, PART_HEADER_ACTION)) },
                enabled = enabled,
                modifier = Modifier.kitTag(KIT_CARD, spec.id, PART_HEADER_ACTION),
            ) {
                KitIcons.resolve(action.icon)?.let {
                    Icon(it, contentDescription = action.label, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Icon(
            imageVector = if (fold.expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            // The row's click label and state already say what tapping does and which
            // way it is folded; naming the chevron too would say it twice.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CardSkeleton(inner: Dp) {
    val d = AppTheme.dimens
    val loading = stringResource(Res.string.a11y_kit_loading)
    Box(Modifier.fillMaxWidth().padding(inner).clearAndSetSemantics { contentDescription = loading }) {
        Column(verticalArrangement = Arrangement.spacedBy(d.spacing.s)) {
            SkeletonBox(width = d.spacing.x5l * 3, height = d.spacing.l + d.spacing.xxs, cornerRadius = d.radius.xs)
            SkeletonBox(modifier = Modifier.fillMaxWidth(), height = d.spacing.l, cornerRadius = d.radius.xs)
        }
    }
}

@Composable
private fun CardPadding.dp(): Dp = with(AppTheme.dimens.spacing) {
    when (this@dp) {
        CardPadding.None -> Dp(0f)
        CardPadding.Compact -> m
        CardPadding.Regular -> l
    }
}

/** A folding header keeps its touch row tall enough even on an unpadded card. */
private fun Dp.coerceAtLeastSpacing(min: Dp): Dp = if (this < min) min else this

private fun ColorScheme.cardPair(tone: CardTone): Pair<Color, Color> = when (tone) {
    CardTone.Surface -> surface to onSurface
    CardTone.Muted -> surfaceVariant to onSurfaceVariant
    CardTone.Primary -> primaryContainer to onPrimaryContainer
    CardTone.Secondary -> secondaryContainer to onSecondaryContainer
    CardTone.Highlight -> tertiaryContainer to onTertiaryContainer
    CardTone.Negative -> errorContainer to onErrorContainer
}
