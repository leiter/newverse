package com.together.newverse.ui.kit

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalFocusManager
import com.together.newverse.ui.a11y.fieldLabel
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import com.together.newverse.ui.a11y.fieldName
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.serialization.Serializable
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.toggle_hide
import newverse.shared.generated.resources.toggle_show
import org.jetbrains.compose.resources.stringResource

/**
 * What is typed, which picks the keyboard and how the text is shown: Password is
 * hidden behind a show/hide button; Multiline grows to a few lines; the rest are
 * one line.
 */
@Serializable
enum class InputKind { Text, Name, Email, Password, Number, Decimal, Phone, Url, Multiline, Search }

/** What the keyboard's action key does; it is reported as `Invoke(id, "ime")`. */
@Serializable
enum class InputIme { Default, Next, Done, Search, Send }

@Serializable
data class InputFieldSpec(
    val id: String,
    val label: String,
    val value: String,
    val kind: InputKind = InputKind.Text,
    val placeholder: String? = null,
    /** Help under the field. Replaced by [error] while there is one. */
    val supporting: String? = null,
    /** Set, the field is marked invalid and a screen reader says this. */
    val error: String? = null,
    val suffix: String? = null,
    /** A decorative icon before the text; the label already says what the field is. */
    val icon: IconRef? = null,
    /** Set, typing stops at this many characters and a counter shows how many are used. */
    val maxLength: Int? = null,
    /** False: [maxLength] still holds, but no counter shows (a name never comes near it). */
    val counted: Boolean = true,
    val ime: InputIme = InputIme.Default,
    /**
     * Set, a clear button sits at the end while there is text, labelled with this,
     * reporting `Invoke(id, "clear")`. It also gives focus up, so a host that folds
     * things away while the field is focused gets them back.
     */
    val clearLabel: String? = null,
)

const val INPUT_FIELD = "InputField"
const val PART_TEXT = "text"
const val PART_IME = "ime"
const val PART_REVEAL = "reveal"
const val PART_CLEAR = "clear"

/**
 * A labelled text field. Reports `TextChange(id, "text", value)` for every edit,
 * `Focus(id, "text", focused)`, and `Invoke(id, "ime")` from the keyboard's action
 * key. The value is the host's: the field shows [InputFieldSpec.value] and nothing
 * else. Disabled and Loading both take no input; neither has a skeleton, since a
 * field's frame is already there before its value is.
 */
@Composable
fun InputField(
    spec: InputFieldSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val enabled = state == KitState.Ready
    var revealed by rememberSaveable(spec.id) { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val password = spec.kind == InputKind.Password
    // Search: no visible label (the placeholder says it, the label is still the
    // field's name for a screen reader), a magnifier, and the search key gives focus
    // up as well as closing the keyboard, so a host watching focus sees the search end.
    val search = spec.kind == InputKind.Search
    val focusManager = LocalFocusManager.current
    val imeAction = spec.ime.toImeAction()
    val error = spec.error
    val max = spec.maxLength

    // The field holds its own text and caret, and takes the host's value only when that
    // value moves. A host answers a keystroke a frame or more later (a ViewModel's state
    // does); trusting the stale value in between threw typed text away and put the caret
    // back at the start, so fast typing came out scrambled. [reported] holds the texts
    // the host has not answered yet: one of them coming back is the echo of an earlier
    // keystroke, not a new value, and must not undo what was typed since.
    var field by remember(spec.id) { mutableStateOf(TextFieldValue(spec.value, TextRange(spec.value.length))) }
    var hostValue by remember(spec.id) { mutableStateOf(spec.value) }
    val reported = remember(spec.id) { mutableListOf<String>() }
    if (spec.value != hostValue) {
        hostValue = spec.value
        val echo = reported.indexOf(spec.value)
        when {
            spec.value == field.text -> reported.clear()
            // A StateFlow skips values, so everything before the echo is answered too.
            echo >= 0 -> repeat(echo + 1) { reported.removeAt(0) }
            else -> {
                reported.clear()
                field = TextFieldValue(spec.value, TextRange(spec.value.length))
            }
        }
    }
    val shown = field.text
    val below: String? = error ?: when {
        max != null && spec.counted && spec.supporting != null -> "${spec.supporting} · ${shown.length} / $max"
        max != null && spec.counted -> "${shown.length} / $max"
        else -> spec.supporting
    }

    OutlinedTextField(
        value = field,
        onValueChange = { typed ->
            val next = if (max != null && typed.text.length > max) {
                typed.copy(text = typed.text.take(max), selection = TextRange(max))
            } else typed
            val changed = next.text != field.text
            field = next
            if (changed) {
                reported += next.text
                onAction(KitAction.TextChange(spec.id, PART_TEXT, next.text))
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .kitTag(INPUT_FIELD, spec.id)
            .onFocusChanged {
                // The first callback reports the initial, unfocused state: not news.
                if (it.isFocused != focused) {
                    focused = it.isFocused
                    onAction(KitAction.Focus(spec.id, PART_TEXT, it.isFocused))
                }
            }
            .then(if (error != null) Modifier.semantics { error(error) } else Modifier)
            // One name for VoiceOver whether the field is empty, filled or focused (iOS only).
            .fieldName(spec.label),
        enabled = enabled,
        label = if (search) null else ({ Text(spec.label, modifier = Modifier.fieldLabel()) }),
        // One line: at large text a wrapped placeholder is cut in half.
        placeholder = spec.placeholder?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        suffix = spec.suffix?.let { { Text(it) } },
        leadingIcon = KitIcons.resolve(spec.icon ?: if (search) IconRef("search") else null)?.let { icon ->
            { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        },
        // An error appears while the person types, so it is announced as it comes.
        supportingText = below?.let {
            { Text(it, modifier = if (error != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier) }
        },
        isError = error != null,
        singleLine = spec.kind != InputKind.Multiline,
        minLines = if (spec.kind == InputKind.Multiline) 3 else 1,
        maxLines = if (spec.kind == InputKind.Multiline) 6 else 1,
        visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = spec.kind.keyboard(),
            capitalization = when (spec.kind) {
                InputKind.Name -> KeyboardCapitalization.Words
                InputKind.Text, InputKind.Multiline -> KeyboardCapitalization.Sentences
                else -> KeyboardCapitalization.None
            },
            autoCorrectEnabled = spec.kind == InputKind.Text || spec.kind == InputKind.Multiline,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onAny = {
            // Keep what the key does by default (Next moves on, Done closes the
            // keyboard), then tell the host.
            defaultKeyboardAction(imeAction)
            if (search) focusManager.clearFocus()
            onAction(KitAction.Invoke(spec.id, PART_IME))
        }),
        trailingIcon = if (password) {
            {
                TextButton(
                    onClick = { revealed = !revealed },
                    enabled = enabled,
                    modifier = Modifier.kitTag(INPUT_FIELD, spec.id, PART_REVEAL),
                ) { Text(stringResource(if (revealed) Res.string.toggle_hide else Res.string.toggle_show)) }
            }
        } else if (spec.clearLabel != null && shown.isNotEmpty()) {
            {
                IconAction(
                    IconActionSpec("${spec.id}-clear", IconRef("clear"), spec.clearLabel, tone = KitTone.Neutral),
                    {
                        // Focus goes too: on a tablet a tap on the page does not reliably
                        // take it off the field, and whatever the host folded away for the
                        // search would stay folded with no way left to ask for it.
                        focusManager.clearFocus()
                        onAction(KitAction.Invoke(spec.id, PART_CLEAR))
                    },
                    state = if (enabled) KitState.Ready else KitState.Disabled,
                )
            }
        } else null,
    )
}

private fun InputKind.keyboard(): KeyboardType = when (this) {
    InputKind.Text, InputKind.Name, InputKind.Multiline, InputKind.Search -> KeyboardType.Text
    InputKind.Email -> KeyboardType.Email
    InputKind.Password -> KeyboardType.Password
    InputKind.Number -> KeyboardType.Number
    InputKind.Decimal -> KeyboardType.Decimal
    InputKind.Phone -> KeyboardType.Phone
    InputKind.Url -> KeyboardType.Uri
}

private fun InputIme.toImeAction(): ImeAction = when (this) {
    InputIme.Default -> ImeAction.Default
    InputIme.Next -> ImeAction.Next
    InputIme.Done -> ImeAction.Done
    InputIme.Search -> ImeAction.Search
    InputIme.Send -> ImeAction.Send
}
