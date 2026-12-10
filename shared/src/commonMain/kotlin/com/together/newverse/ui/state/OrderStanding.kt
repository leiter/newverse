package com.together.newverse.ui.state

import com.together.newverse.ui.kit.PillTone
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.basket_today
import newverse.shared.generated.resources.basket_tomorrow
import newverse.shared.generated.resources.order_status_editable
import newverse.shared.generated.resources.order_status_picked_up
import newverse.shared.generated.resources.order_status_scheduled
import newverse.shared.generated.resources.order_status_soon
import org.jetbrains.compose.resources.StringResource

/**
 * Where a buyer's order stands, in their terms: relative to its own pickup day, not
 * which lifecycle state it holds. One rule for the history row and the order detail.
 */
enum class OrderStanding(val label: StringResource, val tone: PillTone) {
    PICKED_UP(Res.string.order_status_picked_up, PillTone.Neutral),
    TODAY(Res.string.basket_today, PillTone.Highlight),
    TOMORROW(Res.string.basket_tomorrow, PillTone.Urgent),
    SOON(Res.string.order_status_soon, PillTone.Urgent),
    EDITABLE(Res.string.order_status_editable, PillTone.Primary),
    SCHEDULED(Res.string.order_status_scheduled, PillTone.Primary);

    companion object {
        /**
         * @param daysUntilPickup calendar days from today to the pickup day.
         * @param canEdit `Order.canEdit()`, the deadline rule.
         */
        fun of(daysUntilPickup: Long, canEdit: Boolean): OrderStanding = when {
            daysUntilPickup < 0 -> PICKED_UP
            daysUntilPickup == 0L -> TODAY
            daysUntilPickup == 1L -> TOMORROW
            daysUntilPickup <= 3 -> SOON
            canEdit -> EDITABLE
            else -> SCHEDULED
        }
    }
}
