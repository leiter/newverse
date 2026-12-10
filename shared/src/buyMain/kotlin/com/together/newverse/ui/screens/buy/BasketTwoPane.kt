package com.together.newverse.ui.screens.buy

import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.theme.AppTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.articleKey
import com.together.newverse.domain.model.UnorderableItem
import com.together.newverse.domain.model.Market
import com.together.newverse.ui.state.BasketScreenState
import com.together.newverse.ui.state.BuyBasketScreenAction
import com.together.newverse.util.OrderDateUtils
import kotlin.time.Instant
import kotlinx.datetime.number
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

// The basket side by side with its order, on wide windows, and the notices above both.

/**
 * Tablet-landscape basket layout: scrollable items on the left, a fixed summary
 * column (order info / pickup date, total, checkout actions) on the right.
 * All pieces are the same composables used by the single-column phone layout.
 */
@Composable
internal fun BasketTwoPane(
    state: BasketScreenState,
    /** The market this basket's order stands against, or null when none is known. */
    basketMarket: Market?,
    /** Whether a delivery is being asked for with no address to deliver to. */
    addressMissing: Boolean,
    profileAddress: DeliveryAddress,
    /** The buyer's usual collection time from their profile; empty if none. */
    profilePickupTime: String,
    /** The number their profile holds; empty if none. */
    profilePhone: String,
    /** The buyer's own name; a pickup name matching it means "me". */
    profileName: String,
    /** Article ids the seller has withdrawn; their rows say so and block ordering. */
    unorderableIds: Set<String>,
    /** The same items with their reasons, for the notice card's wording. */
    unorderable: List<UnorderableItem>,
    /** Of those, the ones to be reduced rather than removed. */
    overCommittedIds: Set<String>,
    /** Article ids the shop is nearly out of; their rows say so, nothing is blocked. */
    nearlyGoneIds: Set<String>,
    onAction: (BuyBasketScreenAction) -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToProductDetail: (String) -> Unit,
    isDemoMode: Boolean,
    /** A leftover demo order is removed, not cancelled — see `BasketContent`. */
    awaitsConfirmation: Boolean,
    canRequestAccess: Boolean,
    onRequestAccess: () -> Unit,
    pricedAtMarketName: String = ""
) {
    // Without an explicit traversal order a screen reader walks the two panes by
    // geometry and interleaves the item rows on the left with the summary rows on
    // the right. Group each pane and order the groups so the whole item list is
    // read first, then the pickup date / total / checkout column.
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppTheme.dimens.spacing.l)
            .semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.l)
    ) {
        // LEFT: status messages + items list
        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = 0f
                },
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
        ) {
            BasketStatusMessages(state)
            if (unorderableIds.isNotEmpty() && state.items.isNotEmpty()) {
                UnorderableNoticeCard(unorderable)
            }
            if (state.items.isEmpty()) {
                BasketEmptyCard(onNavigateToOrders = onNavigateToOrders)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m),
                    contentPadding = PaddingValues(vertical = AppTheme.dimens.spacing.s)
                ) {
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
                }
            }
        }

        // RIGHT: fixed summary column
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = 1f
                },
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.l)
        ) {
            if (state.orderId != null && state.pickupDate != null && state.createdDate != null) {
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
            } else if (state.orderId == null && state.items.isNotEmpty()) {
                PickupDateSelector(
                    selectedDate = state.selectedPickupDate,
                    onShowPicker = { onAction(BuyBasketScreenAction.ShowDatePicker) }
                )
            }

            if (state.items.isNotEmpty()) {
                BasketTotalCard(total = state.total)
            }

            // Checkout only for new orders (existing-order actions live in OrderInfoCard)
            if (state.orderId == null && state.items.isNotEmpty()) {
                if (isDemoMode) {
                    DemoOrderNotice(
                        canRequestAccess = canRequestAccess,
                        onRequestAccess = onRequestAccess,
                        pricedAtMarketName = pricedAtMarketName
                    )
                    Spacer(modifier = Modifier.height(AppTheme.dimens.spacing.s))
                }
                CheckoutButton(state, onAction)
            }
        }
    }
}

/**
 * Says what checkout is about to do while the buyer is in demo mode.
 *
 * Demo orders are real records - the first two are even written to Firebase
 * `demo_orders/` for the seller to see (see BuyAppViewModelBasket) - they are
 * simply not binding, which is the one thing the buyer needs to know here.
 */
@Composable
internal fun DemoOrderNotice(
    canRequestAccess: Boolean,
    onRequestAccess: () -> Unit,
    pricedAtMarketName: String = ""
) {
    Column {
    KitCard(KitCardSpec("demo-order", tone = CardTone.Highlight, raised = false, padding = CardPadding.Compact), onAction = {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
        ) {
            Icon(imageVector = Icons.Default.Info, contentDescription = null)
            Text(
                text = stringResource(Res.string.basket_demo_order_notice),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            // A blocked buyer has nothing to request, so the link would be a dead end.
            if (canRequestAccess) {
                ActionButton(
                    ActionButtonSpec("request-access", stringResource(Res.string.access_request_button), ButtonVariant.Text),
                    { onRequestAccess() }
                )
            }
        }
    }

        // Which market's prices these are. A demo buyer sees the real prices of the
        // market they chose rather than the bare catalogue price — pricing them
        // without the market's conditions would set an expectation the real order
        // breaks. So the market is named, next to the line saying the order is not
        // binding yet. `doc/guides/market-pricing-and-access-design.md` §2a.
        if (pricedAtMarketName.isNotEmpty()) {
            Text(
                text = stringResource(
                    Res.string.basket_demo_priced_at_market,
                    pricedAtMarketName
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = AppTheme.dimens.spacing.l, top = AppTheme.dimens.spacing.xs)
            )
        }
    }
}

