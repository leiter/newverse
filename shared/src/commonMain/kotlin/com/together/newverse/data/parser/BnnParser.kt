package com.together.newverse.data.parser

import com.together.newverse.domain.model.Product
import com.together.newverse.domain.model.ProductCategory
import com.together.newverse.domain.model.ProductPricing
import com.together.newverse.domain.model.TaxRate
import com.together.newverse.util.Log

private const val TAG = "BnnParser"

/**
 * Parser for BNN (Bio-Naturkost-Norm) format data files.
 *
 * BNN Format Specification:
 * - Line 1: Header with metadata (BNN version, supplier info, etc.)
 * - Lines 2+: Product data, semicolon-separated
 *
 * Key Field Positions (0-indexed, BNN v3):
 * 0  = Article Number (productId)
 * 4  = EAN/Barcode
 * 6  = Product Name
 * 7  = Product Description/Detail
 * 9  = Quality Grade (I, II, Bio, Demeter, etc.)
 * 10 = Supplier Code
 * 12 = Origin Country Code
 * 13 = Certification, BNN identification code / IK (DD=Demeter, DB=Bioland,
 *      EG=EU-Öko-Verordnung, etc. — see [BnnCodeTables])
 * 21 = Package Description (e.g., "6 KG")
 * 22 = Package Size (numeric, e.g., 6.000)
 * 23 = Unit (KG, ST, BT, SC, etc.)
 * 16 = Category code: Terra's own four-digit product group, zero-padded here
 *      because the files pad it inconsistently (`312` and `0312` are one group).
 *      The same code means the same thing in every assortment — `0312` is root
 *      vegetables in the produce list and in the Frische list's pre-cut range
 *      alike. See `doc/reports/terra-category-codes.md`.
 * 33 = VAT code: 1 = reduced (7 %), 2 = standard (19 %)
 * 35 = Recommended retail price — see below, populated outside produce
 * 37 = Purchase price: the wholesaler's net price per unit, comma decimal
 * 65 = Base unit for the base price (KG, LT, ST)
 * 66 = Base-price factor: multiply the unit price by it to reach [65]
 *
 * Fields 67 and 68 are **empty in every row of every Terra list** — produce,
 * Frischesortiment and Trockensortiment alike (verified over 9,807 rows, see
 * `BnnRealFileTest`). This parser read the base unit from 67 and a weight per
 * piece from 68 until 2026-12-18, so it got neither: the real values sit two
 * fields earlier, and a weight per piece is simply not in the file. It stays a
 * seller-entered figure on the product form.
 *
 * Field 66 is the base price divisor the Preisangabenverordnung asks for, and it
 * is keyed to the *net content* rather than whatever number the product name
 * carries: `Kürbis Cremesuppe 380ml` has 3,571 — 1/0,28 — because 280 g is what
 * is in the jar. Deriving it from the name instead would be wrong for about an
 * eighth of the Trockensortiment.
 *
 * The selling price is not in the file: it is derived from the purchase price with
 * [markupFactor] and the VAT rate, the same way the seller's product form does.
 * Field 35 does hold a manufacturer's recommended price for 76 % of the
 * Trockensortiment and 7 % of the Frischesortiment; it is empty throughout the
 * produce list. Nothing reads it yet — whether a packaged article should be priced
 * off its RRP rather than off a markup is an open question.
 *
 * @param markupFactor Markup applied to the purchase price, e.g. 1.45 for 45 %.
 */
class BnnParser(
    private val markupFactor: Double = 1.0
) {

    private val descriptionBuilder = ProductDescriptionBuilder()

    companion object {
        private const val FIELD_SEPARATOR = ";"
        private const val DECIMAL_SEPARATOR_DE = ","

        // Field position constants (BNN v3 format)
        private const val POS_PRODUCT_ID = 0
        private const val POS_AVAILABILITY_FLAG = 1
        private const val POS_BARCODE = 4
        private const val POS_PRODUCT_NAME = 6
        private const val POS_PRODUCT_DETAIL = 7
        private const val POS_QUALITY = 9
        private const val POS_SUPPLIER = 10
        private const val POS_ORIGIN = 12
        private const val POS_CERTIFICATION = 13
        private const val POS_PACKAGE_SIZE = 22
        private const val POS_UNIT = 23
        private const val POS_CATEGORY_CODE = 16
        private const val POS_TAX_CODE = 33
        private const val POS_ACQUIRE_PRICE = 37
        private const val POS_BASE_UNIT = 65
        private const val POS_BASE_PRICE_FACTOR = 66

        /** Base units Terra actually quotes: kilo, litre, piece, bunch, crate, pot, leaf. */
        private val KNOWN_BASE_UNITS = setOf("KG", "LT", "ST", "BD", "KI", "TO", "BL")
    }

    /**
     * Parse a BNN file into a list of Product objects.
     *
     * @param fileContent The complete content of the BNN file as a string
     * @return List of parsed Product objects
     */
    fun parse(fileContent: String): List<Product> {
        val lines = fileContent.lines()
        if (lines.isEmpty()) return emptyList()

        // Skip header line (first line contains metadata)
        return lines.drop(1)
            .filter { it.isNotBlank() }
            .mapNotNull { line -> parseLine(line) }
    }

    /**
     * Parse a single BNN data line into a Product object.
     *
     * @param line A semicolon-separated BNN data line
     * @return Product object or null if parsing fails
     */
    private fun parseLine(line: String): Product? {
        return try {
            val fields = line.split(FIELD_SEPARATOR)

            // Ensure we have enough fields
            if (fields.size < 70) {
                Log.w(TAG) { "Skipping line with insufficient fields (${fields.size})" }
                return null
            }

            val productId = fields.getOrEmpty(POS_PRODUCT_ID)
            val productName = fields.getOrEmpty(POS_PRODUCT_NAME).trim()

            // Skip if no product ID or name
            if (productId.isBlank() || productName.isBlank()) {
                return null
            }

            val barcode = fields.getOrEmpty(POS_BARCODE).takeIf { it.isNotBlank() }
            val detailInfo = fields.getOrEmpty(POS_PRODUCT_DETAIL)
            val quality = fields.getOrEmpty(POS_QUALITY)
            val supplier = fields.getOrEmpty(POS_SUPPLIER)
            val origin = fields.getOrEmpty(POS_ORIGIN)
            val certification = fields.getOrEmpty(POS_CERTIFICATION)
            val unit = fields.getOrEmpty(POS_UNIT)

            val packageSize = fields.getOrEmpty(POS_PACKAGE_SIZE)
                .replace(DECIMAL_SEPARATOR_DE, ".")
                .toDoubleOrNull() ?: 0.0

            val acquirePrice = fields.getOrEmpty(POS_ACQUIRE_PRICE)
                .replace(DECIMAL_SEPARATOR_DE, ".")
                .toDoubleOrNull() ?: 0.0

            val taxRate = taxRateFor(fields.getOrEmpty(POS_TAX_CODE))

            // No purchase price, no selling price: the seller sets it in the form.
            val price = if (acquirePrice > 0.0) {
                ProductPricing.sellPrice(acquirePrice, markupFactor, taxRate.rate)
            } else 0.0

            val categoryCode = normalizeCategoryCode(fields.getOrEmpty(POS_CATEGORY_CODE))
            val baseUnit = normalizeBaseUnit(fields.getOrEmpty(POS_BASE_UNIT))
            val basePriceFactor = fields.getOrEmpty(POS_BASE_PRICE_FACTOR)
                .replace(DECIMAL_SEPARATOR_DE, ".")
                .toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: 0.0

            // Determine availability based on flag
            val availabilityFlag = fields.getOrEmpty(POS_AVAILABILITY_FLAG)
            val availability = availabilityFlag == "A" // A = Available, N = New/Not yet available

            // Determine if organic based on certification
            val isOrganic = BnnCodeTables.certificationFor(certification)
                ?.kind
                ?.let { it != BnnCodeTables.CertificationKind.NONE }
                ?: false

            // Build category from product name (first word often indicates category)
            val category = extractCategory(productName)

            // Build search terms from product name and details
            val searchTerms = buildSearchTerms(productName, detailInfo, quality)

            Product(
                id = "", // Will be set by database
                productId = productId,
                productName = productName,
                price = price,
                unit = unit,
                packageSize = packageSize,
                // Not in the file: see the note on fields 67/68 above. The seller
                // types it on the product form, and until they do, a weight-priced
                // article reports no piece count rather than a wrong one.
                weightPerPiece = 0.0,
                categoryCode = categoryCode,
                baseUnit = baseUnit,
                basePriceFactor = basePriceFactor,
                origin = origin,
                quality = quality,
                availability = availability,
                category = category,
                imageUrl = "", // Not provided in BNN format
                searchTerms = searchTerms,
                detailInfo = descriptionBuilder.build(
                    bnnDetail = detailInfo,
                    originCode = origin,
                    certificationCode = certification,
                    producerCode = supplier
                ),
                isOrganic = isOrganic,
                certification = certification.trim(),
                barcode = barcode,
                minOrderQuantity = 1.0, // Default to 1
                supplier = supplier,
                acquirePrice = acquirePrice,
                markupFactor = markupFactor,
                taxRate = taxRate.rate,
                stock = 0 // Not provided in BNN format
            )
        } catch (e: Exception) {
            Log.e(TAG) { "Error parsing line: ${e.message}" }
            null
        }
    }

    /**
     * Terra's four-digit product group, zero-padded.
     *
     * The lists pad it inconsistently — the produce list writes both `312` and `0312`
     * for root vegetables — so a raw code would split one group in two. Anything that
     * is not a number is dropped: the field is blank on a handful of rows and holds
     * `0` where no group was assigned, neither of which names a category.
     */
    private fun normalizeCategoryCode(raw: String): String {
        val digits = raw.trim()
        if (digits.isEmpty() || !digits.all { it.isDigit() }) return ""
        val padded = digits.padStart(4, '0')
        return if (padded.toIntOrNull() == 0) "" else padded
    }

    /**
     * Terra's base units, tidied.
     *
     * About 30 rows in 9,800 are hand-typed variants — `1 KG`, `LTR`, `1L`, `1LT`,
     * a lone `K` and one `#`. A quantity in front of the unit is noise, because the
     * factor already says how much, so it is dropped and the usual spellings of a
     * litre are folded together.
     *
     * Anything still unrecognised becomes empty rather than a guess: `K` could be a
     * kilo or a Kiste, and an article with no base unit is honest where an article
     * with the wrong one would quote a wrong base price.
     */
    private fun normalizeBaseUnit(raw: String): String {
        val cleaned = raw.uppercase().filterNot { it.isWhitespace() }.trimStart('0', '1', '.', ',')
        return when (cleaned) {
            "LT", "L", "LTR", "LITER" -> "LT"
            in KNOWN_BASE_UNITS -> cleaned
            else -> ""
        }
    }

    /**
     * BNN VAT code to rate. An unknown code falls back to the default rate, which
     * is what almost every food item carries.
     */
    private fun taxRateFor(code: String): TaxRate = when (code.trim()) {
        "1" -> TaxRate.REDUCED
        "2" -> TaxRate.STANDARD
        else -> TaxRate.default
    }

    /**
     * Extract category from product name by checking each word against
     * ProductCategory.fromString() which has comprehensive German keyword mappings.
     * Checks all words (not just the first) to handle names like "Rote Bete" or "Bund-Möhren".
     */
    private fun extractCategory(productName: String): String {
        // Split on spaces and hyphens to get individual words
        val words = productName.trim().split(" ", "-")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Check each word against ProductCategory mappings
        for (word in words) {
            val category = ProductCategory.fromString(word)
            if (category != ProductCategory.SONSTIGES) {
                return category.displayName
            }
        }

        // Try multi-word combinations (e.g., "Rote Bete", "Lollo Rosso")
        val lowerName = productName.lowercase()
        val multiWordTerms = listOf(
            "rote beete", "rote bete", "lollo rosso", "bund-möhren", "bund möhren"
        )
        for (term in multiWordTerms) {
            if (lowerName.contains(term)) {
                val category = ProductCategory.fromString(term)
                if (category != ProductCategory.SONSTIGES) {
                    return category.displayName
                }
            }
        }

        return ProductCategory.SONSTIGES.displayName
    }

    /**
     * Build search terms from product information.
     */
    private fun buildSearchTerms(name: String, detail: String, quality: String): String {
        val terms = mutableSetOf<String>()

        // Add words from name
        name.split(" ", ",", "-").forEach { word ->
            val cleaned = word.trim().lowercase()
            if (cleaned.length > 2) terms.add(cleaned)
        }

        // Add words from detail
        detail.split(" ", ",", "-").forEach { word ->
            val cleaned = word.trim().lowercase()
            if (cleaned.length > 2) terms.add(cleaned)
        }

        // Add quality
        if (quality.isNotBlank()) terms.add(quality.lowercase())

        return terms.joinToString(",")
    }

    /**
     * Helper extension to safely get field or return empty string.
     */
    private fun List<String>.getOrEmpty(index: Int): String {
        return getOrNull(index)?.trim() ?: ""
    }
}
