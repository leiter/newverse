package com.together.newverse.ui.a11y

import androidx.compose.ui.Modifier

/** TalkBack says a field's label with its text already. */
actual fun Modifier.fieldName(label: String): Modifier = this

actual fun Modifier.fieldLabel(): Modifier = this
