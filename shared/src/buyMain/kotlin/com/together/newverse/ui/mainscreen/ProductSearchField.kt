package com.together.newverse.ui.mainscreen

import com.together.newverse.ui.kit.PART_CLEAR
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.util.rememberKeyboardManager
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.cd_product_search
import newverse.shared.generated.resources.products_search_clear
import newverse.shared.generated.resources.products_search_placeholder
import org.jetbrains.compose.resources.stringResource

/**
 * Search input for the product list: an `InputField` of the Search kind, which has
 * no visible label (its name stays the field's label for a screen reader, since the
 * placeholder goes once text is in), a decorative magnifier, a labelled clear button
 * while there is a query, and a search key that gives focus up.
 *
 * [onFocusChanged] reports focus so the caller can give the search its own room:
 * the main screen collapses the hero card away while the field is focused and
 * brings it back when focus leaves.
 */
@Composable
fun ProductSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val keyboardManager = rememberKeyboardManager()

    // A search term is typed, not pasted, and the Copy/Paste popup lands right
    // on top of the suggestions below the field.
    NoTextSelectionMenu {
        InputField(
            InputFieldSpec(
                id = "product-search",
                // The field's name, not the placeholder: the placeholder disappears
                // once text is entered, so it is not a reliable label.
                label = stringResource(Res.string.cd_product_search),
                value = query,
                kind = InputKind.Search,
                placeholder = stringResource(Res.string.products_search_placeholder),
                ime = InputIme.Search,
                clearLabel = stringResource(Res.string.products_search_clear),
            ),
            onAction = { action ->
                when (action) {
                    is KitAction.TextChange -> onQueryChange(action.text)
                    is KitAction.Focus -> onFocusChanged(action.focused)
                    is KitAction.Invoke -> {
                        // The kit gives focus up for both; the keyboard is told too.
                        if (action.part == PART_CLEAR) onClear()
                        keyboardManager.hide()
                    }
                    else -> {}
                }
            },
            modifier = modifier,
        )
    }
}
