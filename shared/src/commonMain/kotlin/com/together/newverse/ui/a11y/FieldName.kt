package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier

/**
 * Names a text field for the screen reader by its [label] once it holds a [value].
 *
 * iOS: once a Material text field is filled, its floating label drops out of the
 * accessibility name and VoiceOver says only the value ("Marco", not "Name, Marco").
 * The label is set as the description, and the typed text stays the value. An empty
 * field is named by its label already; a description then would say it twice.
 * Android: TalkBack already says the label with the text; a description there would
 * stand in for the typed text, so nothing is set.
 */
expect fun Modifier.fieldName(label: String, value: String): Modifier
