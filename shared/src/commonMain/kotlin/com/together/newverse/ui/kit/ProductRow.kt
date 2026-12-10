package com.together.newverse.ui.kit

import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import newverse.shared.generated.resources.a11y_state_selected
import newverse.shared.generated.resources.a11y_state_unselected
import org.jetbrains.compose.resources.stringResource

@Serializable
data class ProductRowSpec(
    val id: String,
    val name: String,
    val imageUrl: String,
    val unitPrice: Double,
    val unit: String,
    val badge: BadgeKey? = null,
    /** Non-null puts the row in selection mode: a checkbox shows, and the row says whether it is picked. */
    val selected: Boolean? = null,
)

const val PRODUCT_ROW = "ProductRow"
const val PART_HOLD = "hold"

/**
 * A product in a list: thumbnail, name, badge and unit price, read as one stop
 * ("Tomaten, Regional, 2,50 € pro kg"). Reports `Invoke(id, "open")` on a tap and
 * `Invoke(id, "hold")` on a long press; in selection mode the tap is the host's to
 * read as a toggle. Loading draws the row's skeleton.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProductRow(
    spec: ProductRowSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    val thumb = d.spacing.x5l + d.spacing.s
    if (state == KitState.Loading) {
        val loading = stringResource(Res.string.a11y_kit_loading)
        Row(
            modifier = modifier.fillMaxWidth().kitTag(PRODUCT_ROW, spec.id)
                .clearAndSetSemantics { contentDescription = loading }
                .padding(horizontal = d.spacing.l, vertical = d.spacing.m),
            horizontalArrangement = Arrangement.spacedBy(d.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(width = thumb, height = thumb, cornerRadius = d.radius.s)
            SkeletonBox(modifier = Modifier.weight(1f), height = d.spacing.xl, cornerRadius = d.radius.xs)
        }
        return
    }

    val badgeText = spec.badge?.let { stringResource(it.labelRes()) }
    val description = listOfNotNull(spec.name, badgeText, productPriceLabel(spec.unitPrice, spec.unit)).joinToString(", ")
    val selectedText = when (spec.selected) {
        true -> stringResource(Res.string.a11y_state_selected)
        false -> stringResource(Res.string.a11y_state_unselected)
        null -> null
    }
    val enabled = state == KitState.Ready

    val interaction = remember { MutableInteractionSource() }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .focusRing(RoundedCornerShape(d.radius.m), interaction)
                .kitTag(PRODUCT_ROW, spec.id)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    onClick = { onAction(KitAction.Invoke(spec.id, PART_OPEN)) },
                    onLongClick = { onAction(KitAction.Invoke(spec.id, PART_HOLD)) },
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    spec.selected?.let { picked ->
                        selected = picked
                        selectedText?.let { stateDescription = it }
                    }
                }
                .padding(horizontal = d.spacing.l, vertical = d.spacing.m),
            horizontalArrangement = Arrangement.spacedBy(d.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            spec.selected?.let { picked ->
                // The row toggles; the box only shows it, so it is no target of its own.
                Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
            }
            // Decorative: the name sits beside it and the row's description names the product.
            ProductImage(url = spec.imageUrl, modifier = Modifier.size(thumb), shape = RoundedCornerShape(d.radius.s))
            // Silent: the row's description already says name, badge and price, and iOS
            // would read these after it.
            Column(Modifier.weight(1f).clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(d.spacing.xxs)) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                spec.badge?.let { ArticleBadgeChip(it) }
            }
            Text(
                text = "${spec.unitPrice.formatPrice()}€/${spec.unit}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = d.spacing.l), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
