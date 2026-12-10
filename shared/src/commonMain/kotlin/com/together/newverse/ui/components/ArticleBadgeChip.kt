package com.together.newverse.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.BadgeKey
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.product_badge_new
import newverse.shared.generated.resources.product_badge_offer
import newverse.shared.generated.resources.product_badge_regional
import newverse.shared.generated.resources.product_badge_season
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The text a buyer reads for [key]; also what the card summary says. */
fun BadgeKey.labelRes(): StringResource = when (this) {
    BadgeKey.REGIONAL -> Res.string.product_badge_regional
    BadgeKey.NEW -> Res.string.product_badge_new
    BadgeKey.SEASON -> Res.string.product_badge_season
    BadgeKey.OFFER -> Res.string.product_badge_offer
}

/** Fill and text for [key], from the running scheme: each pair is one the theme checks for contrast. */
@Composable
private fun BadgeKey.colours(): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
    when (this@colours) {
        BadgeKey.REGIONAL -> primary to onPrimary
        BadgeKey.NEW -> tertiaryContainer to onTertiaryContainer
        BadgeKey.SEASON -> secondaryContainer to onSecondaryContainer
        BadgeKey.OFFER -> errorContainer to onErrorContainer
    }
}

/**
 * An article's badge. Draws nothing of its own for screen readers: the card it sits
 * on says the label in its summary, so it is heard once, in reading order.
 */
@Composable
fun ArticleBadgeChip(key: BadgeKey, modifier: Modifier = Modifier) {
    val (fill, text) = key.colours()
    Badge(containerColor = fill, contentColor = text, modifier = modifier) {
        Text(
            stringResource(key.labelRes()),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
