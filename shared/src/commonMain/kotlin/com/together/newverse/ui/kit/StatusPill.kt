package com.together.newverse.ui.kit

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

/**
 * What a pill says about its subject, as a container colour pair the theme checks
 * for contrast: Neutral (done, past), Primary (in order), Secondary (a property,
 * such as a category), Highlight (today, demo), Urgent (soon, running out).
 */
@Serializable
enum class PillTone { Neutral, Primary, Secondary, Highlight, Urgent }

@Serializable
enum class PillSize { Small, Regular }

@Serializable
data class StatusPillSpec(
    val id: String,
    val label: String,
    val tone: PillTone = PillTone.Neutral,
    val size: PillSize = PillSize.Regular,
)

const val STATUS_PILL = "StatusPill"

/**
 * A short status in a rounded container. Read as its text: the colour only repeats
 * what the label says, so nothing is lost without it. A host that merges its row
 * into one stop should say the label in that stop.
 */
@Composable
fun StatusPill(spec: StatusPillSpec, modifier: Modifier = Modifier) {
    val d = AppTheme.dimens
    val (container, content) = MaterialTheme.colorScheme.pair(spec.tone)
    val small = spec.size == PillSize.Small
    Surface(
        shape = RoundedCornerShape(d.radius.xl),
        color = container,
        modifier = modifier.kitTag(STATUS_PILL, spec.id),
    ) {
        Text(
            text = spec.label,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = content,
            modifier = if (small) Modifier.padding(horizontal = d.spacing.s, vertical = d.spacing.xxs)
            else Modifier.padding(horizontal = d.spacing.m, vertical = d.spacing.xs + d.spacing.xxs),
        )
    }
}

private fun ColorScheme.pair(tone: PillTone): Pair<Color, Color> = when (tone) {
    PillTone.Neutral -> surfaceVariant to onSurfaceVariant
    PillTone.Primary -> primaryContainer to onPrimaryContainer
    PillTone.Secondary -> secondaryContainer to onSecondaryContainer
    PillTone.Highlight -> tertiaryContainer to onTertiaryContainer
    PillTone.Urgent -> errorContainer to onErrorContainer
}
