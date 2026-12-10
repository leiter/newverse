package com.together.newverse.ui.screens.sell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import com.together.newverse.ui.adaptive.AdaptiveDefaults
import com.together.newverse.ui.adaptive.LocalWindowWidthClass
import com.together.newverse.ui.adaptive.WindowWidthClass
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.PART_RETRY
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.StateViewSpec
import com.together.newverse.ui.state.ErrorState
import com.together.newverse.ui.state.core.AsyncState
import com.together.newverse.ui.state.core.AsyncStateContent
import com.together.newverse.ui.state.toErrorState
import com.together.newverse.ui.state.toStateViewSpec
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.util.formatString
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Orders screen for sellers to manage incoming orders.
 * Uses AsyncStateContent for clean loading/error/success handling.
 */
@Composable
fun OrdersScreen(
    viewModel: OrdersViewModel = koinViewModel(),
    onOrderClick: (String) -> Unit = {}
) {
    val ordersState by viewModel.ordersState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clearButtonLabel = stringResource(Res.string.demo_orders_clear_button)
    val clearResultLabel = stringResource(Res.string.demo_orders_clear_result)
    val clearNoneLabel = stringResource(Res.string.demo_orders_clear_none)

    // On Expanded windows (tablet landscape) show list + detail side by side
    val useTwoPane = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    var selectedOrderId by rememberSaveable { mutableStateOf<String?>(null) }

    // Orders whose pickup day has gone by are the seller's archive, not their work
    // list: hidden until asked for, so the screen opens on what still has to be
    // packed. The choice is per visit, not persisted.
    var showOutdated by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = AppTheme.dimens.spacing.l)
        ) {
            AsyncStateContent(
                state = ordersState,
                onRetry = { viewModel.refresh() },
                loadingContent = {
                    StateView(StateViewSpec("orders", StateKind.Loading, stringResource(Res.string.order_history_loading)), {})
                },
                errorContent = { _, _ ->
                    val error = (ordersState as? AsyncState.Error)?.toErrorState() ?: ErrorState("")
                    StateView(error.toStateViewSpec("orders"), { if (it.part == PART_RETRY) viewModel.refresh() })
                }
            ) { orders ->
                val onClearDemoOrders: () -> Unit = {
                    viewModel.clearOldDemoOrders(
                        onSuccess = { count ->
                            scope.launch {
                                val msg = if (count > 0) {
                                    clearResultLabel.replace("%1\$d", count.toString())
                                } else {
                                    clearNoneLabel
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onError = { error ->
                            scope.launch { snackbarHostState.showSnackbar(error) }
                        }
                    )
                }

                if (useTwoPane) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                            OrdersContent(
                                orders = orders,
                                showOutdated = showOutdated,
                                onToggleShowOutdated = { showOutdated = !showOutdated },
                                onOrderClick = { selectedOrderId = it },
                                onClearDemoOrders = onClearDemoOrders
                            )
                        }
                        VerticalDivider()
                        Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                            val selected = selectedOrderId?.takeIf { id -> orders.any { it.id == id } }
                            if (selected != null) {
                                OrderDetailScreen(
                                    orderId = selected,
                                    onNavigateBack = { selectedOrderId = null },
                                    viewModel = viewModel
                                )
                            } else {
                                OrderDetailPlaceholder()
                            }
                        }
                    }
                } else {
                    OrdersContent(
                        orders = orders,
                        showOutdated = showOutdated,
                        onToggleShowOutdated = { showOutdated = !showOutdated },
                        onOrderClick = onOrderClick,
                        onClearDemoOrders = onClearDemoOrders
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderDetailPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(Res.string.orders_select_prompt),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * An order counts as outdated once its pickup *day* is over, not once its pickup
 * time has passed: an order picked up at 9:00 is still today's work at 14:00, and
 * the seller is standing at the stall with the day's list open.
 */
private fun startOfTodayMillis(): Long {
    val timeZone = TimeZone.currentSystemDefault()
    return kotlin.time.Clock.System.now()
        .toLocalDateTime(timeZone)
        .date
        .atStartOfDayIn(timeZone)
        .toEpochMilliseconds()
}

@Composable
private fun OrdersContent(
    orders: List<Order>,
    showOutdated: Boolean,
    onToggleShowOutdated: () -> Unit,
    onOrderClick: (String) -> Unit,
    onClearDemoOrders: () -> Unit = {}
) {
    val startOfToday = remember { startOfTodayMillis() }
    val outdatedCount = remember(orders, startOfToday) {
        orders.count { it.pickUpDate < startOfToday }
    }
    val visibleOrders = remember(orders, showOutdated, startOfToday) {
        if (showOutdated) orders else orders.filter { it.pickUpDate >= startOfToday }
    }
    // A cancellation whose pickup day is still ahead is the one thing on this screen
    // the seller has no work for: it must not be packed, and it must not take a card's
    // worth of space from an order that does. Folded into a single row, countable,
    // openable when the seller wants to know who called it off. A cancellation whose
    // day has gone by is already archive and stays in the outdated bucket.
    val cancelledUpcoming = remember(visibleOrders, startOfToday) {
        visibleOrders.filter { it.status == OrderStatus.CANCELLED && it.pickUpDate >= startOfToday }
    }
    val workOrders = remember(visibleOrders, cancelledUpcoming) {
        val folded = cancelledUpcoming.map { it.id }.toSet()
        visibleOrders.filter { it.id !in folded }
    }

    val showAllLabel = formatString(
        stringResource(Res.string.orders_show_outdated),
        outdatedCount
    )
    val hideLabel = stringResource(Res.string.orders_hide_outdated)

    // Which cards are open. Per visit, not persisted: the seller opens one card,
    // packs it, and the screen should come back closed the next time they look.
    var expandedIds by remember { mutableStateOf(emptySet<String>()) }
    var cancelledExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (outdatedCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ActionButton(
                    ActionButtonSpec("outdated", if (showOutdated) hideLabel else showAllLabel, ButtonVariant.Text),
                    { onToggleShowOutdated() }
                )
            }
        }

        if (visibleOrders.isEmpty()) {
            // Empty state. "No orders at all" and "nothing current, but there is an
            // archive" are different things to tell the seller.
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                StateView(
                    StateViewSpec(
                        "orders",
                        StateKind.Empty,
                        stringResource(
                            if (outdatedCount > 0 && !showOutdated) Res.string.orders_no_current_message
                            else Res.string.no_orders_message
                        )
                    ),
                    {}
                )
            }
        } else {
            // Orders list
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = AdaptiveDefaults.ListItemMinWidth),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)
            ) {
                if (cancelledUpcoming.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        CancelledOrdersCard(
                            orders = cancelledUpcoming,
                            expanded = cancelledExpanded,
                            onToggleExpand = { cancelledExpanded = !cancelledExpanded },
                            onOrderClick = onOrderClick
                        )
                    }
                }
                items(workOrders) { order ->
                    SellerOrderCard(
                        order = order,
                        expanded = order.id in expandedIds,
                        onToggleExpand = {
                            expandedIds = if (order.id in expandedIds) {
                                expandedIds - order.id
                            } else {
                                expandedIds + order.id
                            }
                        },
                        onClick = { onOrderClick(order.id) }
                    )
                }
            }
        }

        // Demo orders cleanup button
        ActionButton(
            ActionButtonSpec("clear-demo", stringResource(Res.string.demo_orders_clear_button), ButtonVariant.Secondary),
            { onClearDemoOrders() },
            modifier = Modifier.fillMaxWidth().padding(vertical = AppTheme.dimens.spacing.s)
        )
    }
}
