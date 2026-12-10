package com.together.newverse.ui.screens.sell

import androidx.compose.ui.semantics.clearAndSetSemantics
import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.KitAction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.SellerArticle
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.contact_section_market
import newverse.shared.generated.resources.*
import androidx.compose.material3.HorizontalDivider
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

// The seller's markets: a row per market and the dialog that adds or edits one.

@Composable
internal fun MarketListItem(
    market: Market,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    KitCard(KitCardSpec("market-${market.id}", tone = CardTone.Muted, raised = false, padding = CardPadding.Compact), onAction = {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val marketDescription = "${market.name}, " +
                "${market.dayOfWeek}, ${market.begin} - ${market.end}, " +
                "${market.street} ${market.houseNumber}, ${market.zipCode} ${market.city}"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = marketDescription }
            ) {
                Text(
                    text = market.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${market.dayOfWeek}, ${market.begin} - ${market.end}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${market.street} ${market.houseNumber}, ${market.zipCode} ${market.city}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "${stringResource(Res.string.market_edit)}: ${market.name}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "${stringResource(Res.string.market_delete)}: ${market.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalUuidApi::class)
@Composable
internal fun MarketEditDialog(
    market: Market?,
    onDismiss: () -> Unit,
    onSave: (Market) -> Unit,
    /** Catalogue with purchase prices, for the price preview and below-cost warning. */
    pricingArticles: List<SellerArticle> = emptyList()
) {
    var name by remember { mutableStateOf(market?.name ?: "") }
    var street by remember { mutableStateOf(market?.street ?: "") }
    var houseNumber by remember { mutableStateOf(market?.houseNumber ?: "") }
    var zipCode by remember { mutableStateOf(market?.zipCode ?: "") }
    var city by remember { mutableStateOf(market?.city ?: "") }
    var dayOfWeek by remember { mutableStateOf(market?.dayOfWeek ?: "") }
    var dayIndex by remember { mutableIntStateOf(market?.dayIndex ?: -1) }
    var begin by remember { mutableStateOf(market?.begin ?: "") }
    var end by remember { mutableStateOf(market?.end ?: "") }
    var showDayPicker by remember { mutableStateOf(false) }
    var allowsDelivery by remember { mutableStateOf(market?.allowsDelivery ?: true) }
    var contacts by remember { mutableStateOf(market?.contacts ?: emptyList()) }
    var priceConditions by remember { mutableStateOf(market?.priceConditions ?: emptyList()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val errorFillAll = stringResource(Res.string.market_validation_fill_all)
    val errorTimeOrder = stringResource(Res.string.market_validation_time)

    val days = listOf(
        stringResource(Res.string.day_monday) to 0,
        stringResource(Res.string.day_tuesday) to 1,
        stringResource(Res.string.day_wednesday) to 2,
        stringResource(Res.string.day_thursday) to 3,
        stringResource(Res.string.day_friday) to 4,
        stringResource(Res.string.day_saturday) to 5,
        stringResource(Res.string.day_sunday) to 6
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (market == null) stringResource(Res.string.seller_profile_add_market)
                else stringResource(Res.string.market_edit)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InputField(
                    InputFieldSpec(
                        id = "market-name",
                        label = stringResource(Res.string.market_name),
                        value = name,
                        ime = InputIme.Next,
                    ),
                    onAction = { if (it is KitAction.TextChange) name = it.text },
                )

                InputField(
                    InputFieldSpec(
                        id = "market-street",
                        label = stringResource(Res.string.market_street),
                        value = street,
                        ime = InputIme.Next,
                    ),
                    onAction = { if (it is KitAction.TextChange) street = it.text },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InputField(
                        InputFieldSpec(
                            id = "market-houseNumber",
                            label = stringResource(Res.string.market_house_number),
                            value = houseNumber,
                            ime = InputIme.Next,
                        ),
                        onAction = { if (it is KitAction.TextChange) houseNumber = it.text },
                        modifier = Modifier.weight(1f),
                    )
                    InputField(
                        InputFieldSpec(
                            id = "market-zipCode",
                            label = stringResource(Res.string.market_zip_code),
                            value = zipCode,
                            kind = InputKind.Number,
                            ime = InputIme.Next,
                        ),
                        onAction = { if (it is KitAction.TextChange) zipCode = it.text },
                        modifier = Modifier.weight(1f),
                    )
                }

                InputField(
                    InputFieldSpec(
                        id = "market-city",
                        label = stringResource(Res.string.market_city),
                        value = city,
                        ime = InputIme.Next,
                    ),
                    onAction = { if (it is KitAction.TextChange) city = it.text },
                )

                // Day picker
                OutlinedTextField(
                    value = dayOfWeek,
                    onValueChange = { },
                    label = { Text(stringResource(Res.string.market_day)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDayPicker = true },
                    readOnly = true,
                    enabled = false
                )

                // Day selection chips
                if (showDayPicker) {
                    Column {
                        days.forEach { (day, index) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        dayOfWeek = day
                                        dayIndex = index
                                        showDayPicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = dayIndex == index,
                                    onClick = {
                                        dayOfWeek = day
                                        dayIndex = index
                                        showDayPicker = false
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(day)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InputField(
                        InputFieldSpec(
                            id = "market-begin",
                            label = stringResource(Res.string.market_begin),
                            value = begin,
                            placeholder = "09:00",
                            ime = InputIme.Next,
                        ),
                        onAction = { if (it is KitAction.TextChange) begin = it.text },
                        modifier = Modifier.weight(1f),
                    )
                    InputField(
                        InputFieldSpec(
                            id = "market-end",
                            label = stringResource(Res.string.market_end),
                            value = end,
                            placeholder = "14:00",
                            ime = InputIme.Next,
                        ),
                        onAction = { if (it is KitAction.TextChange) end = it.text },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Whether the round that goes with this market day exists at all. A
                // buyer at a stall with this off can only collect — see
                // `Fulfilment.forMarket`.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.market_allows_delivery),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(
                                if (allowsDelivery) Res.string.market_delivery_allowed
                                else Res.string.market_pickup_only
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = allowsDelivery,
                        onCheckedChange = { allowsDelivery = it }
                    )
                }

                HorizontalDivider()

                ContactListEditor(
                    title = stringResource(Res.string.contact_section_market),
                    contacts = contacts,
                    onContactsChange = { contacts = it }
                )

                HorizontalDivider()

                PriceConditionEditor(
                    conditions = priceConditions,
                    onConditionsChange = { priceConditions = it },
                    articles = pricingArticles
                )

                validationError?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            ActionButton(
                ActionButtonSpec("save-market", stringResource(Res.string.market_save), ButtonVariant.Text),
                onAction = {
                    // Validation
                    when {
                        name.isBlank() || street.isBlank() || houseNumber.isBlank() ||
                        zipCode.isBlank() || city.isBlank() || dayOfWeek.isBlank() ||
                        begin.isBlank() || end.isBlank() -> {
                            validationError = errorFillAll
                        }
                        begin >= end -> {
                            validationError = errorTimeOrder
                        }
                        else -> {
                            val newMarket = Market(
                                id = market?.id ?: Uuid.random().toString(),
                                name = name.trim(),
                                street = street.trim(),
                                houseNumber = houseNumber.trim(),
                                city = city.trim(),
                                zipCode = zipCode.trim(),
                                dayOfWeek = dayOfWeek,
                                begin = begin.trim(),
                                end = end.trim(),
                                dayIndex = dayIndex,
                                contacts = contacts.normalizedForSave(),
                                priceConditions = priceConditions.normalizedForSave(),
                                // Bumped whenever the conditions actually differ, so
                                // an order can be told apart from what the same
                                // basket would cost under today's prices.
                                pricingRevision = (market?.pricingRevision ?: 0L).let { current ->
                                    if (priceConditions.normalizedForSave() == market?.priceConditions) current
                                    else current + 1
                                },
                                active = market?.active ?: true,
                                allowsDelivery = allowsDelivery
                            )
                            onSave(newMarket)
                            onDismiss()
                        }
                    }
                }
            )
        },
        dismissButton = {
            ActionButton(ActionButtonSpec("cancel-market", stringResource(Res.string.button_cancel), ButtonVariant.Text), { onDismiss() })
        }
    )
}
