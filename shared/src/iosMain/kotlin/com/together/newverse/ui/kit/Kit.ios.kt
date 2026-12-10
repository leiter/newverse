package com.together.newverse.ui.kit

import androidx.compose.ui.Modifier

/** iOS exposes test tags to XCUITest (and Maestro) as identifiers already. */
internal actual fun Modifier.tagsAsResourceIds(): Modifier = this
