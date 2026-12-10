package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** VoiceOver loses a filled field's floating label; the description keeps it. */
actual fun Modifier.fieldName(label: String, value: String): Modifier =
    if (value.isEmpty()) this else semantics { contentDescription = label }
