package com.together.newverse.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.together.newverse.ui.components.formatEuro
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

/** One adjustment to a price: who or what it is for, and by how much (signed, in euros). */
@Serializable
data class PriceLineSpec(val label: String, val amount: Double)

/**
 * Why a price is what it is: the base, each adjustment, and the total. The lines
 * are the same data that produced the figure, so the explanation cannot drift from
 * the total. Built from a `ResolvedPrice` by `toPriceRowSpec`.
 */
@Serializable
data class PriceRowSpec(
    val id: String,
    val baseLabel: String,
    val base: Double,
    val lines: List<PriceLineSpec>,
    val gross: Double,
)

const val PRICE_ROW = "PriceRow"

/**
 * The breakdown of one price, read as one stop. Draws nothing when nothing was
 * adjusted: a breakdown that only repeats the price is noise.
 */
@Composable
fun PriceRow(spec: PriceRowSpec, modifier: Modifier = Modifier) {
    if (spec.lines.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth().kitTag(PRICE_ROW, spec.id).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xxs),
    ) {
        Line(spec.baseLabel, formatEuro(spec.base))
        spec.lines.forEach { Line(it.label, formatEuro(it.amount, signed = true)) }
        Line("", formatEuro(spec.gross), emphasised = true)
    }
}

@Composable
private fun Line(label: String, value: String, emphasised: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasised) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
