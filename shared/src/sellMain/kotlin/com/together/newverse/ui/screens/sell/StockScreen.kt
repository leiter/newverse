package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.ActionButton
import newverse.shared.generated.resources.a11y_reason_write_message
import com.together.newverse.ui.kit.PART_DISMISS
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitDialog
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import newverse.shared.generated.resources.cd_message
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.components.StockFilterChipRow
import com.together.newverse.ui.components.StockSortMenu
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.domain.model.ProductPricing
import com.together.newverse.domain.model.RefillNeed
import com.together.newverse.domain.model.OrderShortfall
import com.together.newverse.domain.model.RefillState
import com.together.newverse.domain.model.StockMovementKind
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.together.newverse.ui.state.SearchScope
import com.together.newverse.ui.state.SellAppViewModel

/**
 * The storage screen: what needs refilling, the full standing underneath, and the
 * bookings that change either.
 */
@Composable
fun StockScreen(
    /**
     * The scaffold's instance, passed in and deliberately not defaulted.
     *
     * `koinViewModel()` here would resolve against this back stack entry rather than
     * the host, so the screen would get a SellAppViewModel of its own -- and the top
     * bar would be writing the query into the scaffold's one while this screen read an
     * instance nobody writes to. The search would simply do nothing. See the note on
     * SellAppViewModel's search state; having no default is what stops a caller
     * rediscovering this.
     */
    sellAppViewModel: SellAppViewModel,
    viewModel: StockViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    // The search field is in the top bar now, and the bar writes to SellAppViewModel —
    // the one view model the bar and every screen share. Mirrored into this screen's
    // own view model so the filtering stays in one testable place, exactly as the
    // Sortiment does it.
    //
    // It was an OutlinedTextField inside the LazyColumn, above the standing rows: the
    // seller scrolled down to read the standing and the box that filtered it scrolled
    // off the top.
    // SearchScope.STOCK: the Lager's query is its own. Carrying the Sortiment's over
    // would narrow the standing to whatever the seller last looked up in the catalogue.
    val search by sellAppViewModel.search(SearchScope.STOCK).collectAsState()
    LaunchedEffect(search.query) { viewModel.setQuery(search.query) }

    StockContent(
        state = state,
        onFilterChange = viewModel::setFilter,
        onSortChange = viewModel::setSort,
        onBook = viewModel::startBooking,
        onQuantityChange = viewModel::setQuantity,
        onNoteChange = viewModel::setNote,
        onFillFromScale = viewModel::fillFromScale,
        onConfirm = viewModel::book,
        onDismiss = viewModel::dismissBooking,
        onMessageBuyer = viewModel::startShortfallMessage,
        onMessageChange = viewModel::setShortfallMessage,
        onMessageSend = viewModel::sendShortfallMessage,
        onMessageDismiss = viewModel::dismissShortfallMessage
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StockContent(
    state: StockUiState,
    onFilterChange: (StockFilter) -> Unit,
    onSortChange: (StockSort) -> Unit,
    onBook: (String, StockMovementKind) -> Unit,
    onQuantityChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onFillFromScale: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onMessageBuyer: (String) -> Unit = {},
    onMessageChange: (String) -> Unit = {},
    onMessageSend: () -> Unit = {},
    onMessageDismiss: () -> Unit = {}
) {
    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = stringResource(Res.string.stock_refill_needed),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp).semantics { heading() }
            )
        }

        when {
            // The list first: an oversold article belongs here even when the seller
            // watches nothing, which is exactly when the hint below would hide it.
            state.refillNeeds.isNotEmpty() -> items(state.refillNeeds, key = { "need_${it.articleId}" }) { need ->
                RefillCard(need = need, onBook = onBook)
            }
            state.nothingWatched -> item {
                Text(
                    text = stringResource(Res.string.stock_nothing_watched),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> item {
                Text(
                    text = stringResource(Res.string.stock_all_stocked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Who is waiting for what is missing. Only ever populated from SHORT
        // articles, so it is empty in the ordinary case and costs the screen nothing.
        if (state.shortfalls.isNotEmpty()) {
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    text = stringResource(Res.string.stock_affected_orders),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(Res.string.stock_affected_orders_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(state.shortfalls, key = { "short_${it.orderId}" }) { shortfall ->
                ShortfallCard(shortfall = shortfall, onMessageBuyer = onMessageBuyer)
            }
        }

        // Sticky, and the chips ride with it. They belong to this section -- the
        // refill list above is never filtered -- so pinning them to the top of the
        // screen would claim they filter everything; leaving them in the scroll would
        // repeat the mistake the search field made, out of reach exactly when the
        // seller is deep in the list they narrow. Sticking to the section gives both.
        stickyHeader {
            Column(
                modifier = Modifier.background(MaterialTheme.colorScheme.background)
            ) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.stock_all_articles),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    // Beside the heading rather than in the top bar's overflow. The
                    // bar cannot see this screen's view model -- StockViewModel is
                    // resolved per back stack entry -- so putting the control up there
                    // would mean lifting the Lager's sort into the shared app view
                    // model, which search only does because the *field* has to live in
                    // the bar. Nothing forces that here, and this orders the same
                    // section the chips below narrow.
                    StockSortMenu(selected = state.sort, onSelect = onSortChange)
                }
                StockFilterChipRow(
                    selected = state.filter,
                    counts = state.filterCounts,
                    onSelect = onFilterChange
                )
            }
        }

        if (state.matchingStanding.isEmpty()) {
            item {
                Text(
                    text = stringResource(Res.string.stock_no_articles_in_filter),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
        items(state.matchingStanding, key = { "all_${it.articleId}" }) { need ->
            StandingRow(need = need, onBook = onBook)
        }
    }

    state.editor?.let { editor ->
        BookingDialog(
            editor = editor,
            state = state,
            onQuantityChange = onQuantityChange,
            onNoteChange = onNoteChange,
            onFillFromScale = onFillFromScale,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
    }

    state.messageDraft?.let { draft ->
        ShortfallMessageDialog(
            draft = draft,
            isSending = state.isSendingMessage,
            onTextChange = onMessageChange,
            onSend = onMessageSend,
            onDismiss = onMessageDismiss
        )
    }
}

/**
 * One order the seller cannot fully fill: who, when, and what of it is missing.
 *
 * It does not say who goes without. Three orders for the last 6 kg are all listed,
 * each with the total that is short, because dividing it up is a decision about
 * customers — `doc/guides/stock-driven-availability-design.md` § "Telling a buyer their order is short".
 */
@Composable
private fun ShortfallCard(shortfall: OrderShortfall, onMessageBuyer: (String) -> Unit) {
    KitCard(KitCardSpec("stock-affected-orders", CardTone.Muted, raised = false, padding = CardPadding.None), {}) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = shortfall.buyerName.ifBlank { stringResource(Res.string.stock_affected_orders) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            shortfall.lines.forEach { line ->
                Text(
                    text = "${line.productName}: " +
                        "${ProductPricing.formatQuantity(line.ordered)} ${line.unit} " +
                        stringResource(Res.string.stock_ordered_by) +
                        " · ${stringResource(Res.string.stock_shortfall)}: " +
                        "${ProductPricing.formatQuantity(line.missingInTotal)} ${line.unit}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            ActionButton(
                ActionButtonSpec("stock-message-buyer", stringResource(Res.string.stock_message_buyer), ButtonVariant.Text),
                { onMessageBuyer(shortfall.orderId) },
            )
        }
    }
}

/**
 * The draft, editable, before anything is sent.
 *
 * Nothing leaves the app until the seller presses send: the gap is usually still
 * fixable, and an apology that has to be taken back costs more than the silence
 * would have. Decision D13.
 */
@Composable
private fun ShortfallMessageDialog(
    draft: ShortfallDraft,
    isSending: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "stock-message",
            title = stringResource(Res.string.stock_message_title),
            confirm = ActionButtonSpec(
                "send",
                stringResource(Res.string.stock_message_send),
                ButtonVariant.Text,
                disabledReason = stringResource(Res.string.a11y_reason_write_message),
            ),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.stock_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
        when (action.part) {
            "send" -> onSend()
            "cancel", PART_DISMISS -> onDismiss()
        }
    },
        state = when {
        isSending -> KitState.Loading
        draft.text.isBlank() -> KitState.Disabled
        else -> KitState.Ready
    },
    ) {
        // Scrollable because the keyboard shrinks the dialog window, and a
        // six-line message box leaves nothing to spare.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = draft.buyerName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            InputField(
                InputFieldSpec("stock-message", stringResource(Res.string.cd_message), draft.text, kind = InputKind.Multiline),
                onAction = { if (it is KitAction.TextChange) onTextChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

    }
}

@Composable
private fun RefillCard(need: RefillNeed, onBook: (String, StockMovementKind) -> Unit) {
    val tone = when (need.state) {
        RefillState.SHORT, RefillState.EMPTY -> CardTone.Negative
        else -> CardTone.Muted
    }
    KitCard(KitCardSpec("refill-${need.articleId}", tone, raised = false, padding = CardPadding.None), {}) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = need.productName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    // A mismatch can leave the state saying nothing is wrong while
                    // the article still has to be sorted out, so it names itself.
                    text = if (need.unitMismatch && !need.state.needsAttention) {
                        stringResource(Res.string.stock_unit_changed)
                    } else {
                        stringResource(need.state.labelRes())
                    },
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Text(
                text = if (!need.hasLevel) {
                    stringResource(Res.string.stock_never_counted)
                } else {
                    "${stringResource(Res.string.stock_on_hand)}: " +
                        "${ProductPricing.formatQuantity(need.onHand)} ${need.unit}"
                },
                style = MaterialTheme.typography.bodyMedium
            )

            // What buyers have already bought out of this, and what that leaves to
            // bring. Without it "Bestand: 2 kg" reads as plenty when 12 kg are sold.
            if (need.committed > 0.0) {
                Text(
                    text = "${stringResource(Res.string.stock_ordered)}: " +
                        "${ProductPricing.formatQuantity(need.committed)} ${need.unit}" +
                        if (need.shortfall > 0.0) {
                            " · ${stringResource(Res.string.stock_shortfall)}: " +
                                "${ProductPricing.formatQuantity(need.shortfall)} ${need.unit}"
                        } else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (need.unitMismatch) {
                Text(
                    text = stringResource(Res.string.stock_unit_changed_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            BookingActions(articleId = need.articleId, articleName = need.productName, onBook = onBook)
        }
    }
}

@Composable
private fun StandingRow(need: RefillNeed, onBook: (String, StockMovementKind) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = need.productName, style = MaterialTheme.typography.bodyLarge)
            Text(
                // 0.0 means "empty" only once something is known; without a
                // movement it means nothing at all.
                text = if (!need.hasLevel) {
                    stringResource(Res.string.stock_never_counted)
                } else {
                    "${ProductPricing.formatQuantity(need.onHand)} ${need.unit}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        BookingActions(articleId = need.articleId, articleName = need.productName, onBook = onBook)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookingActions(articleId: String, articleName: String, onBook: (String, StockMovementKind) -> Unit) {
    // Every article has the same three chips, so each says whose it is: "Intake,
    // Erdbeeren", not "Intake" three rows down a list. The chip carries that; its
    // visible label is silent, or VoiceOver would read it again.
    @Composable
    fun Chip(kind: StockMovementKind, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
        val spoken = "$label, $articleName"
        AssistChip(
            onClick = { onBook(articleId, kind) },
            label = { Text(label, modifier = Modifier.clearAndSetSemantics { }) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            modifier = Modifier.semantics { contentDescription = spoken },
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(StockMovementKind.INTAKE, stringResource(Res.string.stock_intake), Icons.Default.Add)
        Chip(StockMovementKind.STOCKTAKE, stringResource(Res.string.stock_stocktake), Icons.Default.Scale)
        Chip(StockMovementKind.LOSS, stringResource(Res.string.stock_loss), Icons.Default.Delete)
    }
}

@Composable
private fun BookingDialog(
    editor: StockEditor,
    state: StockUiState,
    onQuantityChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onFillFromScale: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    KitDialog(
        KitDialogSpec(
            id = "stock-editor",
            title = stringResource(editor.kind.titleRes()),
            confirm = ActionButtonSpec("save", stringResource(Res.string.stock_save), ButtonVariant.Text),
            others = listOf(ActionButtonSpec("cancel", stringResource(Res.string.stock_cancel), ButtonVariant.Text)),
        ),
        onAction = { action ->
        when (action.part) {
            "save" -> onConfirm()
            "cancel", PART_DISMISS -> onDismiss()
        }
    },
        state = if (state.isSaving) KitState.Loading else KitState.Ready,
    ) {
        // Scrollable because the keyboard shrinks the dialog window and this
        // one holds two fields under a heading.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = editor.productName, style = MaterialTheme.typography.titleSmall)

            // No Copy/Paste popup on the amount. The note field below keeps its own:
            // that one is prose, and prose gets pasted.
            NoTextSelectionMenu {
                InputField(
                    InputFieldSpec(
                        id = "stock-quantity",
                        label = stringResource(Res.string.stock_quantity),
                        value = editor.quantityInput,
                        kind = InputKind.Decimal,
                        suffix = editor.unit.ifEmpty { null },
                    ),
                    onAction = { if (it is KitAction.TextChange) onQuantityChange(it.text) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Only offered where a scale could actually be connected.
            if (state.scaleStatus.isPossibleHere) {
                ActionButton(
                    ActionButtonSpec(
                        "from-scale",
                        if (state.canWeigh) stringResource(Res.string.stock_from_scale) else stringResource(Res.string.stock_scale_unavailable),
                        ButtonVariant.Text,
                        IconRef("scale"),
                    ),
                    { onFillFromScale() },
                    state = if (state.canWeigh) KitState.Ready else KitState.Disabled,
                )
            }

            InputField(
                InputFieldSpec("stock-note", stringResource(Res.string.stock_note), editor.note),
                onAction = { if (it is KitAction.TextChange) onNoteChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )

            state.message?.let { message ->
                Text(
                    text = stringResource(message.labelRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

    }
}

private fun RefillState.labelRes() = when (this) {
    RefillState.SHORT -> Res.string.stock_state_short
    RefillState.EMPTY -> Res.string.stock_state_empty
    RefillState.LOW -> Res.string.stock_state_low
    RefillState.UNCOUNTED -> Res.string.stock_state_uncounted
    RefillState.OK, RefillState.UNWATCHED -> Res.string.stock_on_hand
}

private fun StockMovementKind.titleRes() = when (this) {
    StockMovementKind.INTAKE -> Res.string.stock_record_intake
    StockMovementKind.STOCKTAKE -> Res.string.stock_record_stocktake
    StockMovementKind.LOSS -> Res.string.stock_record_loss
    StockMovementKind.SALE -> Res.string.stock_title
}

private fun StockMessage.labelRes() = when (this) {
    StockMessage.LOAD_FAILED -> Res.string.stock_load_failed
    StockMessage.INVALID_QUANTITY -> Res.string.stock_invalid_quantity
    StockMessage.SAVE_FAILED -> Res.string.stock_save_failed
    StockMessage.SCALE_NOT_READY -> Res.string.stock_scale_unavailable
    StockMessage.NO_BUYER_TO_MESSAGE -> Res.string.stock_no_buyer_to_message
    StockMessage.MESSAGE_SENT -> Res.string.stock_message_sent
    StockMessage.MESSAGE_FAILED -> Res.string.stock_message_failed
}
