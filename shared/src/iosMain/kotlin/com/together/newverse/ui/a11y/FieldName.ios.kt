package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** VoiceOver keeps or drops a field's floating label by its focus; the description does not. */
actual fun Modifier.fieldName(label: String): Modifier = semantics { contentDescription = label }

/** Said by [fieldName] already. */
actual fun Modifier.fieldLabel(): Modifier = clearAndSetSemantics { }
