package com.together.newverse.ui.state

import androidx.compose.runtime.Composable
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.ui.components.displayName
import com.together.newverse.ui.kit.PriceLineSpec
import com.together.newverse.ui.kit.PriceRowSpec
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.price_breakdown_base
import org.jetbrains.compose.resources.stringResource

/** The breakdown spec of a resolved price; a line says the seller's note, or the cause's name. */
@Composable
fun ResolvedPrice.toPriceRowSpec(id: String): PriceRowSpec = PriceRowSpec(
    id = id,
    baseLabel = stringResource(Res.string.price_breakdown_base),
    base = base,
    lines = components.map { PriceLineSpec(it.note.ifBlank { it.cause.displayName() }, it.amount) },
    gross = gross,
)
