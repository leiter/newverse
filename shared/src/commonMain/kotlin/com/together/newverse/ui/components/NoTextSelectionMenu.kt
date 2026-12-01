package com.together.newverse.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/**
 * Wraps a text field so that long-pressing or double-tapping it raises no
 * "Copy / Paste / Select all" popup.
 *
 * **Where this belongs, and where it does not.** On a field whose content is a
 * number nobody retypes from elsewhere -- an amount, a stock level, a price, a
 * search term -- the popup is only ever in the way: it covers the field it springs
 * from and the buttons beside it, and it offers three actions none of which the
 * person wanted. On a field where the content comes from somewhere else, though,
 * paste is how it gets in at all: an email address, a password out of a password
 * manager, a long product description. So this is applied per field, never at the
 * theme root.
 *
 * **What it does not do.** It suppresses the toolbar, not selection. A long press
 * still selects and still draws the selection handles -- the value-based
 * `BasicTextField`/`TextField` API has no switch for that, and dropping selection
 * would take the caret with it. The handles on their own do not cover anything.
 */
@Composable
fun NoTextSelectionMenu(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextToolbar provides SuppressedTextToolbar, content = content)
}

/**
 * A [TextToolbar] that is asked to show and shows nothing. Only the five-argument
 * `showMenu` is abstract; the newer overload carrying `onAutofillRequested`
 * delegates to it in the interface itself.
 */
private object SuppressedTextToolbar : TextToolbar {
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit

    override fun hide() = Unit

    override val status: TextToolbarStatus = TextToolbarStatus.Hidden
}
