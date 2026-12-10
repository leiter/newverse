package com.together.newverse.ui.mainscreen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.together.newverse.domain.model.ProductCategory
import com.together.newverse.ui.kit.ChipRow
import com.together.newverse.ui.kit.ChipRowSpec
import com.together.newverse.ui.kit.ChipSpec
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.state.ProductFilterState
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * The home-screen filter chips.
 *
 * Four chips over two independent axes (see [ProductFilterState]), not one row of
 * mutually exclusive options:
 *
 *  - **Alle** bypasses everything. It is not a filter of its own, so it lights up
 *    whenever nothing is narrowed — including when the buyer switched the last chip
 *    off by hand.
 *  - **Favoriten** is one chip for the whole tri-state favourite axis, cycling
 *    bypassed -> favourites -> everything but favourites -> bypassed. It can be one
 *    chip only because it shows which of the three it is in: the positive state is
 *    filled and led by a check, and the inverted state is filled and led by a cancel
 *    icon *and* relabelled "Ohne Favoriten". That last part is the whole safety
 *    argument. A tri-state chip that signalled the inverted state by fill alone
 *    would look exactly like the positive one, so one tap too many would hide the
 *    buyer's favourites while the chip still read "Favoriten" — which is why this
 *    row used to carry two separate chips instead. The icon and the label together
 *    say what is happening, so the third state is now legible rather than hidden,
 *    and the axis costs one chip instead of two.
 *  - **Obst** and **Gemüse** are the category axis, exclusive with each other
 *    because an article cannot be both, and independent of the favourite axis:
 *    Favoriten + Obst is the favourite fruit.
 *
 * No state is more than two taps from being off, and the category chips turn
 * themselves off when tapped while on, so the row can never trap the buyer in a
 * filter whose only way out is a chip scrolled off the end.
 */
@Composable
internal fun CategoryChips(
    filterState: ProductFilterState,
    onCycleFavourite: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The label is localized; the value matched against the catalogue is the German
    // category name the articles are actually stored with, so an English UI still
    // filters on "Obst".
    val favouriteExcluded = filterState.includeFavourite == false
    // Deliberately Multi, not a single choice: these are two independent axes and
    // more than one chip can be on at a time, so announcing the row as "1 of 4"
    // would be a lie.
    val spec = ChipRowSpec(
        id = "filter",
        chips = listOf(
            ChipSpec("all", stringResource(Res.string.filter_all), filterState.isUnfiltered),
            ChipSpec(
                "fav",
                // The label is part of how the inverted state is told apart from the
                // positive one, not decoration: both are filled.
                stringResource(
                    if (favouriteExcluded) Res.string.filter_without_favourites
                    else Res.string.filter_favourites
                ),
                selected = filterState.includeFavourite != null,
                // Cancel, not a check: this chip is on, but it is subtracting.
                icon = IconRef(if (favouriteExcluded) "close" else "check"),
            ),
            ChipSpec(
                "obst",
                stringResource(Res.string.filter_obst),
                filterState.category == ProductCategory.OBST.displayName,
            ),
            ChipSpec(
                "gemuese",
                stringResource(Res.string.filter_gemuese),
                filterState.category == ProductCategory.GEMUESE.displayName,
            ),
        ),
    )
    ChipRow(
        spec,
        onAction = { action ->
            when (action.part) {
                "all" -> onReset()
                "fav" -> onCycleFavourite()
                "obst" -> onToggleCategory(ProductCategory.OBST.displayName)
                "gemuese" -> onToggleCategory(ProductCategory.GEMUESE.displayName)
            }
        },
        modifier = modifier,
    )
}
