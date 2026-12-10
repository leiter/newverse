package com.together.newverse.domain.model

/**
 * Which of a buyer's orders the app works with. Shared by the repository and its
 * fake, so fake mode and a replayed snapshot pick the same order the real app does.
 */
object BuyerOrderSelection {

    /** The most recently created order still ahead and still editable, if any. */
    fun openEditable(orders: List<Order>, nowMillis: Long): Order? =
        orders.filter { it.pickUpDate > nowMillis && it.canEdit() }.maxByOrNull { it.createdDate }

    /** The order with the latest pickup still ahead, editable or not. */
    fun upcoming(orders: List<Order>, nowMillis: Long): Order? =
        orders.filter { it.pickUpDate > nowMillis }.maxByOrNull { it.pickUpDate }

    /** The buyer's own orders among [orders]: listed in [placedOrderIds], on the demo or the real side. */
    fun ownOrders(orders: List<Order>, placedOrderIds: Map<String, String>, isDemo: Boolean): List<Order> {
        val ids = placedOrderIds.values.toSet()
        return orders.filter { it.id in ids && (it.origin == OrderOrigin.DEMO) == isDemo }
    }
}
