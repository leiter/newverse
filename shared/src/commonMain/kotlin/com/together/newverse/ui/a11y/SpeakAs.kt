package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription

/**
 * One screen-reader stop that says [description] and nothing of the text inside it.
 *
 * `semantics(mergeDescendants = true) { contentDescription = … }` is not enough: on
 * iOS, VoiceOver reads a merged node's description *and then its children's text*,
 * so a summary card says its name and price twice. Android's TalkBack takes the
 * description alone, which is why that went unnoticed.
 *
 * Only for a node whose children are text and images: a button inside would be
 * cleared away with them. Put it after `clickable`/`toggleable` in the chain: what is to its left (the click
 * action, the role) stays; only what is to its right and inside is cleared.
 */
fun Modifier.speakAs(
    description: String,
    more: SemanticsPropertyReceiver.() -> Unit = {},
): Modifier = clearAndSetSemantics {
    contentDescription = description
    more()
}
