package com.together.newverse.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

/** How prominent a [SectionHeader] is: a screen section, or a group inside a form. */
@Serializable
enum class HeaderSize { Large, Medium }

@Serializable
data class SectionHeaderSpec(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    /** Drawn in a tinted circle before the title; decorative, the title says it. */
    val icon: IconRef? = null,
    val tone: KitTone = KitTone.Primary,
    val size: HeaderSize = HeaderSize.Large,
)

const val SECTION_HEADER = "SectionHeader"

/**
 * The title of a section. Always a heading for a screen reader, so a person can jump
 * from section to section; the subtitle is read with it as one stop.
 */
@Composable
fun SectionHeader(
    spec: SectionHeaderSpec,
    modifier: Modifier = Modifier,
) {
    val d = AppTheme.dimens
    val tone = spec.tone.color()
    Row(
        modifier = modifier.kitTag(SECTION_HEADER, spec.id).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(d.spacing.m),
    ) {
        KitIcons.resolve(spec.icon)?.let { icon ->
            Surface(shape = CircleShape, color = tone.copy(alpha = 0.1f), modifier = Modifier.size(d.spacing.x4l)) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.fillMaxSize().padding(d.spacing.s + d.spacing.xxs))
            }
        }
        Column {
            Text(
                text = spec.title,
                style = if (spec.size == HeaderSize.Large) MaterialTheme.typography.titleLarge
                else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            spec.subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
