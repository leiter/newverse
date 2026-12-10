package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.theme.AppTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.domain.model.Fulfilment
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.articleKey
import com.together.newverse.domain.model.nearlyGoneAgainst
import com.together.newverse.domain.model.UnorderableReason
import com.together.newverse.domain.model.unorderableAgainst
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.Order
import com.together.newverse.ui.state.BasketScreenState
import com.together.newverse.ui.state.BasketMergeMode
import com.together.newverse.ui.state.MergeConflictType
import com.together.newverse.ui.state.BuyBasketScreenAction
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.util.OrderDateUtils
import kotlin.time.Instant
import kotlinx.datetime.number
import newverse.shared.generated.resources.*
import com.together.newverse.ui.screens.buy.components.CheckoutConfirmDialog
import com.together.newverse.util.Log


private const val TAG = "BasketScreen"

/**
 * Basket Screen - Now receives state and callbacks from parent
 */
@Composable
fun BasketScreen(
    state: BasketScreenState,
    currentArticles: List<Article>,
    onAction: (BuyBasketScreenAction) -> Unit,
    onNavigateToOrders: () -> Unit = {},
    /** Opens one article's detail page, by article id — where a row's amount is set. */
    onNavigateToProductDetail: (String) -> Unit = {},
    isDemoMode: Boolean = false,
    /**
     * Approval as *known and granted*, not `!isDemoMode` — see `BuyAppState.isApproved`.
     * Together with `state.orderIsDemo` it decides whether the loaded order is a
     * leftover demo order the buyer still has to confirm or verwerfen.
     */
    isApproved: Boolean = false,
    canRequestAccess: Boolean = false,
    onRequestAccess: () -> Unit = {},
    /** The market whose conditions moved these prices; empty when none did. */
    pricedAtMarketName: String = "",
    /** The markets this buyer may collect at, for the checkout confirmation. */
    eligibleMarkets: List<Market> = emptyList(),
    /**
     * Street and number as the buyer's profile holds them, for the one-tap fill-in at
     * checkout. Passed in rather than mirrored onto the basket state: the profile has
     * one owner, and a copy on the basket would be the stale one.
     */
    profileAddress: DeliveryAddress = DeliveryAddress.NONE,
    /** The buyer's usual collection time from their profile; empty if they hold none. */
    profilePickupTime: String = "",
    /** The number their profile holds, for the one-tap fill-in; empty if none. */
    profilePhone: String = "",
    /** The buyer's own name, to tell "somebody else is collecting" from "me". */
    profileName: String = "",
    orderId: String? = null,
    orderDate: String? = null
) {
    // Load order if provided and not already loaded
    LaunchedEffect(orderId, orderDate) {
        if (orderId != null && orderDate != null && state.orderId != orderId) {
            Log.d(TAG) { "BasketScreen: Loading order - orderId=$orderId, date=$orderDate" }
            onAction(BuyBasketScreenAction.LoadOrder(orderId, orderDate))
        }
    }

    BasketContent(
        state = state,
        currentArticles = currentArticles,
        onAction = onAction,
        onNavigateToOrders = onNavigateToOrders,
        onNavigateToProductDetail = onNavigateToProductDetail,
        isDemoMode = isDemoMode,
        isApproved = isApproved,
        canRequestAccess = canRequestAccess,
        onRequestAccess = onRequestAccess,
        pricedAtMarketName = pricedAtMarketName,
        eligibleMarkets = eligibleMarkets,
        profileAddress = profileAddress,
        profilePickupTime = profilePickupTime,
        profilePhone = profilePhone,
        profileName = profileName
    )
}

/**
 * Basket Content - Stateless composable
 *
 * @param state The screen state
 * @param currentArticles The list of currently loaded articles with current prices
 * @param onAction Callback for user actions
 * @param onNavigateToOrders Callback to navigate to order history
 * @param onNavigateToProductDetail Opens an article's detail page, by article id
 * @param isDemoMode Whether this order would be placed as a demo order
 * @param canRequestAccess Whether requesting access is still an option (AccessStatus.NONE)
 * @param onRequestAccess Opens the access card on the profile page
 * @param pricedAtMarketName Market whose price conditions apply; empty when none do
 */
@Composable
fun BasketContent(
    state: BasketScreenState,
    currentArticles: List<Article>,
    onAction: (BuyBasketScreenAction) -> Unit,
    onNavigateToOrders: () -> Unit = {},
    onNavigateToProductDetail: (String) -> Unit = {},
    isDemoMode: Boolean = false,
    isApproved: Boolean = false,
    canRequestAccess: Boolean = false,
    onRequestAccess: () -> Unit = {},
    pricedAtMarketName: String = "",
    eligibleMarkets: List<Market> = emptyList(),
    profileAddress: DeliveryAddress = DeliveryAddress.NONE,
    /** The buyer's usual collection time from their profile; empty if they hold none. */
    profilePickupTime: String = "",
    /** The number their profile holds, for the one-tap fill-in; empty if none. */
    profilePhone: String = "",
    /** The buyer's own name, to tell "somebody else is collecting" from "me". */
    profileName: String = ""
) {
    // Items the seller has withdrawn since they went into the basket. Derived from
    // the catalogue rather than stored on the state: the basket is persisted and
    // long-lived, and a stored copy would be the stale one.
    val unorderable = remember(state.items, currentArticles, state.originalOrderItems) {
        state.items.unorderableAgainst(currentArticles, committed = state.originalOrderItems)
    }
    val unorderableIds = remember(unorderable) { unorderable.map { it.articleId }.toSet() }

    // Rows whose remedy is a smaller number rather than an empty line. Kept apart from
    // `unorderableIds` because the two want opposite things from the row: a withdrawn
    // article offers nothing but removal, while this one must keep the control that
    // sets the amount — the row told the buyer to reduce and then hid the only button
    // that could.
    val overCommittedIds = remember(unorderable) {
        unorderable.filter { it.reason == UnorderableReason.OVER_COMMITTED }
            .map { it.articleId }.toSet()
    }

    // A demo order the buyer is now approved to make real. Its destructive action is a
    // delete, not a Storno: the seller never saw it, and past the edit deadline a Storno
    // is refused outright, which left the buyer holding a record they could not remove.
    val awaitsConfirmation = state.orderId != null && state.orderIsDemo && isApproved

    // The stall this basket is aimed at: the slot the buyer picked, or the market the
    // order being edited was placed at. Loading an order leaves `selectedMarketId`
    // empty on purpose, so the second is the only one an edit has.
    val basketMarket = remember(state.selectedMarketId, state.orderMarketId, eligibleMarkets) {
        eligibleMarkets.firstOrNull { it.id == state.selectedMarketId }
            ?: eligibleMarkets.firstOrNull { it.id == state.orderMarketId }
    }

    // A delivery with nowhere to go, read the same way the ViewModel's gate reads it
    // so the save button goes off rather than the refusal arriving after the tap.
    val addressMissing = state.fulfilment == Fulfilment.DELIVERY &&
        !state.deliveryAddress.isComplete

    // Items the shop is nearly out of. Nothing holds them for this buyer, and
    // without a word here their first notice is checkout refusing the order.
    val nearlyGoneIds = remember(state.items, currentArticles, state.originalOrderItems) {
        state.items.nearlyGoneAgainst(currentArticles, committed = state.originalOrderItems)
    }

    // Show dialogs outside the LazyColumn
    if (state.showDatePicker) {
        DatePickerDialog(
            availableDates = state.availablePickupDates,
            selectedDate = state.selectedPickupDate,
            slots = state.availableSlots,
            marketNames = state.marketNames,
            pickupOnlyMarketIds = eligibleMarkets.filterNot { it.allowsDelivery }
                .map { it.id }.toSet(),
            anyMarketDelivers = eligibleMarkets.any { it.allowsDelivery },
            onDateSelected = { date ->
                onAction(BuyBasketScreenAction.SelectPickupDate(date))
            },
            onDismiss = { onAction(BuyBasketScreenAction.HideDatePicker) }
        )
    }

    // The confirmation before the order is written. Rendered with the other dialogs
    // outside the LazyColumn so it is shared by the single-column and two-pane
    // layouts rather than duplicated into both.
    if (state.showCheckoutConfirm && state.selectedPickupDate != null) {
        CheckoutConfirmDialog(
            pickupDate = state.selectedPickupDate,
            market = basketMarket,
            // Named only when there is a choice of where: with one stall the row says
            // nothing the buyer does not know.
            marketName = if (state.marketNames.size > 1) {
                state.marketNames[state.selectedMarketId].orEmpty()
            } else "",
            total = state.total,
            isDemoMode = isDemoMode,
            fulfilment = state.fulfilment,
            deliveryAddress = state.deliveryAddress,
            profileAddress = profileAddress,
            pickupTime = state.pickupTime,
            profilePickupTime = profilePickupTime,
            pickupName = state.pickupName,
            pickupPhone = state.pickupPhone,
            profilePhone = profilePhone,
            orderError = state.orderError,
            onFulfilmentChange = { onAction(BuyBasketScreenAction.SetFulfilment(it)) },
            onDeliveryAddressChange = { onAction(BuyBasketScreenAction.SetDeliveryAddress(it)) },
            onSaveAddressToProfile = {
                onAction(BuyBasketScreenAction.SaveDeliveryAddressToProfile)
            },
            onPickupTimeChange = { onAction(BuyBasketScreenAction.SetPickupTime(it)) },
            onSavePickupTimeToProfile = {
                onAction(BuyBasketScreenAction.SavePickupTimeToProfile)
            },
            onPickupNameChange = { onAction(BuyBasketScreenAction.SetPickupName(it)) },
            onPickupPhoneChange = { onAction(BuyBasketScreenAction.SetPickupPhone(it)) },
            onSavePhoneToProfile = {
                onAction(BuyBasketScreenAction.SavePickupPhoneToProfile)
            },
            onConfirm = { onAction(BuyBasketScreenAction.ConfirmCheckout) },
            onChangeSlot = { onAction(BuyBasketScreenAction.ShowDatePicker) },
            onDismiss = { onAction(BuyBasketScreenAction.DismissCheckout) }
        )
    }

    state.pendingSlotPriceChange?.let { pending ->
        PriceChangeDialog(
            pending = pending,
            marketName = state.marketNames[pending.slot.marketId].orEmpty(),
            onConfirm = { onAction(BuyBasketScreenAction.ConfirmSlotPriceChange) },
            onDismiss = { onAction(BuyBasketScreenAction.DismissSlotPriceChange) }
        )
    }

    if (state.showReorderDatePicker) {
        ReorderDatePickerDialog(
            availableDates = state.availablePickupDates,
            isReordering = state.isReordering,
            onDateSelected = { date ->
                onAction(BuyBasketScreenAction.ReorderWithNewDate(date, currentArticles))
            },
            onDismiss = {
                onAction(BuyBasketScreenAction.HideReorderDatePicker)
            }
        )
    }

    if (state.showMergeDialog && state.existingOrderForMerge != null) {
        val visibleConflicts = when (state.mergeMode) {
            BasketMergeMode.HISTORY_REORDER -> state.mergeConflicts.filter {
                it.conflictType == MergeConflictType.QUANTITY_CHANGED
            }
            BasketMergeMode.CHECKOUT_EXISTING_ORDER -> state.mergeConflicts
        }
        OrderMergeDialog(
            existingOrder = state.existingOrderForMerge,
            conflicts = visibleConflicts,
            isMerging = state.isMerging,
            onResolveConflict = { productId, resolution ->
                onAction(BuyBasketScreenAction.ResolveMergeConflict(productId, resolution))
            },
            onConfirm = { onAction(BuyBasketScreenAction.ConfirmMerge) },
            onDismiss = { onAction(BuyBasketScreenAction.HideMergeDialog) }
        )
    }

    // Draft warning dialog (when loading order with unsaved draft)
    if (state.showDraftWarningDialog) {
        DraftWarningDialog(
            draftItemCount = state.draftItemCount,
            onSaveAndContinue = { onAction(BuyBasketScreenAction.SaveDraftAndLoadOrder) },
            onDiscardAndContinue = { onAction(BuyBasketScreenAction.DiscardDraftAndLoadOrder) },
            onCancel = { onAction(BuyBasketScreenAction.HideDraftWarningDialog) }
        )
    }

    // Cancel order confirmation dialog
    if (state.showCancelConfirmDialog) {
        CancelOrderDialog(
            isDiscard = awaitsConfirmation,
            onConfirm = { onAction(BuyBasketScreenAction.CancelOrder) },
            onDismiss = { onAction(BuyBasketScreenAction.HideCancelConfirmDialog) }
        )
    }

    // On Expanded windows (tablet landscape) show items on the left and a
    // fixed summary column (date, total, actions) on the right.
    if (LocalWindowWidthClass.current == WindowWidthClass.Expanded) {
        BasketTwoPane(
            state = state,
            basketMarket = basketMarket,
            addressMissing = addressMissing,
            profileAddress = profileAddress,
            profilePickupTime = profilePickupTime,
            profilePhone = profilePhone,
            profileName = profileName,
            unorderableIds = unorderableIds,
            unorderable = unorderable,
            overCommittedIds = overCommittedIds,
            nearlyGoneIds = nearlyGoneIds,
            onAction = onAction,
            onNavigateToOrders = onNavigateToOrders,
            onNavigateToProductDetail = onNavigateToProductDetail,
            isDemoMode = isDemoMode,
            awaitsConfirmation = awaitsConfirmation,
            canRequestAccess = canRequestAccess,
            onRequestAccess = onRequestAccess,
            pricedAtMarketName = pricedAtMarketName
        )
        return
    }

    // Single scrollable LazyColumn for all content
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppTheme.dimens.spacing.l),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.l),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = AppTheme.dimens.spacing.l)
    ) {
        // Somebody -- the buyer themselves, on their other phone -- changed this
        // basket while an edit was open here. The change is held rather than applied
        // over the edit, so it is said out loud instead of resolved silently.
        if (state.remoteBasketChangePending) {
            item { RemoteBasketChangeNotice() }
        }

        // Order information card (for existing orders)
        if (state.orderId != null && state.pickupDate != null && state.createdDate != null) {
            item {
                val orderStatus = OrderDateUtils.getOrderWindowStatus(
                    Instant.fromEpochMilliseconds(state.pickupDate)
                )
                OrderInfoCard(
                    orderId = state.orderId,
                    pickupDate = state.pickupDate,
                    createdDate = state.createdDate,
                    canEdit = state.canEdit,
                    hasChanges = state.hasPendingEdits,
                    orderStatus = orderStatus,
                    isEditMode = state.isEditMode,
                    fulfilment = state.fulfilment,
                    deliveryAddress = state.deliveryAddress,
                    profileAddress = profileAddress,
                    pickupTime = state.pickupTime,
                    profilePickupTime = profilePickupTime,
                    pickupName = state.pickupName,
                    pickupPhone = state.pickupPhone,
                    profilePhone = profilePhone,
                    profileName = profileName,
                    deliveryOffered = basketMarket?.allowsDelivery != false,
                    addressMissing = addressMissing,
                    onFulfilmentChange = { onAction(BuyBasketScreenAction.SetFulfilment(it)) },
                    onDeliveryAddressChange = {
                        onAction(BuyBasketScreenAction.SetDeliveryAddress(it))
                    },
                    onSaveAddressToProfile = {
                        onAction(BuyBasketScreenAction.SaveDeliveryAddressToProfile)
                    },
                    onPickupTimeChange = { onAction(BuyBasketScreenAction.SetPickupTime(it)) },
                    onSavePickupTimeToProfile = {
                        onAction(BuyBasketScreenAction.SavePickupTimeToProfile)
                    },
                    onPickupNameChange = { onAction(BuyBasketScreenAction.SetPickupName(it)) },
                    onPickupPhoneChange = { onAction(BuyBasketScreenAction.SetPickupPhone(it)) },
                    onSavePhoneToProfile = {
                        onAction(BuyBasketScreenAction.SavePickupPhoneToProfile)
                    },
                    onEnableEditing = { onAction(BuyBasketScreenAction.EnableEditing) },
                    onDisableEditing = { onAction(BuyBasketScreenAction.DisableEditing) },
                    onUpdateOrder = { onAction(BuyBasketScreenAction.UpdateOrder) },
                    awaitsConfirmation = awaitsConfirmation,
                    onCancelOrder = { onAction(BuyBasketScreenAction.ShowCancelConfirmDialog) },
                    onShowReorderDatePicker = { onAction(BuyBasketScreenAction.ShowReorderDatePicker) }
                )
            }
        }

        if (state.orderSuccess || state.cancelSuccess || state.reorderSuccess || state.orderError != null) {
            item { BasketStatusMessages(state) }
        }

        // Pickup date selector (for new orders)
        if (state.orderId == null && state.items.isNotEmpty()) {
            item {
                PickupDateSelector(
                    selectedDate = state.selectedPickupDate,
                    onShowPicker = { onAction(BuyBasketScreenAction.ShowDatePicker) }
                )
            }
        }

        // Empty basket or items list
        if (state.items.isEmpty()) {
            item { BasketEmptyCard(onNavigateToOrders = onNavigateToOrders) }
        } else {
            if (unorderable.isNotEmpty()) {
                item { UnorderableNoticeCard(unorderable) }
            }
            // Basket items
            items(state.items) { item ->
                BasketItemCard(
                    productName = item.productName,
                    price = item.price,
                    unit = item.unit,
                    quantity = item.amountCount,
                    canEdit = state.isEditMode || state.orderId == null,
                    isUnorderable = item.articleKey() in unorderableIds,
                    isOverCommitted = item.articleKey() in overCommittedIds,
                    isNearlyGone = item.articleKey() in nearlyGoneIds,
                    onRemove = { onAction(BuyBasketScreenAction.RemoveItem(item.productId)) },
                    onOpenDetail = item.articleKey()
                        .takeIf { it.isNotEmpty() }
                        ?.let { key -> { onNavigateToProductDetail(key) } }
                )
            }

            // Divider
            item {
                HorizontalDivider()
            }

            item { BasketTotalCard(total = state.total) }

            // Action buttons
            if (state.orderId == null) {
                if (isDemoMode) {
                    item {
                        DemoOrderNotice(
                            canRequestAccess = canRequestAccess,
                            onRequestAccess = onRequestAccess,
                            pricedAtMarketName = pricedAtMarketName
                        )
                    }
                }
                item { CheckoutButton(state, onAction) }
            }
        }
    }
}
