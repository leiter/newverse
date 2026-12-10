package com.together.newverse.ui.components

import androidx.compose.runtime.Composable
import com.together.newverse.domain.model.PriceCause
import org.jetbrains.compose.resources.stringResource
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.price_cause_handling
import newverse.shared.generated.resources.price_cause_neighborhood_rate
import newverse.shared.generated.resources.price_cause_stall_fee
import newverse.shared.generated.resources.price_cause_transport
import newverse.shared.generated.resources.price_cause_volume_commitment

/** The localized name of a price cause, used when the seller gave no note. */
@Composable
fun PriceCause.displayName(): String = stringResource(
    when (this) {
        PriceCause.STALL_FEE -> Res.string.price_cause_stall_fee
        PriceCause.TRANSPORT -> Res.string.price_cause_transport
        PriceCause.HANDLING -> Res.string.price_cause_handling
        PriceCause.NEIGHBORHOOD_RATE -> Res.string.price_cause_neighborhood_rate
        PriceCause.VOLUME_COMMITMENT -> Res.string.price_cause_volume_commitment
    }
)

/** `2,80 €`, and `+0,25 €` / `−0,15 €` for a signed component. */
fun formatEuro(amount: Double, signed: Boolean = false): String {
    val cents = kotlin.math.round(kotlin.math.abs(amount) * 100).toLong()
    val body = "${cents / 100},${(cents % 100).toString().padStart(2, '0')} €"
    return when {
        !signed -> body
        amount < 0 -> "−$body"
        else -> "+$body"
    }
}
