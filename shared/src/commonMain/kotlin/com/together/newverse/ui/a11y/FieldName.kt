package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier

/*
 * A text field's name for the screen reader. Use the two together: [fieldName] on the
 * field, [fieldLabel] on the Text in its `label` slot.
 *
 * iOS: VoiceOver takes a Material field's floating label into the name only sometimes.
 * A filled field that was never focused says just its value ("Marco", not "Name,
 * Marco"); a focused one says the label as well. So the label is always the field's
 * description, and the label text is silent, and the name is the same either way.
 *
 * Android: TalkBack already says the label with the text, and a description there
 * would stand in for the typed text. Both are no-ops.
 */

/** The field's name, on the field itself. */
expect fun Modifier.fieldName(label: String): Modifier

/** On the Text in the field's `label` slot: silent where [fieldName] says it. */
expect fun Modifier.fieldLabel(): Modifier
