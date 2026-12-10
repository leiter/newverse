package com.together.newverse.ui.screens.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.config.ProductCatalogConfig
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.ProductPricing
import com.together.newverse.domain.model.ProductUnit
import com.together.newverse.domain.model.SellerArticle
import com.together.newverse.domain.model.SellerArticleData
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.domain.model.TaxRate
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.SellerArticleRepository
import com.together.newverse.domain.repository.StorageRepository
import com.together.newverse.ui.state.core.FormState
import com.together.newverse.ui.state.core.clearFieldError
import com.together.newverse.ui.state.core.formStateOf
import com.together.newverse.ui.state.core.rejectSubmit
import com.together.newverse.ui.state.core.submitFailure
import com.together.newverse.ui.state.core.submitSuccess
import com.together.newverse.util.Log
import com.together.newverse.ui.state.core.submitting
import com.together.newverse.ui.state.core.updateField
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "CreateProductVM"

/**
 * Data class representing the product creation form fields.
 */
data class ProductFormData(
    val productName: String = "",
    val productId: String = "",
    val searchTerms: String = "",
    val price: String = "",
    val acquirePrice: String = "",
    val markupPercent: String = "",       // Aufschlag in %, stored as a factor
    val reorderLevel: String = "",        // Nachfüllen unter dieser Menge; leer = nicht überwacht
    val taxRate: TaxRate = TaxRate.REDUCED,
    /** The label buyers see; new articles start as regional, as every article was before. */
    val badge: BadgeKey? = BadgeKey.REGIONAL,
    val unit: String = "",
    val category: String = "",
    val weightPerPiece: String = "",
    val detailInfo: String = "",
    val available: Boolean = true,
    /** Let running out close this article to buyers; see `StockAvailability.kt`. */
    val stockGated: Boolean = false,
    val imageData: ByteArray? = null,
    val imageUrl: String = ""
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        other as ProductFormData
        return productName == other.productName &&
                productId == other.productId &&
                searchTerms == other.searchTerms &&
                price == other.price &&
                acquirePrice == other.acquirePrice &&
                markupPercent == other.markupPercent &&
                reorderLevel == other.reorderLevel &&
                taxRate == other.taxRate &&
                badge == other.badge &&
                unit == other.unit &&
                category == other.category &&
                weightPerPiece == other.weightPerPiece &&
                detailInfo == other.detailInfo &&
                available == other.available &&
                stockGated == other.stockGated &&
                imageData.contentEquals(other.imageData) &&
                imageUrl == other.imageUrl
    }

    override fun hashCode(): Int {
        var result = productName.hashCode()
        result = 31 * result + productId.hashCode()
        result = 31 * result + searchTerms.hashCode()
        result = 31 * result + price.hashCode()
        result = 31 * result + acquirePrice.hashCode()
        result = 31 * result + markupPercent.hashCode()
        result = 31 * result + reorderLevel.hashCode()
        result = 31 * result + taxRate.hashCode()
        result = 31 * result + (badge?.hashCode() ?: 0)
        result = 31 * result + unit.hashCode()
        result = 31 * result + category.hashCode()
        result = 31 * result + weightPerPiece.hashCode()
        result = 31 * result + detailInfo.hashCode()
        result = 31 * result + available.hashCode()
        result = 31 * result + stockGated.hashCode()
        result = 31 * result + (imageData?.contentHashCode() ?: 0)
        result = 31 * result + imageUrl.hashCode()
        return result
    }
}

/**
 * ViewModel for Create Product screen
 * Handles product creation with image upload using FormState pattern.
 */
class CreateProductViewModel(
    private val sellerArticleRepository: SellerArticleRepository,
    private val authRepository: AuthRepository,
    private val storageRepository: StorageRepository,
    private val catalogConfig: ProductCatalogConfig
) : ViewModel() {

    // Form state using FormState pattern
    private val _formState = MutableStateFlow(
        formStateOf(
            ProductFormData(
                unit = catalogConfig.defaultUnit,
                category = catalogConfig.defaultCategory
            )
        )
    )
    val formState: StateFlow<FormState<ProductFormData>> = _formState.asStateFlow()

    // Upload progress (separate from form state as it's transient UI state)
    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress.asStateFlow()

    // Success state for navigation
    private val _saveSuccess = MutableStateFlow(false)
    val saveSuccess: StateFlow<Boolean> = _saveSuccess.asStateFlow()

    // How the article left this screen, for the message the seller gets afterwards.
    // Separate from [saveSuccess] because "gespeichert" is the wrong word for both of
    // them, and because the screen navigates back either way.
    private val _removal = MutableStateFlow<RemovalOutcome?>(null)
    val removal: StateFlow<RemovalOutcome?> = _removal.asStateFlow()

    // Edit mode: holds the existing article's Firebase ID
    private var editingArticleId: String? = null
    val isEditMode: Boolean get() = editingArticleId != null

    // Seller-only half as loaded for editing; null if the article has none yet
    private var loadedSellerData: SellerArticleData? = null

    /**
     * The public flag as stored, kept so a gated article's derived availability is
     * not overwritten by a form that does not know what is on the shelf.
     */
    private var loadedPublicAvailable: Boolean? = null

    /** Available categories from config, exposed for UI dropdowns */
    val availableCategories: List<String> = catalogConfig.categories

    /** Available units from config, exposed for UI dropdowns */
    val availableUnits: List<String> = catalogConfig.units

    /** Available tax rates from config, exposed for UI dropdown */
    val availableTaxRates: List<TaxRate> = catalogConfig.taxRates

    // ===== Legacy compatibility properties =====
    // These expose individual fields for screens not yet migrated to FormState

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.productName", ReplaceWith("formState.value.data.productName"))
    val productName: StateFlow<String> get() = MutableStateFlow(_formState.value.data.productName)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.productId", ReplaceWith("formState.value.data.productId"))
    val productId: StateFlow<String> get() = MutableStateFlow(_formState.value.data.productId)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.searchTerms", ReplaceWith("formState.value.data.searchTerms"))
    val searchTerms: StateFlow<String> get() = MutableStateFlow(_formState.value.data.searchTerms)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.price", ReplaceWith("formState.value.data.price"))
    val price: StateFlow<String> get() = MutableStateFlow(_formState.value.data.price)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.unit", ReplaceWith("formState.value.data.unit"))
    val unit: StateFlow<String> get() = MutableStateFlow(_formState.value.data.unit)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.category", ReplaceWith("formState.value.data.category"))
    val category: StateFlow<String> get() = MutableStateFlow(_formState.value.data.category)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.weightPerPiece", ReplaceWith("formState.value.data.weightPerPiece"))
    val weightPerPiece: StateFlow<String> get() = MutableStateFlow(_formState.value.data.weightPerPiece)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.detailInfo", ReplaceWith("formState.value.data.detailInfo"))
    val detailInfo: StateFlow<String> get() = MutableStateFlow(_formState.value.data.detailInfo)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.available", ReplaceWith("formState.value.data.available"))
    val available: StateFlow<Boolean> get() = MutableStateFlow(_formState.value.data.available)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.data.imageData", ReplaceWith("formState.value.data.imageData"))
    val imageData: StateFlow<ByteArray?> get() = MutableStateFlow(_formState.value.data.imageData)

    /** @deprecated Use formState instead */
    @Deprecated("Use formState.isSubmitting or saveSuccess", ReplaceWith("formState.value.isSubmitting"))
    val uiState: StateFlow<CreateProductUiState> get() = MutableStateFlow(
        when {
            _saveSuccess.value -> CreateProductUiState.Success
            _formState.value.isSubmitting -> CreateProductUiState.Saving
            _formState.value.submitError != null -> CreateProductUiState.Error(_formState.value.submitError!!)
            _formState.value.hasErrors -> {
                val firstError = _formState.value.fieldErrors.entries.firstOrNull()
                if (firstError != null) {
                    CreateProductUiState.ValidationFailed(
                        ValidationError.entries.find { it.fieldName == firstError.key } ?: ValidationError.ProductNameRequired
                    )
                } else {
                    CreateProductUiState.Idle
                }
            }
            else -> CreateProductUiState.Idle
        }
    )

    /**
     * Load an existing article for editing.
     */
    fun loadArticle(articleId: String) {
        viewModelScope.launch {
            val currentUserId = authRepository.getCurrentUserId() ?: return@launch
            val result = sellerArticleRepository.getSellerArticle(currentUserId, articleId)
            result.onSuccess { sellerArticle ->
                val article = sellerArticle.article
                val sellerData = sellerArticle.sellerData
                Log.d(TAG) { "loadArticle: $articleId '${article.productName}', seller-only data: ${if (sellerData == null) "none" else "acquirePrice=${sellerData.acquirePrice}"}" }
                editingArticleId = article.id
                loadedSellerData = sellerData
                loadedPublicAvailable = article.available
                _formState.value = formStateOf(
                    ProductFormData(
                        productName = article.productName,
                        productId = article.productId,
                        searchTerms = article.searchTerms,
                        price = if (article.price > 0) article.price.toString() else "",
                        acquirePrice = if (sellerData?.hasAcquirePrice == true) sellerData.acquirePrice.toString() else "",
                        reorderLevel = if (sellerData?.isWatched == true) {
                            ProductPricing.formatQuantity(sellerData.reorderLevel)
                        } else "",
                        markupPercent = if (sellerData?.hasAcquirePrice == true && sellerData.markupFactor > 0) {
                            ProductPricing.formatPercent(ProductPricing.factorToPercent(sellerData.markupFactor))
                        } else "",
                        taxRate = TaxRate.fromRate(article.taxRate),
                        badge = article.badge,
                        unit = article.unit.ifBlank { catalogConfig.defaultUnit },
                        category = article.category.ifBlank { catalogConfig.defaultCategory },
                        weightPerPiece = if (article.weightPerPiece > 0) article.weightPerPiece.toString() else "",
                        detailInfo = article.detailInfo,
                        // The seller's own intent, which for a gated article is
                        // not the same as what buyers currently see.
                        available = sellerArticle.sellerAvailable,
                        stockGated = sellerArticle.stockGated,
                        imageUrl = article.imageUrl
                    )
                )
            }.onFailure { error ->
                // Not entering edit mode keeps a half-loaded form from being saved
                // over the stored article.
                Log.e(TAG) { "loadArticle: $articleId - ${error.message}" }
                _formState.update { it.submitFailure("Failed to load product: ${error.message}") }
            }
        }
    }

    // Form update functions
    fun onProductNameChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(productName = value) }.clearFieldError(ValidationError.ProductNameRequired.fieldName) }
    }

    fun onProductIdChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(productId = value) } }
    }

    fun onSearchTermsChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(searchTerms = value) }.clearFieldError(ValidationError.SearchTermsRequired.fieldName) }
    }

    // ----- Pricing -----
    //
    // The selling price leads: it is what the seller decides and the buyer pays.
    // Only editing the price itself or the markup changes it; a new purchase price or
    // tax rate re-derives the markup instead. The price is computed from purchase
    // price and markup only while it is still empty.

    fun onPriceChange(value: String) {
        _formState.update { state ->
            state.updateField { data -> data.copy(price = value) }
                .clearFieldError(ValidationError.PriceRequired.fieldName)
                .deriveMarkup()
        }
    }

    fun onAcquirePriceChange(value: String) {
        _formState.update { state ->
            val updated = state.updateField { data -> data.copy(acquirePrice = value) }
            if (updated.data.priceValue() != null) updated.deriveMarkup() else updated.derivePrice()
        }
    }

    fun onMarkupChange(value: String) {
        _formState.update { state ->
            state.updateField { data -> data.copy(markupPercent = value) }.derivePrice()
        }
    }

    /** Empty means the seller does not want to be warned about this article. */
    fun onReorderLevelChange(value: String) {
        _formState.update { state -> state.updateField { data -> data.copy(reorderLevel = value) } }
    }

    fun onBadgeChange(badge: BadgeKey?) {
        _formState.update { state -> state.updateField { data -> data.copy(badge = badge) } }
    }

    fun onTaxRateChange(taxRate: TaxRate) {
        _formState.update { state ->
            val updated = state.updateField { data -> data.copy(taxRate = taxRate) }
            if (updated.data.priceValue() != null) updated.deriveMarkup() else updated.derivePrice()
        }
    }

    private fun ProductFormData.priceValue(): Double? =
        ProductPricing.parseDecimal(price)?.takeIf { it > 0 }

    private fun ProductFormData.acquireValue(): Double? =
        ProductPricing.parseDecimal(acquirePrice)?.takeIf { it > 0 }

    /** Markup from selling and purchase price; unchanged if either is missing. */
    private fun FormState<ProductFormData>.deriveMarkup(): FormState<ProductFormData> {
        val sellPrice = data.priceValue() ?: return this
        val acquire = data.acquireValue() ?: return this
        val factor = ProductPricing.markupFactor(sellPrice, acquire, data.taxRate.rate)
        val percent = ProductPricing.formatPercent(ProductPricing.factorToPercent(factor))
        return updateField { it.copy(markupPercent = percent) }
    }

    /** Selling price from purchase price and markup; unchanged if either is missing. */
    private fun FormState<ProductFormData>.derivePrice(): FormState<ProductFormData> {
        val acquire = data.acquireValue() ?: return this
        val percent = ProductPricing.parseDecimal(data.markupPercent) ?: return this
        val sellPrice = ProductPricing.sellPrice(
            acquire, ProductPricing.percentToFactor(percent), data.taxRate.rate
        )
        if (sellPrice <= 0) return this
        return updateField { it.copy(price = sellPrice.toString()) }
            .clearFieldError(ValidationError.PriceRequired.fieldName)
    }

    fun onUnitChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(unit = value) }.clearFieldError(ValidationError.UnitRequired.fieldName) }
    }

    fun onCategoryChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(category = value) }.clearFieldError(ValidationError.CategoryRequired.fieldName) }
    }

    fun onWeightPerPieceChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(weightPerPiece = value) }.clearFieldError(ValidationError.WeightRequired.fieldName) }
    }

    fun onDetailInfoChange(value: String) {
        _formState.update { it.updateField { data -> data.copy(detailInfo = value) } }
    }

    fun onAvailableChange(value: Boolean) {
        _formState.update { it.updateField { data -> data.copy(available = value) } }
    }

    fun onStockGatedChange(value: Boolean) {
        _formState.update { it.updateField { data -> data.copy(stockGated = value) } }
    }

    fun onImageSelected(imageData: ByteArray) {
        _formState.update { it.updateField { data -> data.copy(imageData = imageData) }.clearFieldError(ValidationError.ImageRequired.fieldName) }
    }

    /**
     * Validate and save the product
     * Uploads image first (if provided), then saves product to database
     */
    fun saveProduct() {
        Log.d(TAG) { "saveProduct: START (editMode=$isEditMode, articleId=$editingArticleId)" }
        // Validate inputs
        val errors = validateFormData(_formState.value.data)
        if (errors.isNotEmpty()) {
            Log.e(TAG) { "saveProduct: Validation failed: $errors" }
            _formState.update { it.rejectSubmit(errors) }
            return
        }

        viewModelScope.launch {
            _formState.update { it.submitting() }

            try {
                // Verify user is authenticated
                val currentUserId = authRepository.getCurrentUserId()
                if (currentUserId == null) {
                    _formState.update { it.submitFailure("User not authenticated") }
                    return@launch
                }

                val sellerId = currentUserId
                val formData = _formState.value.data

                // Upload image if new image data exists
                var finalImageUrl = formData.imageUrl
                if (formData.imageData != null) {
                    _uploadProgress.value = 0f
                    val uploadResult = storageRepository.uploadImage(
                        imageData = formData.imageData,
                        onProgress = { progress ->
                            _uploadProgress.value = progress
                        }
                    )

                    if (uploadResult.isFailure) {
                        _formState.update { it.submitFailure("Failed to upload image: ${uploadResult.exceptionOrNull()?.message}") }
                        return@launch
                    }

                    finalImageUrl = uploadResult.getOrNull() ?: ""
                }

                // Create article object (preserve ID when editing)
                val article = Article(
                    id = editingArticleId ?: "", // Firebase will generate ID for new articles
                    productId = formData.productId,
                    productName = formData.productName.trim(),
                    price = ProductPricing.parseDecimal(formData.price) ?: 0.0,
                    taxRate = formData.taxRate.rate,
                    badge = formData.badge,
                    unit = formData.unit,
                    category = formData.category,
                    searchTerms = prepareSearchTerms(formData),
                    weightPerPiece = ProductPricing.parseDecimal(formData.weightPerPiece) ?: 0.0,
                    detailInfo = formData.detailInfo,
                    // The public flag is derived, not typed: for a gated article the
                    // stock correction pass decides it, so the stored value is left
                    // alone (a new one starts closed until the shelf is counted).
                    // Switching off is published straight away — narrowing is safe.
                    available = when {
                        !formData.available -> false
                        formData.stockGated -> loadedPublicAvailable ?: false
                        else -> true
                    },
                    imageUrl = finalImageUrl
                )

                // Save to repository
                val saveResult = sellerArticleRepository.saveSellerArticle(
                    sellerId,
                    SellerArticle(article = article, sellerData = sellerDataForSave(formData))
                )

                if (saveResult.isSuccess) {
                    _formState.update { it.submitSuccess() }
                    _saveSuccess.value = true
                    clearForm()
                } else {
                    _formState.update { it.submitFailure("Failed to save product: ${saveResult.exceptionOrNull()?.message}") }
                }

            } catch (e: Exception) {
                Log.e(TAG) { "saveProduct: Error - ${e.message}" }
                e.printStackTrace()
                _formState.update { it.submitFailure(e.message ?: "Failed to save product") }
            }
        }
    }

    /**
     * The seller-only half to save, or null to leave the stored one untouched.
     *
     * The form edits only purchase price and markup; sourcing fields stored by the
     * import (supplier, origin, …) are carried over from what was loaded. Without a
     * loaded half there is nothing to preserve, so one is only created once the
     * seller actually enters a purchase price.
     */
    private fun sellerDataForSave(form: ProductFormData): SellerArticleData? {
        val acquire = ProductPricing.parseDecimal(form.acquirePrice)
        val markup = ProductPricing.parseDecimal(form.markupPercent)?.let(ProductPricing::percentToFactor) ?: 1.0
        // Blank or unreadable means not watched, which is also how 0 is stored.
        val reorder = ProductPricing.parseDecimal(form.reorderLevel)?.takeIf { it > 0.0 } ?: 0.0
        val loaded = loadedSellerData
        val gated = form.stockGated
        return when {
            loaded != null -> loaded.copy(
                acquirePrice = acquire ?: 0.0,
                markupFactor = markup,
                reorderLevel = reorder,
                sellerAvailable = form.available,
                stockGated = gated
            )
            acquire != null && acquire > 0 -> SellerArticleData(
                acquirePrice = acquire,
                markupFactor = markup,
                reorderLevel = reorder,
                sellerAvailable = form.available,
                stockGated = gated
            )
            // A reorder level or a stock gate is reason enough to store the
            // seller-only half: without it the article could never be watched, and
            // the gate would have nowhere to live.
            reorder > 0.0 || gated -> SellerArticleData(
                markupFactor = markup,
                reorderLevel = reorder,
                sellerAvailable = form.available,
                stockGated = gated
            )
            // Nothing seller-only to store. The intent then lives in the public flag
            // alone, which is what SellerArticle.sellerAvailable falls back to.
            else -> null
        }
    }

    /**
     * Validate form data and return field errors.
     * @return Map of field names to error messages
     */
    private fun validateFormData(data: ProductFormData): Map<String, String> {
        val errors = mutableMapOf<String, String>()

        if (data.productName.isBlank()) {
            errors[ValidationError.ProductNameRequired.fieldName] = "Product name is required"
        }

        if (data.searchTerms.isBlank()) {
            errors[ValidationError.SearchTermsRequired.fieldName] = "Search terms are required"
        }

        val priceValue = ProductPricing.parseDecimal(data.price)
        if (priceValue == null || priceValue <= 0) {
            errors[ValidationError.PriceRequired.fieldName] = "Valid price is required"
        }

        if (data.unit.isBlank()) {
            errors[ValidationError.UnitRequired.fieldName] = "Unit is required"
        }

        if (data.category.isBlank()) {
            errors[ValidationError.CategoryRequired.fieldName] = "Category is required"
        }

        if (!isEditMode && data.imageData == null && data.imageUrl.isBlank()) {
            errors[ValidationError.ImageRequired.fieldName] = "Image is required"
        }

        // Validate weight per piece if unit is countable
        val unitEnum = ProductUnit.fromDisplayName(data.unit)
        if (unitEnum?.isCountable == true) {
            val weight = ProductPricing.parseDecimal(data.weightPerPiece)
            if (weight == null || weight <= 0) {
                errors[ValidationError.WeightRequired.fieldName] = "Weight per piece is required for countable units"
            }
        }

        return errors
    }

    /**
     * Prepare search terms by adding product name and removing duplicates
     */
    private fun prepareSearchTerms(data: ProductFormData): String {
        val terms = mutableSetOf<String>()

        // Add product name only for new products
        if (!isEditMode) {
            terms.add(data.productName.trim())
        }

        // Add search terms
        data.searchTerms.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { terms.add(it) }

        return terms.joinToString(",")
    }

    /**
     * Clear the form after successful save
     */
    private fun clearForm() {
        _formState.value = formStateOf(
            ProductFormData(
                unit = catalogConfig.defaultUnit,
                category = catalogConfig.defaultCategory
            )
        )
        _uploadProgress.value = 0f
    }

    /**
     * Clear error state
     */
    fun clearError() {
        _formState.update {
            it.copy(
                submitError = null,
                fieldErrors = emptyMap()
            )
        }
    }

    /**
     * Delete the article being edited, both halves and its stock level
     * ([com.together.newverse.data.firebase.ArticleNodes.deleteUpdate]).
     *
     * Edit mode only: creating a product has nothing to delete, and a failed
     * [loadArticle] deliberately does not enter edit mode, so a half-loaded form
     * cannot delete the article it failed to read.
     *
     * Irreversible, and it takes the purchase price, the markup and the sourcing with
     * it -- which is why the screen offers [hideArticle] in the same breath and why
     * neither is reachable without confirming.
     */
    fun deleteArticle() {
        val articleId = editingArticleId ?: run {
            Log.w(TAG) { "deleteArticle: not in edit mode" }
            return
        }
        viewModelScope.launch {
            val sellerId = authRepository.getCurrentUserId()
            if (sellerId == null) {
                Log.e(TAG) { "deleteArticle: not authenticated" }
                _formState.update { it.submitFailure("Authentication required to delete this product") }
                return@launch
            }
            _formState.update { it.submitting() }
            sellerArticleRepository.deleteSellerArticle(sellerId, articleId)
                .onSuccess {
                    Log.d(TAG) { "deleteArticle: $articleId deleted" }
                    _removal.value = RemovalOutcome.DELETED
                }
                .onFailure { error ->
                    Log.e(TAG) { "deleteArticle: $articleId - ${error.message}" }
                    _formState.update { it.submitFailure("Failed to delete product: ${error.message}") }
                }
        }
    }

    /**
     * Withdraw the article from the shop instead of deleting it.
     *
     * The reversible half of the same wish. Written as a targeted availability change
     * rather than by setting the form's switch and saving: the seller may have the form
     * in a state that will not validate, and "just hide it" must not fail on a price
     * field they were in the middle of editing.
     *
     * Re-read before writing so the rest of the stored article is the stored one, not
     * whatever the form holds. Switching *off* is published at once even for a gated
     * article -- narrowing is always safe, and the same rule as
     * [OverviewViewModel.updateArticlesAvailability].
     */
    fun hideArticle() {
        val articleId = editingArticleId ?: run {
            Log.w(TAG) { "hideArticle: not in edit mode" }
            return
        }
        viewModelScope.launch {
            val sellerId = authRepository.getCurrentUserId()
            if (sellerId == null) {
                Log.e(TAG) { "hideArticle: not authenticated" }
                _formState.update { it.submitFailure("Authentication required to update this product") }
                return@launch
            }
            _formState.update { it.submitting() }
            val stored = sellerArticleRepository.getSellerArticle(sellerId, articleId).getOrNull()
            val article = stored?.article
            if (stored == null || article == null) {
                Log.e(TAG) { "hideArticle: $articleId could not be read" }
                _formState.update { it.submitFailure("Failed to load product") }
                return@launch
            }
            val result = sellerArticleRepository.saveSellerArticle(
                sellerId,
                SellerArticle(
                    article = article.copy(available = false),
                    sellerData = stored.sellerData?.copy(sellerAvailable = false)
                )
            )
            result
                .onSuccess {
                    Log.d(TAG) { "hideArticle: $articleId withdrawn from the shop" }
                    _removal.value = RemovalOutcome.HIDDEN
                }
                .onFailure { error ->
                    Log.e(TAG) { "hideArticle: $articleId - ${error.message}" }
                    _formState.update { it.submitFailure("Failed to update product: ${error.message}") }
                }
        }
    }

    /**
     * Reset to idle state (for navigation)
     */
    fun resetState() {
        _saveSuccess.value = false
        _removal.value = null
        clearError()
    }
}

/** How an article left the edit screen, for the message that follows it. */
enum class RemovalOutcome { DELETED, HIDDEN }

/**
 * UI states for product creation
 */
sealed interface CreateProductUiState {
    data object Idle : CreateProductUiState
    data object Saving : CreateProductUiState
    data object Success : CreateProductUiState
    data class ValidationFailed(val error: ValidationError) : CreateProductUiState
    data class Error(val message: String) : CreateProductUiState
}

/**
 * Validation errors for product creation form.
 * Each maps to a field name for FormState integration and a string resource for localized display.
 */
enum class ValidationError(val fieldName: String) {
    ProductNameRequired("productName"),
    SearchTermsRequired("searchTerms"),
    PriceRequired("price"),
    UnitRequired("unit"),
    CategoryRequired("category"),
    ImageRequired("image"),
    WeightRequired("weightPerPiece")
}
