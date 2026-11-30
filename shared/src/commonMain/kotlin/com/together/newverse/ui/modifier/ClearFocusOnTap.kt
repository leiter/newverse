package com.together.newverse.ui.modifier

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import com.together.newverse.util.rememberKeyboardManager

/**
 * Takes focus off whatever holds it, and puts the keyboard away, when the person taps
 * the page rather than something on it.
 *
 * Put it on the outermost thing a screen owns: the root of a screen that renders
 * outside the scaffold (login, register, forced login), or the scaffold itself. It
 * matters most on iOS, where there is no system back button to dismiss the keyboard
 * with.
 *
 * **Which pass, and why.** Two earlier versions used `detectTapGestures`, which waits
 * on the Main pass -- children first. Outside the scaffold that is enough; on a
 * scaffold it never fired once, because a routed screen is full of lists and
 * scrollable columns and they are asked before the scaffold ever is. Listening on the
 * Initial pass reaches the scaffold, but on its own it fires for taps on the text
 * field too and clears the focus the field has just taken, which stopped the hero card
 * folding at all.
 *
 * So the down is taken on the **Initial** pass, before any child can hide it, and the
 * decision is made on the **Final** pass, after every child has had its say: if anyone
 * consumed the gesture -- a button, a product card, the text field being tapped to
 * place the caret, a list being scrolled -- it was a tap on *something* and focus stays
 * where that child wants it. Only a gesture nobody claimed counts as a tap on the page.
 * Nothing here is consumed, so adding it cannot take a gesture away from a child.
 *
 * **Why focus is moved and not merely cleared.** `clearFocus(force = true)` is enough
 * on a Pixel and in the emulator, and is *not* enough on the Huawei BAH-L09 (API 24),
 * which is where this was finally measured. There, 16 ms after the field reported
 * `focused=false` it reported `focused=true` again -- the platform re-grants window
 * focus to the AndroidComposeView on an empty clear, Compose restores the element that
 * last held it, the refocused text field asks for the IME, and that request lands
 * after our hide. The keyboard stayed up with the caret still blinking, however the
 * hide was asked for (the Compose controller and `InputMethodManager` directly were
 * both tried and both lost the race). Handing focus to a sink on this very node leaves
 * nothing to restore: the field loses focus and stays without it. Verified on the
 * device for the hero quantity field and the search field, with the product grid,
 * the cards and scrolling untouched.
 *
 * The sink is a bare [focusTarget], not `focusable()`: no indication, no semantics, so
 * it adds no stop for a screen reader.
 */
@Composable
fun Modifier.clearFocusOnTap(): Modifier {
    val focusManager = LocalFocusManager.current
    val keyboardManager = rememberKeyboardManager()
    // Somewhere for focus to go. See above for why taking it away is not enough.
    val sink = remember { FocusRequester() }
    return this
        .focusRequester(sink)
        .focusTarget()
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var claimedByAChild = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    if (event.changes.any { it.isConsumed }) claimedByAChild = true
                    if (event.changes.all { !it.pressed }) break
                }
                if (!claimedByAChild) {
                    // The sink is on this node, so it is attached whenever this runs;
                    // clearing is the fallback should that ever stop being true.
                    runCatching { sink.requestFocus() }
                        .onFailure { focusManager.clearFocus(force = true) }
                    keyboardManager.hide()
                }
            }
        }
}
