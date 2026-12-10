package com.together.newverse.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.ui.components.ArticleBadgeChip
import com.together.newverse.ui.components.ProductImage
import com.together.newverse.ui.components.SkeletonBox
import com.together.newverse.ui.components.labelRes
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.util.formatPrice
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.a11y_kit_loading
import org.jetbrains.compose.resources.stringResource

@Serializable
data class ProductTileSpec(
    val id: String,
    val name: String,
    val imageUrl: String,
    val unitPrice: Double,
    val unit: String,
    val badge: BadgeKey? = null,
    /** A short warning under the price ("Nur noch wenige"), in the error role. */
    val note: String? = null,
    /** Organic: a "BIO" mark, and said in the summary. */
    val organic: Boolean = false,
    /** Set, an info button over the image's corner opens the details, reported as `details`. */
    val detailsLabel: String? = null,
)

const val PRODUCT_TILE = "ProductTile"

private val TILE_IMAGE = Dp(100f)

/**
 * A product in a grid: picture, name, price, a warning and marks. Two stops for a
 * screen reader: the tile, read as one summary ("Tomaten, 2,50 € pro kg, Nur noch
 * wenige"), reporting `Invoke(id, "open")`; then its details button, reporting
 * `Invoke(id, "details")`. The button is the tile's sibling, not its child, so the
 * merged tile cannot swallow it. Loading draws the tile's skeleton.
 */
@Composable
fun ProductTile(
    spec: ProductTileSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val shape = RoundedCornerShape(d.radius.l)
    val enabled = state == KitState.Ready
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = d.elevation.low,
        // The surface is the page's colour, or near it: without a line it has no edge.
        border = BorderStroke(d.stroke.thin, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (state == KitState.Loading) {
            TileSkeleton(spec.id)
            return@Surface
        }
        val badgeText = spec.badge?.let { stringResource(it.labelRes()) }
        val description = listOfNotNull(
            spec.name,
            badgeText,
            productPriceLabel(spec.unitPrice, spec.unit),
            spec.note,
            if (spec.organic) "Bio" else null,
        ).joinToString(", ")
        val interaction = remember { MutableInteractionSource() }
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRing(shape, interaction)
                    .kitTag(PRODUCT_TILE, spec.id)
                    .clickable(interactionSource = interaction, indication = LocalIndication.current, enabled = enabled) {
                        onAction(KitAction.Invoke(spec.id, PART_OPEN))
                    }
                    .semantics(mergeDescendants = true) { contentDescription = description }
                    .padding(d.spacing.m),
            ) {
                // Silent: the summary says it all, and iOS would read these after it.
                Column(Modifier.clearAndSetSemantics { }) {
                    ProductImage(
                        url = spec.imageUrl,
                        modifier = Modifier.fillMaxWidth().height(TILE_IMAGE),
                        shape = RoundedCornerShape(d.radius.m),
                    )
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = d.spacing.s, bottom = d.spacing.xs),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = "${spec.unitPrice.formatPrice()}€",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "/ ${spec.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    spec.note?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (spec.badge != null || spec.organic) {
                        Row(
                            modifier = Modifier.padding(top = d.spacing.s),
                            horizontalArrangement = Arrangement.spacedBy(d.spacing.xs),
                        ) {
                            spec.badge?.let { ArticleBadgeChip(it) }
                            if (spec.organic) StatusPill(StatusPillSpec("${spec.id}-bio", "BIO", PillTone.Primary, PillSize.Small))
                        }
                    }
                }
            }
            spec.detailsLabel?.let { label ->
                // Over the image's corner. The backdrop keeps it legible on a photograph.
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(d.spacing.xs),
                ) {
                    IconAction(
                        IconActionSpec("${spec.id}-$PART_DETAILS", IconRef("info"), label, tone = KitTone.Neutral),
                        { onAction(KitAction.Invoke(spec.id, PART_DETAILS)) },
                        state = if (enabled) KitState.Ready else KitState.Disabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun TileSkeleton(id: String) {
    val d = AppTheme.dimens
    val loading = stringResource(Res.string.a11y_kit_loading)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kitTag(PRODUCT_TILE, id)
            .clearAndSetSemantics { contentDescription = loading }
            .padding(d.spacing.m),
        verticalArrangement = Arrangement.spacedBy(d.spacing.s),
    ) {
        SkeletonBox(modifier = Modifier.fillMaxWidth(), height = TILE_IMAGE, cornerRadius = d.radius.m)
        SkeletonBox(modifier = Modifier.fillMaxWidth(), height = d.spacing.l, cornerRadius = d.radius.xs)
        SkeletonBox(width = d.spacing.x5l, height = d.spacing.l, cornerRadius = d.radius.xs)
    }
}
