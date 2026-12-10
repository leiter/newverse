package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.BookingPeriod
import com.together.newverse.domain.model.Money
import com.together.newverse.domain.model.Sale
import com.together.newverse.ui.a11y.productPriceLabel
import com.together.newverse.ui.state.core.AsyncState
import com.together.newverse.util.OrderDateUtils
import com.together.newverse.util.formatPrice
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.number
import newverse.shared.generated.resources.*
import newverse.shared.generated.resources.Res
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AbrechnungScreen(
    viewModel: AbrechnungViewModel = koinViewModel()
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val period by viewModel.period.collectAsState()
    val pickupSummary by viewModel.pickupSummary.collectAsState()
    val periodSummary by viewModel.periodSummary.collectAsState()
    val export by viewModel.export.collectAsState()
    val bookingMessage by viewModel.bookingMessage.collectAsState()
    var showWalkIn by remember { mutableStateOf(false) }

    AbrechnungContent(
        selectedTab = selectedTab,
        period = period,
        canGoNext = viewModel.canGoNext(period),
        pickupSummary = pickupSummary,
        periodSummary = periodSummary,
        onTabSelected = viewModel::selectTab,
        onPeriodTypeSelected = viewModel::setPeriodType,
        onPreviousPeriod = viewModel::previousPeriod,
        onNextPeriod = viewModel::nextPeriod,
        export = export,
        onExport = viewModel::exportPeriod,
        bookingMessage = bookingMessage,
        onRecordWalkIn = { showWalkIn = true },
        onCancelWalkIn = { sale -> viewModel.clearBookingMessage(); viewModel.cancelWalkInSale(sale) }
    )

    if (showWalkIn) {
        WalkInSaleDialog(
            onBooked = {
                showWalkIn = false
                // The sale is booked now; show the period it landed in.
                viewModel.showCurrentPeriod()
            },
            onDismiss = { showWalkIn = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbrechnungContent(
    selectedTab: AbrechnungTab,
    period: BookingPeriod,
    canGoNext: Boolean,
    pickupSummary: AsyncState<PickupSummary>,
    periodSummary: AsyncState<PeriodSummary>,
    onTabSelected: (AbrechnungTab) -> Unit,
    onPeriodTypeSelected: (PeriodType) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    export: ExportState = ExportState(),
    onExport: () -> Unit = {},
    bookingMessage: BookingMessage? = null,
    onRecordWalkIn: () -> Unit = {},
    onCancelWalkIn: (Sale) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
            Tab(
                selected = selectedTab == AbrechnungTab.PICKUP,
                onClick = { onTabSelected(AbrechnungTab.PICKUP) },
                text = { Text(stringResource(Res.string.abrechnung_tab_pickup)) }
            )
            Tab(
                selected = selectedTab == AbrechnungTab.PERIOD,
                onClick = { onTabSelected(AbrechnungTab.PERIOD) },
                text = { Text(stringResource(Res.string.abrechnung_tab_period)) }
            )
        }

        when (selectedTab) {
            AbrechnungTab.PICKUP -> PickupView(pickupSummary)
            AbrechnungTab.PERIOD -> PeriodView(
                periodSummary = periodSummary,
                period = period,
                canGoNext = canGoNext,
                onPeriodTypeSelected = onPeriodTypeSelected,
                onPreviousPeriod = onPreviousPeriod,
                onNextPeriod = onNextPeriod,
                export = export,
                onExport = onExport,
                bookingMessage = bookingMessage,
                onRecordWalkIn = onRecordWalkIn,
                onCancelWalkIn = onCancelWalkIn
            )
        }
    }
}

// ─── View 1: Nächste Abholung ──────────────────────────────────────────────

@Composable
private fun PickupView(state: AsyncState<PickupSummary>) {
    when (state) {
        AsyncState.Initial, AsyncState.Loading -> LoadingBox()
        is AsyncState.Error -> ErrorBox(state.message)
        is AsyncState.Success -> {
            val summary = state.data
            if (summary.orderCount == 0) {
                EmptyBox(stringResource(Res.string.abrechnung_no_orders))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(Modifier.height(8.dp)) }

                    item { PickupHeaderCard(summary) }

                    item { FinancialSummaryCard(summary.financials) }

                    item {
                        Text(
                            text = stringResource(Res.string.abrechnung_article_list),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp).semantics { heading() }
                        )
                    }

                    items(summary.aggregatedItems) { item ->
                        AggregatedArticleRow(item)
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PickupHeaderCard(summary: PickupSummary) {
    val dateStr = OrderDateUtils.formatDisplayDate(
        kotlin.time.Instant.fromEpochMilliseconds(summary.pickupDateMs)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(Res.string.abrechnung_pickup_date, dateStr),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                StatChip(
                    label = stringResource(Res.string.abrechnung_orders_count, summary.orderCount),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatChip(
                    label = stringResource(Res.string.abrechnung_customers_count, summary.customerCount),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun AggregatedArticleRow(item: AggregatedItem) {
    val perUnitLabel = productPriceLabel(item.pricePerUnit, item.unit)
    val totalWord = stringResource(Res.string.label_total)
    val rowDescription = "${item.productName}, ${formatQuantity(item.totalQuantity, item.unit)}, " +
        "$totalWord ${item.totalGross.formatPrice()} €, $perUnitLabel"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = rowDescription }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatQuantity(item.totalQuantity, item.unit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${item.totalGross.formatPrice()} €",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${item.pricePerUnit.formatPrice()} €/${item.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ─── View 2: Zeitraum ──────────────────────────────────────────────────────

@Composable
private fun PeriodView(
    periodSummary: AsyncState<PeriodSummary>,
    period: BookingPeriod,
    canGoNext: Boolean,
    onPeriodTypeSelected: (PeriodType) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    export: ExportState,
    onExport: () -> Unit,
    bookingMessage: BookingMessage?,
    onRecordWalkIn: () -> Unit,
    onCancelWalkIn: (Sale) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        PeriodTypeRow(period, onPeriodTypeSelected)
        PeriodNavigator(period, canGoNext, onPreviousPeriod, onNextPeriod)
        OutlinedButton(
            onClick = onRecordWalkIn,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.walkin_button))
        }

        when (periodSummary) {
            AsyncState.Initial, AsyncState.Loading -> LoadingBox()
            is AsyncState.Error -> ErrorBox(periodSummary.message)
            is AsyncState.Success -> {
                val summary = periodSummary.data
                if (summary.isEmpty) {
                    EmptyBox(stringResource(Res.string.abrechnung_no_sales))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                StatChip(pluralStringResource(Res.plurals.abrechnung_sales_count, summary.saleCount, summary.saleCount))
                                if (summary.cancellationCount > 0) {
                                    StatChip(pluralStringResource(Res.plurals.abrechnung_cancellations_count,
                                        summary.cancellationCount, summary.cancellationCount))
                                }
                            }
                        }

                        item { FinancialSummaryCard(summary.financials) }

                        item { ExportRow(export, onExport) }

                        item {
                            Text(
                                text = stringResource(Res.string.bookings_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() }
                            )
                        }
                        bookingMessage?.let { message ->
                            item {
                                Text(
                                    text = stringResource(
                                        when (message) {
                                            BookingMessage.ALREADY_CANCELLED -> Res.string.booking_msg_already_cancelled
                                            BookingMessage.CANCEL_FAILED -> Res.string.booking_msg_cancel_failed
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }
                        }
                        val cancelledIds = summary.sales.mapNotNull { it.reverses }.toSet()
                        items(summary.sales, key = { it.id }) { sale ->
                            BookingRow(sale, isCancelled = sale.id in cancelledIds, onCancelWalkIn = onCancelWalkIn)
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingRow(sale: Sale, isCancelled: Boolean, onCancelWalkIn: (Sale) -> Unit) {
    var confirmCancel by remember { mutableStateOf(false) }
    val what = if (sale.isWalkIn) stringResource(Res.string.booking_walk_in)
    else stringResource(Res.string.booking_order, sale.orderId.take(8))

    ListItem(
        headlineContent = { Text(what) },
        supportingContent = {
            Text(
                OrderDateUtils.formatDisplayDateTime(kotlin.time.Instant.fromEpochMilliseconds(sale.confirmedAt)) +
                    when {
                        sale.isReversal -> " · " + stringResource(Res.string.booking_reversal)
                        isCancelled -> " · " + stringResource(Res.string.booking_cancelled)
                        else -> ""
                    }
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text("${Money.formatCents(sale.grossCents)} €", fontWeight = FontWeight.SemiBold)
                if (sale.isWalkIn && !sale.isReversal && !isCancelled) {
                    TextButton(onClick = { confirmCancel = true }) {
                        Text(stringResource(Res.string.booking_cancel))
                    }
                }
            }
        }
    )

    if (confirmCancel) {
        KitDialog(
            KitDialogSpec(
                id = "booking-cancel",
                title = stringResource(Res.string.booking_cancel_title),
                message = stringResource(Res.string.booking_cancel_text),
                confirm = ActionButtonSpec("cancel-booking", stringResource(Res.string.booking_cancel), ButtonVariant.NegativeSecondary),
                others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.button_cancel), ButtonVariant.Text)),
            ),
            onAction = { action ->
            confirmCancel = false
            if (action.part == "cancel-booking") onCancelWalkIn(sale)
        },
        )
    }
}

@Composable
private fun ExportRow(export: ExportState, onExport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onExport,
            enabled = !export.isExporting,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (export.isExporting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Share, contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.abrechnung_export))
        }
        export.message?.let { message ->
            Text(
                text = stringResource(
                    when (message) {
                        ExportMessage.NOTHING_TO_EXPORT -> Res.string.abrechnung_export_nothing
                        ExportMessage.FAILED -> Res.string.abrechnung_export_failed
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun PeriodTypeRow(period: BookingPeriod, onSelect: (PeriodType) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = period is BookingPeriod.Week,
            onClick = { onSelect(PeriodType.WEEK) },
            label = { Text(stringResource(Res.string.abrechnung_period_week)) }
        )
        FilterChip(
            selected = period is BookingPeriod.Month,
            onClick = { onSelect(PeriodType.MONTH) },
            label = { Text(stringResource(Res.string.abrechnung_period_month)) }
        )
    }
}

@Composable
private fun PeriodNavigator(
    period: BookingPeriod,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(Res.string.abrechnung_previous_period)
            )
        }
        Text(
            text = periodLabel(period),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(Res.string.abrechnung_next_period)
            )
        }
    }
}

/** "KW 39/2026 · 21.09. – 27.09.2026" or "September 2026". */
@Composable
private fun periodLabel(period: BookingPeriod): String = when (period) {
    is BookingPeriod.Week -> {
        val last = period.endExclusive.minus(1, DateTimeUnit.DAY)
        stringResource(
            Res.string.abrechnung_week_label,
            period.week, period.year,
            "${period.start.day.pad2()}.${period.start.month.number.pad2()}.",
            "${last.day.pad2()}.${last.month.number.pad2()}.${last.year}"
        )
    }
    is BookingPeriod.Month -> stringResource(
        Res.string.abrechnung_month_label,
        stringArrayResource(Res.array.month_names)[period.month - 1],
        period.year
    )
}

private fun Int.pad2() = toString().padStart(2, '0')

// ─── Shared components ─────────────────────────────────────────────────────

@Composable
private fun FinancialSummaryCard(financials: OrderFinancials) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(Res.string.abrechnung_financial_summary),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() }
            )

            FinancialRow(
                label = stringResource(Res.string.abrechnung_gross_total),
                value = financials.grossTotal,
                bold = true
            )

            if (financials.vatAmount7 > 0.001) {
                FinancialRow(
                    label = stringResource(Res.string.abrechnung_vat_7),
                    value = financials.vatAmount7,
                    indent = true
                )
            }
            if (financials.vatAmount19 > 0.001) {
                FinancialRow(
                    label = stringResource(Res.string.abrechnung_vat_19),
                    value = financials.vatAmount19,
                    indent = true
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            FinancialRow(
                label = stringResource(Res.string.abrechnung_net_total),
                value = financials.netTotal,
                bold = true
            )

            if (financials.hasAcquireCost) {
                Spacer(Modifier.height(4.dp))
                FinancialRow(
                    label = stringResource(Res.string.abrechnung_acquire_cost),
                    value = financials.acquireCost
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                FinancialRow(
                    label = stringResource(Res.string.abrechnung_gross_profit),
                    value = financials.grossProfit,
                    bold = true,
                    highlight = true
                )
                if (financials.isGrossProfitIncomplete) {
                    Text(
                        text = pluralStringResource(
                            Res.plurals.abrechnung_gross_profit_incomplete,
                            financials.itemsWithoutAcquirePrice,
                            financials.itemsWithoutAcquirePrice
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FinancialRow(
    label: String,
    value: Double,
    bold: Boolean = false,
    indent: Boolean = false,
    highlight: Boolean = false
) {
    val textStyle = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall
    val fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    val color = when {
        highlight && value > 0 -> MaterialTheme.colorScheme.primary
        highlight && value < 0 -> MaterialTheme.colorScheme.error
        indent -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    val valueText = "${value.formatPrice()} €"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 12.dp else 0.dp, bottom = 4.dp)
            .clearAndSetSemantics { contentDescription = "$label: $valueText" },
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = textStyle, fontWeight = fontWeight, color = color, modifier = Modifier.weight(1f))
        Text(
            text = valueText,
            style = textStyle,
            fontWeight = fontWeight,
            color = color,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun StatChip(label: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun LoadingBox() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator()
            Text(stringResource(Res.string.abrechnung_loading), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorBox(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp).semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
private fun EmptyBox(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp).semantics { heading() }
        )
    }
}

private fun formatQuantity(quantity: Double, unit: String): String {
    val formatted = if (unit.lowercase() == "kg") {
        val rounded = (quantity * 1000).toLong() / 1000.0
        val whole = rounded.toLong()
        val frac = ((rounded - whole) * 1000).toLong()
        "$whole,${frac.toString().padStart(3, '0')}"
    } else {
        val isWholeNumber = quantity == kotlin.math.floor(quantity)
        if (isWholeNumber) quantity.toLong().toString()
        else {
            val rounded = (quantity * 100).toLong() / 100.0
            val whole = rounded.toLong()
            val frac = ((rounded - whole) * 100).toLong()
            "$whole,${frac.toString().padStart(2, '0')}"
        }
    }
    return "$formatted $unit"
}
