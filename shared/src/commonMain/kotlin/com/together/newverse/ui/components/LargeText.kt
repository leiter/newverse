package com.together.newverse.ui.components

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density

/** From this text scale on, things that sit side by side no longer fit and should stack. */
const val LARGE_TEXT_SCALE = 1.5f

/** How far a navigation label grows with the text setting before it stops. */
private const val NAV_LABEL_MAX_SCALE = 1.3f

/** The person has set their text large enough that side-by-side layouts should stack. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/**
 * A bottom-bar or rail label: one line, grown with the text setting only up to
 * [NAV_LABEL_MAX_SCALE]. Five tabs share a phone's width, so a label at full scale
 * breaks mid-word ("Dema / nd"); iOS's own tab bar does not scale its labels at all.
 * The full label is still what a screen reader says, as the item's name.
 */
@Composable
fun NavBarLabel(text: String, silent: Boolean = false) {
    val density = LocalDensity.current
    val scale = density.fontScale.coerceAtMost(NAV_LABEL_MAX_SCALE)
    CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
        // Silent when the item already says "name, badge": iOS would add the name again.
        Text(
            text,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = if (silent) Modifier.clearAndSetSemantics { } else Modifier,
        )
    }
}
