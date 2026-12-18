package com.together.newverse.domain.model

/**
 * Represents a product in the marketplace with essential information
 * for both buyers and sellers.
 *
 * This data class combines:
 * - Original Article fields (for backward compatibility)
 * - Essential marketplace fields (origin, quality, packaging)
 * - Buyer-focused fields (organic certification, min order quantity)
 * - Seller-focused fields (supplier, stock management)
 *
 * Field purposes:
 * - id: Internal database row ID (auto-generated)
 * - productId: External product ID from dataset (e.g., BNN article number)
 */
data class Product(
    // Core Identification
    val id: String = "",                    // Internal database row ID
    val productId: String = "",             // External product ID from dataset (BNN article number)
    val productName: String = "",           // Product name with key details

    // Pricing & Units
    val price: Double = 0.0,                // Price per unit in EUR
    val unit: String = "",                  // Unit: "KG", "ST" (Stück), "BT" (Beutel), "SC" (Schale)
    val packageSize: Double = 0.0,          // Package size (e.g., 6.0 for "6 KG")
    val weightPerPiece: Double = 0.0,       // Weight of individual piece (for calculation)
    /**
     * Allergen declarations from the price list spreadsheet, empty until one is read.
     *
     * The BNN edition carries none, so this stays [AllergenProfile.EMPTY] through a
     * plain BNN import and is filled by merging a spreadsheet over it.
     */
    val allergens: AllergenProfile = AllergenProfile.EMPTY,
    /**
     * Terra's four-digit product group from the price list, zero-padded; empty when
     * unknown.
     *
     * Terra's own taxonomy, and a far better one than [category], which is still
     * guessed from words in the product name. Carried but not yet shown: the names
     * behind these codes need confirming before buyers see them, and the buy app's
     * chip row filters on [category] by its literal value. See
     * `doc/reports/terra-category-codes.md`.
     */
    val categoryCode: String = "",
    /**
     * Unit the base price is quoted in — `KG`, `LT`, `ST` — from the price list.
     * Empty when unknown, which is every article the seller typed by hand.
     */
    val baseUnit: String = "",
    /**
     * Multiply a price per [unit] by this to reach a price per [baseUnit]: a 500 g
     * bag with `baseUnit = "KG"` carries 2.0. 0 = unknown.
     *
     * Keyed to net content, so it is not the same as dividing by whatever weight the
     * product name mentions. Seller-only for now: nothing renders a base price yet,
     * and when something does it will be the buy app, which means moving this onto
     * [Article] — which is where the unmerged `price-per-100g` branch would want it,
     * and `doc/guides/price-display-unit.md` on that branch is the reasoning.
     */
    val basePriceFactor: Double = 0.0,

    // Product Details
    val origin: String = "",                // Country code (DE, IT, ES, FR, etc.)
    val quality: String = "",               // Quality grade (I, II, Bio, Demeter)
    val availability: Boolean = true,       // Is product currently available

    // Marketing & Discovery
    val category: String = "",              // Category for filtering (Obst, Gemüse, etc.)
    val imageUrl: String = "",              // URL to product image
    val searchTerms: String = "",           // Comma-separated search terms
    val detailInfo: String = "",            // Detailed product description
    val isOrganic: Boolean = false,         // Organic certification flag
    val certification: String = "",         // BNN IK code (DD, DB, EG, …)
    val barcode: String? = null,            // EAN barcode if available

    // Buyer-Specific
    val minOrderQuantity: Double = 1.0,     // Minimum order quantity

    // Seller-Specific
    val supplier: String = "",              // Supplier code (BTR, SCH, etc.)
    val acquirePrice: Double = 0.0,         // Acquisition/purchase price per unit in EUR
    val markupFactor: Double = 1.0,         // Markup factor applied on top of acquire price
    val taxRate: Double = TaxRate.REDUCED.rate, // Tax rate (e.g. 0.07 for 7%)
    val stock: Int = 0                      // Available stock quantity
)

/**
 * Extension function to convert legacy Article to new Product.
 * Purchase and sourcing fields stay empty: the public article does not carry them.
 */
fun Article.toProduct(): Product = Product(
    id = this.id,
    productId = this.productId,
    productName = this.productName,
    price = this.price,
    unit = this.unit,
    weightPerPiece = this.weightPerPiece,
    availability = this.available,
    category = this.category,
    imageUrl = this.imageUrl,
    searchTerms = this.searchTerms,
    detailInfo = this.detailInfo,
    taxRate = this.taxRate,
    allergens = this.allergens,
)

/**
 * The seller's view of an imported product: the public article plus everything
 * the price list says about purchase price and sourcing.
 */
fun Product.toSellerArticle(): SellerArticle = SellerArticle(
    article = toArticle(),
    sellerData = SellerArticleData(
        acquirePrice = acquirePrice,
        markupFactor = markupFactor,
        supplier = supplier,
        origin = origin,
        certification = certification,
        quality = quality,
        barcode = barcode.orEmpty(),
        packageSize = packageSize,
        categoryCode = categoryCode,
        baseUnit = baseUnit,
        basePriceFactor = basePriceFactor
    )
)

/**
 * The public half of a Product. Seller-only fields are dropped; use
 * [toSellerArticle] to keep them.
 */
fun Product.toArticle(): Article = Article(
    id = this.id,
    productId = this.productId,
    productName = this.productName,
    available = this.availability,
    unit = this.unit,
    price = this.price,
    weightPerPiece = this.weightPerPiece,
    imageUrl = this.imageUrl,
    category = this.category,
    searchTerms = this.searchTerms,
    detailInfo = this.detailInfo,
    taxRate = this.taxRate,
    allergens = this.allergens,
)
