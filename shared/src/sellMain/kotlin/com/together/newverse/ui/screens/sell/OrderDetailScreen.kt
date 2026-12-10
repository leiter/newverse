package com.together.newverse.ui.screens.sell

import androidx.compose.ui.semantics.clearAndSetSemantics
import newverse.shared.generated.resources.order_date_at
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.ContactChannel
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderStatus
import com.together.newverse.util.formatPrice
import com.together.newverse.util.formatString
import org.jetbrains.compose.resources.StringResource
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.ui.graphics.Color
import com.together.newverse.ui.state.core.AsyncState
import kotlinx.coroutines.launch

/**
 * Order detail screen for sellers to view and manage individual orders
 * Note: Does not have its own Scaffold - relies on AppScaffold for top bar
 */
@Composable
fun OrderDetailScreen(
    orderId: String,
    onNavigateBack: () -> Unit,
    viewModel: OrdersViewModel = koinViewModel(),
    pickupViewModel: PickupViewModel = koinViewModel()
) {
    val ordersState by viewModel.ordersState.collectAsState()
    val pickupState by pickupViewModel.state.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Find the order from the current state
    val order = when (val state = ordersState) {
        is AsyncState.Success -> state.data.find { it.id == orderId }
        else -> null
    }

    // Re-evaluate the pickup whenever the order changes (status, lines)
    LaunchedEffect(order) {
        order?.let(pickupViewModel::load)
    }

    val pickupMessage = pickupState.message?.let { stringResource(it.labelRes()) }
    LaunchedEffect(pickupMessage) {
        if (pickupMessage != null) {
            snackbarHostState.showSnackbar(pickupMessage, duration = SnackbarDuration.Long)
            pickupViewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (order != null) {
                FloatingActionButton(
                    onClick = { showDeleteDialog = true },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(Res.string.delete_order)
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (order == null) {
            // Order not found
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.order_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Button(onClick = onNavigateBack) {
                        Text(stringResource(Res.string.back))
                    }
                }
            }
        } else {
            // Show order details
            OrderDetailContent(order = order) {
                PickupSection(
                    state = pickupState,
                    onStartConfirm = pickupViewModel::startConfirm,
                    onQuantityChange = pickupViewModel::setQuantity,
                    onMissing = pickupViewModel::setMissing,
                    onBook = pickupViewModel::confirm,
                    onDismissEditor = pickupViewModel::dismissEditor,
                    onMarkNotPickedUp = pickupViewModel::markNotPickedUp,
                    onUndoNotPickedUp = pickupViewModel::undoNotPickedUp,
                    onCancelBooking = pickupViewModel::cancelBooking
                )
            }
        }

        // Delete confirmation dialog
        if (showDeleteDialog && order != null) {
            DeleteOrderConfirmationDialog(
                order = order,
                isDeleting = isDeleting,
                onConfirm = {
                    isDeleting = true
                    viewModel.hideOrder(
                        order = order,
                        onSuccess = {
                            isDeleting = false
                            onNavigateBack()
                        },
                        onError = { error ->
                            isDeleting = false
                            showDeleteDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = error,
                                    duration = SnackbarDuration.Long
                                )
                            }
                        }
                    )
                },
                onDismiss = {
                    showDeleteDialog = false
                }
            )
        }
        }
    }
}

@Composable
private fun OrderDetailContent(order: Order, pickupSection: @Composable () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Pickup: confirm and book, mark not picked up, or cancel a booking
        item { pickupSection() }

        // Customer information section
        item {
            OrderDetailSection(title = stringResource(Res.string.customer_information)) {
                OrderDetailRow(
                    label = stringResource(Res.string.label_name),
                    value = order.buyerProfile.displayName
                )
                if (order.buyerProfile.emailAddress.isNotEmpty()) {
                    OrderDetailRow(
                        label = stringResource(Res.string.label_email),
                        value = order.buyerProfile.emailAddress
                    )
                }
                // The number the buyer gave *for this order*. The row used to read
                // `buyerProfile.telephoneNumber`, which no order ever carried — the
                // profile collected a number and `orderToMap` never wrote it, so this
                // row could not fill. The fallback is kept for orders written by some
                // other path that does carry the profile.
                val phone = order.statedPickupPhone
                    ?: order.buyerProfile.telephoneNumber.takeIf { it.isNotEmpty() }
                if (phone != null) {
                    OrderDetailPhoneRow(phone = phone)
                }
            }
        }

        // Where this order goes. First after the customer, and ahead of the items,
        // because it changes what the seller physically does with the order — a
        // delivery that reads as a pickup is a box nobody takes anywhere.
        item {
            OrderDetailSection(title = stringResource(Res.string.fulfilment_section)) {
                OrderDetailRow(
                    label = stringResource(Res.string.fulfilment_label),
                    value = stringResource(
                        if (order.isDelivery) Res.string.fulfilment_delivery
                        else Res.string.fulfilment_pickup
                    )
                )
                // When the buyer said they would come. Only on a pickup, and only
                // when they named one: the field is optional at checkout, and an
                // empty row would read as data the app failed to collect rather than
                // a buyer who did not commit to an hour.
                // Who is actually turning up. Named only when it is not the buyer:
                // the section above is already titled with their name, and repeating
                // it would make the ordinary case look like an exception.
                order.statedPickupName?.let { name ->
                    OrderDetailRow(
                        label = stringResource(
                            if (order.isDelivery) Res.string.pickup_contact_delivery_who
                            else Res.string.pickup_contact_pickup_who
                        ),
                        value = name
                    )
                }
                order.statedPickupTime?.let { time ->
                    OrderDetailRow(
                        label = stringResource(
                            if (order.isDelivery) Res.string.label_delivery_time
                            else Res.string.label_pickup_time
                        ),
                        value = formatString(stringResource(Res.string.pickup_time_format), time)
                    )
                }
                if (order.isDelivery) {
                    val address = order.deliveryAddress
                    if (address.isComplete) {
                        OrderDetailRow(
                            label = stringResource(Res.string.fulfilment_address),
                            value = address.oneLine()
                        )
                        if (address.note.isNotBlank()) {
                            OrderDetailRow(
                                label = stringResource(Res.string.fulfilment_note),
                                value = address.note
                            )
                        }
                    } else {
                        // Should be impossible — the checkout gate refuses it — but an
                        // order written before fulfilment existed has neither flag nor
                        // address, and a blank row would read as "no address needed".
                        Text(
                            text = stringResource(Res.string.fulfilment_address_missing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Order information section
        item {
            OrderDetailSection(title = stringResource(Res.string.order_information)) {
                OrderDetailRow(
                    label = stringResource(Res.string.order_id),
                    value = order.id.take(8)
                )
                OrderDetailRow(
                    label = stringResource(Res.string.pickup_date),
                    value = order.pickupDateAndTime().let { (date, time) -> stringResource(Res.string.order_date_at, date, time) }
                )
                OrderDetailRow(
                    label = stringResource(Res.string.order_status),
                    value = stringResource(order.status.labelRes())
                )
                if (order.message.isNotEmpty()) {
                    OrderDetailRow(
                        label = stringResource(Res.string.customer_message),
                        value = order.message
                    )
                }
            }
        }

        // Ordered products section
        item {
            Text(
                text = stringResource(Res.string.ordered_products),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
        }

        items(order.articles) { product ->
            OrderedProductDetailCard(product = product)
        }

        // Total section
        item {
            OrderTotalCard(order = order)
        }
    }
}

private fun PickupMessage.labelRes(): StringResource = when (this) {
    PickupMessage.INVALID_QUANTITY -> Res.string.pickup_msg_invalid_quantity
    PickupMessage.NOTHING_HANDED_OVER -> Res.string.pickup_msg_nothing
    PickupMessage.ALREADY_BOOKED -> Res.string.pickup_msg_already_booked
    PickupMessage.SAVE_FAILED -> Res.string.pickup_msg_save_failed
    PickupMessage.STATUS_UPDATE_FAILED -> Res.string.pickup_msg_status_failed
}

@Composable
private fun OrderDetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            content()
        }
    }
}

@Composable
private fun OrderDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "$label: $value" },
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * The buyer's number, as something to ring rather than something to read.
 *
 * The seller holding this screen is standing at a van or a stall with a box nobody has
 * come for. Copying eleven digits across to the dialler by hand is the whole distance
 * between "I could call them" and not calling them, so the row dials.
 *
 * The scheme comes from [ContactChannel.PHONE], never from the stored string, and the
 * number goes through the same `normalize` the seller's own contact rows use — digits
 * and a leading `+`. The buyer typed this into a deliberately forgiving field (spaces,
 * brackets and slashes are all accepted, because that is how people write their
 * numbers), and `tel:030 / 12 34` is not a URI.
 *
 * Falls back to plain text when nothing dialable is left, rather than offering a tap
 * that opens an empty dialler.
 */
@Composable
private fun OrderDetailPhoneRow(phone: String) {
    val uriHandler = LocalUriHandler.current
    val label = stringResource(Res.string.label_phone)
    val callLabel = stringResource(Res.string.action_call)
    val dialable = ContactChannel.PHONE.normalize(phone).takeIf { it.isNotEmpty() }

    if (dialable == null) {
        OrderDetailRow(label = label, value = phone)
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = callLabel) {
                uriHandler.openUri(ContactChannel.PHONE.scheme + dialable)
            }
            // One stop that says what it is and what tapping does, instead of a
            // label, a number and an icon read as three.
            .clearAndSetSemantics {
                contentDescription = "$label: $phone"
                onClick(label = callLabel, action = null)
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                // The number as the buyer wrote it, not as it was normalised: their
                // spacing is how they read it out, and the seller is comparing this
                // against a person, not a URI.
                text = phone,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Default.Phone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Card displaying individual ordered product with prices
 */
@Composable
private fun OrderedProductDetailCard(product: com.together.newverse.domain.model.OrderedProduct) {
    // One node: "Tomaten, 3 kg, Gesamt 7,50 €, 2,50 € pro kg" instead of four
    // stops with "€ slash kg" read literally.
    val perUnitLabel = formatString(
        stringResource(Res.string.a11y_price_per),
        "${product.getFormattedPricePerUnit()} €",
        product.unit
    )
    val totalWord = stringResource(Res.string.label_total)
    val cardDescription =
        "${product.productName}, ${product.getFormattedAmount()}, " +
            "$totalWord ${product.getFormattedTotalPrice()} €, $perUnitLabel"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = cardDescription }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = product.getFormattedAmount(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(start = 16.dp)
            ) {
                // Total price for this product
                Text(
                    text = "${product.getFormattedTotalPrice()}€",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                // Price per unit
                Text(
                    text = "${product.getFormattedPricePerUnit()}€/${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Card displaying the total order amount
 */
@Composable
private fun OrderTotalCard(order: Order) {
    val totalAmount = order.articles.sumOf { it.getTotalPrice() }
    val totalLabel = stringResource(Res.string.total_amount)
    val totalValue = "${totalAmount.formatPrice()}€"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "$totalLabel: $totalValue"
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.total_amount),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${totalAmount.formatPrice()}€",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DeleteOrderConfirmationDialog(
    order: Order,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                stringResource(Res.string.delete_order_title),
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Text(
                stringResource(
                    Res.string.delete_order_confirmation,
                    order.buyerProfile.displayName
                )
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onError,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(Res.string.delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text(stringResource(Res.string.button_cancel))
            }
        }
    )
}

/** Localized label for an [OrderStatus] (the raw enum name was shown before). */
private fun OrderStatus.labelRes(): StringResource = when (this) {
    OrderStatus.DRAFT -> Res.string.order_status_draft
    OrderStatus.PLACED -> Res.string.order_status_placed
    OrderStatus.LOCKED -> Res.string.order_status_locked
    OrderStatus.COMPLETED -> Res.string.order_status_completed
    OrderStatus.CANCELLED -> Res.string.order_status_cancelled
    OrderStatus.NOT_PICKED_UP -> Res.string.order_status_not_picked_up
}
