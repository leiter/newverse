package com.together.newverse.ui.state.buy

import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.MarketPricing
import com.together.newverse.domain.model.pricedWith
import com.together.newverse.domain.model.resolvePrice
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.articleKey
import com.together.newverse.domain.model.orderableOnly
import com.together.newverse.ui.state.BasketMergeMode
import com.together.newverse.ui.state.BuyAppViewModel
import com.together.newverse.ui.state.MergeConflictType
import com.together.newverse.ui.state.MergeResolution
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * Take up a demo order now that the seller has approved this buyer.
 *
 * The items come across, re-priced against the catalogue as it stands and minus anything
 * withdrawn since. The pickup slot deliberately does not: the order was placed against a
 * day chosen while nothing was binding, and approval can arrive long after that day has
 * gone, so the buyer picks one that is open now and the basket re-prices against the
 * market they pick.
 *
 * Nothing is written here. The demo record stays exactly where it is until the real
 * order exists, so an abandoned confirmation costs the buyer nothing — see
 * `basketScreenCheckout`, which clears it only after the replacement is placed.
 */
internal fun BuyAppViewModel.confirmDemoOrder(order: Order) {
    viewModelScope.launch {
        basketRepository.clearBasket()
        val currentArticles = _state.value.mainScreen.articles
        val pricing = _state.value.activePricing
        val correctedItems = order.articles
            .orderableOnly(currentArticles)
            .map { correctArticleData(it, currentArticles, pricing) }
        for (item in correctedItems) {
            basketRepository.addItem(item)
        }

        _state.update { current ->
            current.copy(
                navigateToBasketAsTopLevel = true,
                showHistoryMergeDialog = false,
                tappedHistoryOrder = null,
                basketScreen = current.basketScreen.copy(
                    items = correctedItems,
                    total = correctedItems.sumOf { it.price * it.amountCount },
                    // A fresh basket, not the loaded order: confirming places a new
                    // order rather than editing the demo one in place.
                    orderId = null,
                    orderDate = null,
                    pickupDate = null,
                    createdDate = null,
                    isEditMode = false,
                    canEdit = true,
                    originalOrderItems = emptyList(),
                    hasChanges = false,
                    selectedPickupDate = null,
                    confirmingDemoOrderId = order.id,
                    confirmingDemoOrderDate = basketScreenFormatDateKey(order.pickUpDate),
                    orderSuccess = false,
                    orderError = null
                )
            )
        }
        basketScreenLoadAvailableDates()
    }
}

/**
 * Put a history order back to work.
 *
 * Two different things, chosen by the order's own pickup day:
 *
 * - **ahead of us** — the order is still live, so this is an edit. Its items are loaded
 *   over the basket and the buyer carries on in the basket screen, which knows it is
 *   editing a placed order.
 * - **behind us** — nothing to edit, so this is a fresh order of the same things, and
 *   the merge rules for a reorder apply.
 *
 * Either way the basket is replaced, so a draft already in it is a question and not a
 * casualty: the edit path asks through [BuyAppState.draftOverwriteOrder], the reorder
 * path through the merge dialog it has always used. This used to run off a tap on the
 * history row, and the edit path cleared the basket without asking anyone.
 */
internal fun BuyAppViewModel.reuseHistoryOrder(order: Order) {
    val daysUntilPickup = getDaysUntilPickup(order.pickUpDate)
    val isOutstandingOrder = daysUntilPickup >= 0
    val isBasketEmpty = basketRepository.observeBasket().value.isEmpty()

    if (isOutstandingOrder) {
        // The basket may already *be* this order: startup loads the most recent
        // editable one into it, which is the common case for a buyer with one order
        // open. Asking whether to overwrite a draft that is this order would be a
        // nonsense question, and a yes would make it worse — clearBasket forgets the
        // loaded order id, so the edit would come back as a second order for the same
        // day, to be reconciled at checkout.
        if (_state.value.basketScreen.orderId == order.id) {
            _state.update { it.copy(navigateToBasketAsTopLevel = true) }
            return
        }
        if (isBasketEmpty) {
            loadHistoryOrderIntoBasket(order)
        } else {
            _state.update { it.copy(draftOverwriteOrder = order) }
        }
        return
    }

    // For past orders, use original logic (reorder or merge)
    if (isBasketEmpty) {
        basketScreenLoadHistoryOrderAsReorder(order)
    } else {
        // Basket is not empty, so show the merge dialog.
        _state.update {
            it.copy(
                showHistoryMergeDialog = true,
                tappedHistoryOrder = order
            )
        }
    }
}

/** The buyer said the draft can go. */
internal fun BuyAppViewModel.confirmDraftOverwrite() {
    val order = _state.value.draftOverwriteOrder ?: return
    _state.update { it.copy(draftOverwriteOrder = null) }
    loadHistoryOrderIntoBasket(order)
}

/** The buyer kept the draft. The order is untouched — nothing was written either way. */
internal fun BuyAppViewModel.dismissDraftOverwrite() {
    _state.update { it.copy(draftOverwriteOrder = null) }
}

/**
 * Load a still-upcoming order into the basket as a fresh draft and go there.
 *
 * Replaces whatever the basket held, which is why every caller has either found it
 * empty or asked first.
 *
 * The basket's *identity* goes with its contents. Whatever placed order the screen had
 * open belongs to another pickup day now, and leaving that behind points every write at
 * it: `basketScreenUpdateOrder` writes `basketScreen.items` to `basketScreen.orderId`,
 * and `autoSaveStandingOrder` makes that write with no confirmation at all the moment
 * the buyer adds anything from the home screen. The result is this order's articles
 * saved onto a different one. So the identity is cleared, exactly as the reorder path
 * clears it by assigning a fresh `BasketScreenState` — the basket is a draft again, and
 * checkout reconciles it against whatever already stands for that day.
 */
private fun BuyAppViewModel.loadHistoryOrderIntoBasket(order: Order) {
    viewModelScope.launch {
        basketRepository.clearBasket()
        val currentArticles = _state.value.mainScreen.articles
        val pricing = _state.value.activePricing
        // A withdrawn article does not come back into the basket with the rest
        // of the order; it would only be refused at checkout.
        val correctedItems = order.articles
            .orderableOnly(currentArticles)
            .map { correctArticleData(it, currentArticles, pricing) }
        for (item in correctedItems) {
            basketRepository.addItem(item)
        }
        _state.update { current ->
            current.copy(
                navigateToBasketAsTopLevel = true,
                showHistoryMergeDialog = false,
                tappedHistoryOrder = null,
                draftOverwriteOrder = null,
                basket = current.basket.copy(
                    currentOrderId = null,
                    currentOrderDate = null
                ),
                basketScreen = current.basketScreen.copy(
                    items = correctedItems,
                    total = correctedItems.sumOf { it.price * it.amountCount },
                    orderId = null,
                    orderDate = null,
                    orderIsDemo = false,
                    pickupDate = null,
                    createdDate = null,
                    isEditMode = false,
                    canEdit = true,
                    originalOrderItems = emptyList(),
                    hasChanges = false,
                    // Nothing is waiting on the basket screen's own confirmation: the
                    // buyer asked for this from the history, and the basket they are
                    // about to see is the answer.
                    editedOnBasketScreen = false,
                    // The slot this order stands for, so checkout lands on it and meets
                    // the order there rather than asking the buyer to find it again.
                    // Date and market are written together — see [selectedMarketId].
                    selectedPickupDate = order.pickUpDate,
                    selectedMarketId = order.marketId,
                    orderSuccess = false,
                    orderError = null
                )
            )
        }
    }
}

internal fun BuyAppViewModel.mergeHistoryOrder() {
    viewModelScope.launch {
        val tappedOrder = _state.value.tappedHistoryOrder ?: return@launch
        val currentBasketItems = basketRepository.observeBasket().value
        val currentArticles = _state.value.mainScreen.articles
        val pricing = _state.value.activePricing

        val historicItems = tappedOrder.articles
            .orderableOnly(currentArticles)
            .map { correctArticleData(it, currentArticles, pricing) }
        val draftItems = currentBasketItems.map { correctArticleData(it, currentArticles, pricing) }

        val conflicts = basketScreenCalculateMergeConflicts(
            newItems = draftItems,
            existingItems = historicItems
        )
        val hasQuantityConflict = conflicts.any { it.conflictType == MergeConflictType.QUANTITY_CHANGED }

        if (!hasQuantityConflict) {
            val mergedItems = mergeItemsWithResolutions(
                historicItems = historicItems,
                draftItems = draftItems,
                conflicts = conflicts
            )
            basketRepository.clearBasket()
            for (item in mergedItems) basketRepository.addItem(item)

            // If there is already a placed order loaded for this pickup date, keep its
            // metadata so the basket screen continues to offer "Update Order".
            val basketState = _state.value.basketScreen
            val hasPlacedOrder = basketState.orderId != null
            val hasChanges = if (hasPlacedOrder)
                basketScreenCheckIfHasChanges(mergedItems, basketState.originalOrderItems) else false

            _state.update { current ->
                current.copy(
                    navigateToBasketAsTopLevel = true,
                    showHistoryMergeDialog = false,
                    tappedHistoryOrder = null,
                    orderHistory = current.orderHistory, // Keep existing state
                    basketScreen = current.basketScreen.copy(
                        items = mergedItems,
                        total = mergedItems.sumOf { it.price * it.amountCount },
                        hasChanges = hasChanges
                    )
                )
            }
        } else {
            _state.update { current ->
                current.copy(
                    navigateToBasketAsTopLevel = true,
                    showHistoryMergeDialog = false,
                    tappedHistoryOrder = null,
                    basketScreen = current.basketScreen.copy(
                        items = draftItems,
                        showMergeDialog = true,
                        mergeConflicts = conflicts,
                        existingOrderForMerge = tappedOrder.copy(articles = historicItems),
                        isMerging = false,
                        mergeMode = BasketMergeMode.HISTORY_REORDER
                    )
                )
            }
        }
    }
}

internal fun BuyAppViewModel.discardAndLoadHistoryOrder() {
    val tappedOrder = _state.value.tappedHistoryOrder ?: return
    hideHistoryMergeDialog()
    basketScreenLoadHistoryOrderAsReorder(tappedOrder)
}

internal fun BuyAppViewModel.hideHistoryMergeDialog() {
    _state.update {
        it.copy(
            showHistoryMergeDialog = false,
            tappedHistoryOrder = null
        )
    }
}

/**
 * An order line brought up to today's catalogue entry.
 *
 * Availability is not consulted here: a withdrawn article is dropped before it
 * reaches a basket (see `unorderableAgainst`/`orderableOnly`), and refusing to
 * refresh the price of one that slipped through would only show the buyer an old
 * price for something they cannot order anyway.
 */
internal fun correctArticleData(
    item: OrderedProduct,
    currentArticles: List<Article>,
    /**
     * The conditions of the market the basket is heading to. Without it this set
     * `price = article.price` — the seller's base price — so an order brought back
     * from history was repriced as if no market applied, and the stale
     * `priceComponents` were left describing a total they no longer summed to.
     * [MarketPricing.NONE] reproduces the old behaviour for a market with no
     * conditions, which is the only case where it was right.
     */
    pricing: MarketPricing,
): OrderedProduct {
    val article = currentArticles.find { it.id == item.articleKey() }
    return if (article != null) {
        item.copy(
            productName = article.productName,
            unit = article.unit
        ).pricedWith(resolvePrice(article, pricing))
    } else item
}

internal fun mergeItemsWithResolutions(
    historicItems: List<OrderedProduct>,
    draftItems: List<OrderedProduct>,
    conflicts: List<com.together.newverse.ui.state.MergeConflict>
): List<OrderedProduct> {
    val merged = mutableListOf<OrderedProduct>()
    val processedIds = mutableSetOf<String>()

    for (historic in historicItems) {
        val draft = draftItems.find { it.productId == historic.productId }
        val conflict = conflicts.find { it.productId == historic.productId }

        val finalItem = when {
            conflict != null -> when (conflict.resolution) {
                MergeResolution.ADD -> historic.copy(
                    amountCount = historic.amountCount + (draft?.amountCount ?: 0.0),
                    price = draft?.price ?: historic.price
                )
                MergeResolution.KEEP_EXISTING -> historic
                MergeResolution.USE_NEW -> draft ?: historic
                MergeResolution.UNDECIDED -> historic
            }
            draft != null -> draft // same productId, same qty — single copy
            else -> historic
        }
        merged.add(finalItem)
        processedIds.add(historic.productId)
    }

    for (draft in draftItems) {
        if (draft.productId !in processedIds) merged.add(draft)
    }
    return merged
}

private fun getDaysUntilPickup(pickupDate: Long): Long {
    val now = kotlin.time.Clock.System.now()
    val pickupInstant = kotlin.time.Instant.fromEpochMilliseconds(pickupDate)
    val todayDate = now.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).date
    val pickupLocalDate = pickupInstant.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).date
    return (pickupLocalDate.toEpochDays() - todayDate.toEpochDays())
}

private fun formatDateKey(timestamp: Long): String {
    val instant = kotlin.time.Instant.fromEpochMilliseconds(timestamp)
    val dateTime = instant.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
    val day = dateTime.day.toString().padStart(2, '0')
    val month = dateTime.month.number.toString().padStart(2, '0')
    val year = dateTime.year
    return "$year$month$day"
}
