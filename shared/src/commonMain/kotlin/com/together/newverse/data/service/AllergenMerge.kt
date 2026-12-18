package com.together.newverse.data.service

import com.together.newverse.domain.model.AllergenProfile
import com.together.newverse.domain.model.Product

/**
 * Merges allergen declarations from a price list spreadsheet onto products that came
 * from the matching BNN list.
 *
 * The two editions of a Terra price list are joined by article number — BNN field 0 and
 * the spreadsheet's `Artikelnr.` column are the same identifier. Neither edition is a
 * superset of the other, so the BNN stays the import and this fills in what only the
 * spreadsheet knows.
 */
object AllergenMerge {

    /**
     * [products] with allergens filled in from [profiles], keyed by article number.
     *
     * A product with no entry keeps what it had. An entry for an article that is not in
     * the import is ignored rather than invented — the spreadsheet and the BNN of the
     * same month agree on about 86 % of rows, because the spreadsheet omits articles
     * the shop is not shown, and a profile without a price is not a product.
     */
    fun apply(
        products: List<Product>,
        profiles: Map<String, AllergenProfile>
    ): List<Product> {
        if (profiles.isEmpty()) return products
        return products.map { product ->
            val profile = profiles[product.productId]
            // Only overwrite with something that says anything. A blank profile would
            // replace a known declaration with "nothing is known", which is worse than
            // stale: it silently un-declares an allergen.
            if (profile != null && profile.hasData) product.copy(allergens = profile)
            else product
        }
    }

    /** How many of [products] a merge would fill in, for the import preview to report. */
    fun coverage(
        products: List<Product>,
        profiles: Map<String, AllergenProfile>
    ): Int = products.count { profiles[it.productId]?.hasData == true }
}
