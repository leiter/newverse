package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.a11y.fieldLabel
import com.together.newverse.ui.a11y.fieldName
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.ui.components.labelRes
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import newverse.shared.generated.resources.product_badge_label
import newverse.shared.generated.resources.product_badge_none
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.together.newverse.domain.model.ProductUnit
import com.together.newverse.ui.components.NoTextSelectionMenu
import com.together.newverse.ui.adaptive.constrainedContentWidth
import com.together.newverse.domain.model.TaxRate
import com.together.newverse.ui.state.SellAction
import com.together.newverse.ui.state.SellUiAction
import com.together.newverse.util.ImagePickerResult
import com.together.newverse.util.LocalImagePicker
import com.together.newverse.util.formatString
import kotlinx.coroutines.launch
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateProductScreen(
    articleId: String? = null,
    onNavigateBack: () -> Unit,
    onAction: (SellAction) -> Unit = {},
    viewModel: CreateProductViewModel = koinViewModel()
) {
    // Load article for editing if articleId is provided
    LaunchedEffect(articleId) {
        if (articleId != null) {
            viewModel.loadArticle(articleId)
        }
    }

    // Get ImagePicker from CompositionLocal
    val imagePicker = LocalImagePicker.current
        ?: error("ImagePicker not provided. Make sure to wrap app with CompositionLocalProvider(LocalImagePicker provides imagePicker)")

    // Collect FormState - single source of truth for form data
    val formState by viewModel.formState.collectAsState()
    val uploadProgress by viewModel.uploadProgress.collectAsState()
    val saveSuccess by viewModel.saveSuccess.collectAsState()
    val removal by viewModel.removal.collectAsState()

    var showRemoveDialog by remember { mutableStateOf(false) }

    // Extract form data for easier access
    val formData = formState.data
    val productName = formData.productName
    val productId = formData.productId
    val searchTerms = formData.searchTerms
    val price = formData.price
    val acquirePrice = formData.acquirePrice
    val markupPercent = formData.markupPercent
    val reorderLevel = formData.reorderLevel
    val taxRate = formData.taxRate
    val badge = formData.badge
    val unit = formData.unit
    val category = formData.category
    val weightPerPiece = formData.weightPerPiece
    val detailInfo = formData.detailInfo
    val available = formData.available
    val stockGated = formData.stockGated
    val imageData = formData.imageData

    // Form state properties
    val isSubmitting = formState.isSubmitting
    val hasErrors = formState.hasErrors

    val scope = rememberCoroutineScope()

    // Helper function to show snackbar via app-level dispatch
    fun showSnackbar(message: String) {
        onAction(SellUiAction.ShowSnackbar(message))
    }

    val successMessage = stringResource(Res.string.create_product_success)
    val imageErrorFormat = stringResource(Res.string.create_product_error)

    // Resolve validation errors to localized strings
    val validationMessages = mapOf(
        ValidationError.ProductNameRequired.fieldName to stringResource(Res.string.validation_product_name_required),
        ValidationError.SearchTermsRequired.fieldName to stringResource(Res.string.validation_search_terms_required),
        ValidationError.PriceRequired.fieldName to stringResource(Res.string.validation_price_required),
        ValidationError.UnitRequired.fieldName to stringResource(Res.string.validation_unit_required),
        ValidationError.CategoryRequired.fieldName to stringResource(Res.string.validation_category_required),
        ValidationError.ImageRequired.fieldName to stringResource(Res.string.validation_image_required),
        ValidationError.WeightRequired.fieldName to stringResource(Res.string.validation_weight_required)
    )

    // Number fields accept "0,80" as well as "0.80"
    // Shown under the field it belongs to; null while the field is fine
    fun fieldError(error: ValidationError): String? =
        formState.fieldErrors[error.fieldName]?.let { validationMessages[error.fieldName] ?: it }

    // Handle success
    LaunchedEffect(saveSuccess) {
        if (saveSuccess) {
            showSnackbar(successMessage)
            viewModel.resetState()
            onNavigateBack()
        }
    }

    // Deleted or withdrawn: same exit as a save, different word for it.
    val deletedMessage = stringResource(Res.string.create_product_deleted)
    val hiddenMessage = stringResource(Res.string.create_product_hidden)
    LaunchedEffect(removal) {
        when (removal) {
            RemovalOutcome.DELETED -> showSnackbar(deletedMessage)
            RemovalOutcome.HIDDEN -> showSnackbar(hiddenMessage)
            null -> return@LaunchedEffect
        }
        viewModel.resetState()
        onNavigateBack()
    }

    // Handle validation errors
    LaunchedEffect(formState.fieldErrors) {
        if (formState.fieldErrors.isNotEmpty() && formState.hasAttemptedSubmit) {
            val firstError = formState.fieldErrors.entries.firstOrNull()
            if (firstError != null) {
                val message = validationMessages[firstError.key] ?: firstError.value
                showSnackbar(message)
            }
        }
    }

    // Handle submit error
    LaunchedEffect(formState.submitError) {
        formState.submitError?.let { error ->
            showSnackbar(error)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .constrainedContentWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Image Section
        ImageSection(
            imageData = imageData,
            imageUrl = formData.imageUrl,
            onPickImage = {
                scope.launch {
                    when (val result = imagePicker.pickImage()) {
                        is ImagePickerResult.Success -> {
                            viewModel.onImageSelected(result.imageData)
                        }
                        is ImagePickerResult.Error -> {
                            showSnackbar(formatString(imageErrorFormat, result.message))
                        }
                        ImagePickerResult.Cancelled -> {}
                    }
                }
            },
            onTakePhoto = {
                scope.launch {
                    when (val result = imagePicker.takePhoto()) {
                        is ImagePickerResult.Success -> {
                            viewModel.onImageSelected(result.imageData)
                        }
                        is ImagePickerResult.Error -> {
                            showSnackbar(formatString(imageErrorFormat, result.message))
                        }
                        ImagePickerResult.Cancelled -> {}
                    }
                }
            }
        )

            // Product Name (required)
            InputField(
                InputFieldSpec(
                    id = "name",
                    label = stringResource(Res.string.create_product_name_required),
                    value = productName,
                    error = fieldError(ValidationError.ProductNameRequired),
                ),
                onAction = { if (it is KitAction.TextChange) viewModel.onProductNameChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Search Terms (required)
            InputField(
                InputFieldSpec(
                    id = "search-terms",
                    label = stringResource(Res.string.create_product_search_terms),
                    value = searchTerms,
                    error = fieldError(ValidationError.SearchTermsRequired),
                    supporting = stringResource(Res.string.create_product_search_terms_hint),
                ),
                onAction = { if (it is KitAction.TextChange) viewModel.onSearchTermsChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Product ID (optional)
            InputField(
                InputFieldSpec(
                    id = "article-number",
                    label = stringResource(Res.string.create_product_article_number),
                    value = productId,
                ),
                onAction = { if (it is KitAction.TextChange) viewModel.onProductIdChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Price and Unit (required)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Prices, factors and weights are typed, so the Copy/Paste popup
                // only ever covers the field it springs from. The article number
                // and the free-text fields keep theirs -- those do get pasted, out
                // of a supplier's list.
                NoTextSelectionMenu {
                    InputField(
                        InputFieldSpec(
                            id = "price",
                            label = stringResource(Res.string.create_product_price_required),
                            value = price,
                            kind = InputKind.Decimal,
                            suffix = stringResource(Res.string.create_product_price_prefix),
                            error = fieldError(ValidationError.PriceRequired),
                        ),
                        onAction = { if (it is KitAction.TextChange) viewModel.onPriceChange(it.text) },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Unit Selector
                UnitSelector(
                    selectedUnit = unit,
                    onUnitSelected = viewModel::onUnitChange,
                    units = viewModel.availableUnits,
                    modifier = Modifier.weight(1f)
                )
            }

            // Acquire Price (optional)
            // No Copy/Paste popup on a number field.
            NoTextSelectionMenu {
                InputField(
                    InputFieldSpec(
                        id = "acquire-price",
                        label = stringResource(Res.string.create_product_acquire_price),
                        value = acquirePrice,
                        kind = InputKind.Decimal,
                        suffix = stringResource(Res.string.create_product_price_prefix),
                    ),
                    onAction = { if (it is KitAction.TextChange) viewModel.onAcquirePriceChange(it.text) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Markup Factor + Tax Rate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // No Copy/Paste popup on a number field.
                NoTextSelectionMenu {
                    InputField(
                        InputFieldSpec(
                            id = "markup",
                            label = stringResource(Res.string.create_product_markup_factor),
                            value = markupPercent,
                            kind = InputKind.Decimal,
                            suffix = "%",
                        ),
                        onAction = { if (it is KitAction.TextChange) viewModel.onMarkupChange(it.text) },
                        modifier = Modifier.weight(1f),
                    )
                }

                TaxRateSelector(
                    selectedTaxRate = taxRate,
                    onTaxRateSelected = viewModel::onTaxRateChange,
                    taxRates = viewModel.availableTaxRates,
                    modifier = Modifier.weight(1f)
                )
            }

            BadgeSelector(selected = badge, onSelect = viewModel::onBadgeChange)

            // Refill threshold (optional): empty means this article is not watched
            // No Copy/Paste popup on a number field.
            NoTextSelectionMenu {
                InputField(
                    InputFieldSpec(
                        id = "reorder-level",
                        label = stringResource(Res.string.create_product_reorder_level),
                        value = reorderLevel,
                        kind = InputKind.Decimal,
                        suffix = unit.ifEmpty { null },
                        supporting = stringResource(Res.string.create_product_reorder_level_hint),
                    ),
                    onAction = { if (it is KitAction.TextChange) viewModel.onReorderLevelChange(it.text) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Weight per piece (required for countable units)
            val unitEnum = ProductUnit.fromDisplayName(unit)
            if (unitEnum?.isCountable == true) {
                // No Copy/Paste popup on a number field.
                NoTextSelectionMenu {
                    InputField(
                        InputFieldSpec(
                            id = "weight-per-piece",
                            label = stringResource(Res.string.create_product_weight_required),
                            value = weightPerPiece,
                            kind = InputKind.Decimal,
                            error = fieldError(ValidationError.WeightRequired),
                        ),
                        onAction = { if (it is KitAction.TextChange) viewModel.onWeightPerPieceChange(it.text) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Category Selector (required)
            CategorySelector(
                selectedCategory = category,
                onCategorySelected = viewModel::onCategoryChange,
                categories = viewModel.availableCategories,
                modifier = Modifier.fillMaxWidth()
            )

            // Detail Info (optional)
            InputField(
                InputFieldSpec(
                    id = "detail-info",
                    label = stringResource(Res.string.create_product_additional_info),
                    value = detailInfo,
                    kind = InputKind.Multiline,
                    supporting = stringResource(Res.string.create_product_additional_info_hint),
                ),
                onAction = { if (it is KitAction.TextChange) viewModel.onDetailInfoChange(it.text) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Availability Switch — the whole row is one switch so a screen
            // reader hears the label together with the on/off state.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = available,
                        role = Role.Switch,
                        onValueChange = viewModel::onAvailableChange
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(Res.string.create_product_available))
                Switch(
                    checked = available,
                    onCheckedChange = null,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }

            // Let the stock ledger close this article when it runs out. Off by
            // default: weighed goods where the seller brings what they bring should
            // not be gated at all. `StockAvailability.kt`
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = stockGated,
                        role = Role.Switch,
                        onValueChange = viewModel::onStockGatedChange
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(Res.string.create_product_stock_gated))
                Switch(
                    checked = stockGated,
                    onCheckedChange = null,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }
            if (stockGated) {
                Text(
                    text = stringResource(Res.string.create_product_stock_gated_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Upload Progress
            if (isSubmitting && uploadProgress > 0f) {
                LinearProgressIndicator(
                    progress = { uploadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(Res.string.create_product_uploading, (uploadProgress * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Action Buttons
            Button(
                onClick = { viewModel.saveProduct() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (articleId != null) stringResource(Res.string.button_update)
                    else stringResource(Res.string.button_save)
                )
            }

            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                Text(stringResource(Res.string.button_cancel))
            }

            // Only in edit mode -- a product being created has nothing to delete.
            //
            // Last, lowest weight, and held off from Cancel by a gap: it sits one
            // thumb away from the two buttons the seller presses on every visit, and
            // the whole point of a destructive action is that reaching it should be a
            // decision rather than a slip. The dialog behind it names the article.
            if (articleId != null) {
                Spacer(modifier = Modifier.height(24.dp))
                TextButton(
                    onClick = { showRemoveDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.create_product_delete))
                }
            }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Deleting is irreversible and takes the purchase price, the markup and the
    // sourcing with it, so the dialog offers the calmer version of the same wish
    // beside it: withdrawing the article from the shop, which the seller can undo by
    // switching it back on. The article is named rather than counted -- a seller can
    // see from "Topaz Apfel wirklich löschen?" that they are on the row they meant,
    // which a bare "1 Produkt" cannot tell them.
    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            title = {
                Text(
                    stringResource(Res.string.create_product_delete_title),
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Text(
                    stringResource(
                        Res.string.create_product_delete_confirm,
                        productName.ifBlank { stringResource(Res.string.create_product_this_product) }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveDialog = false
                        viewModel.deleteArticle()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(Res.string.button_delete))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showRemoveDialog = false }) {
                        Text(stringResource(Res.string.button_cancel))
                    }
                    TextButton(
                        onClick = {
                            showRemoveDialog = false
                            viewModel.hideArticle()
                        }
                    ) {
                        Text(stringResource(Res.string.create_product_hide_instead))
                    }
                }
            }
        )
    }
}

@Composable
private fun ImageSection(
    imageData: ByteArray?,
    imageUrl: String = "",
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit
) {
    val hasImage = imageData != null || imageUrl.isNotBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (hasImage) {
                // Display new image data or existing image URL
                AsyncImage(
                    model = imageData ?: imageUrl,
                    contentDescription = stringResource(Res.string.create_product_image),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Overlay buttons to change image
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onPickImage) {
                        Icon(Icons.Default.Edit, stringResource(Res.string.create_product_change_photo))
                    }
                    IconButton(onClick = onTakePhoto) {
                        Icon(Icons.Default.AddCircle, stringResource(Res.string.create_product_new_photo))
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(Res.string.create_product_add_photo),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onPickImage) {
                            Icon(Icons.Default.Edit, stringResource(Res.string.create_product_pick_photo))
                        }
                        IconButton(onClick = onTakePhoto) {
                            Icon(Icons.Default.AddCircle, stringResource(Res.string.create_product_take_photo))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaxRateSelector(
    selectedTaxRate: TaxRate,
    onTaxRateSelected: (TaxRate) -> Unit,
    taxRates: List<TaxRate>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedTaxRate.displayName,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.create_product_tax_rate), modifier = Modifier.fieldLabel()) },
            trailingIcon = {
                // Decorative — the read-only field already exposes label, value and the expand action.
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
                .fieldName(stringResource(Res.string.create_product_tax_rate))
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            taxRates.forEach { rate ->
                DropdownMenuItem(
                    text = { Text(rate.displayName) },
                    onClick = {
                        onTaxRateSelected(rate)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySelector(
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    categories: List<String>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedCategory,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.create_product_category_required), modifier = Modifier.fieldLabel()) },
            trailingIcon = {
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
                .fieldName(stringResource(Res.string.create_product_category_required))
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        onCategorySelected(cat)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitSelector(
    selectedUnit: String,
    onUnitSelected: (String) -> Unit,
    units: List<String>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedUnit,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.create_product_unit_required), modifier = Modifier.fieldLabel()) },
            trailingIcon = {
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
                .fieldName(stringResource(Res.string.create_product_unit_required))
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            units.forEach { u ->
                DropdownMenuItem(
                    text = { Text(u) },
                    onClick = {
                        onUnitSelected(u)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** The article's label for buyers: none, or one of the closed [BadgeKey]s. */
@Composable
private fun BadgeSelector(selected: BadgeKey?, onSelect: (BadgeKey?) -> Unit) {
    Column {
        Text(stringResource(Res.string.product_badge_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(Res.string.product_badge_none)) },
            )
            BadgeKey.entries.forEach { key ->
                FilterChip(
                    selected = selected == key,
                    onClick = { onSelect(key) },
                    label = { Text(stringResource(key.labelRes())) },
                )
            }
        }
    }
}
