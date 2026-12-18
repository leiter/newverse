package com.together.newverse.domain.model

/**
 * A product as buyers see it — the public half of an article.
 *
 * Purchase price, markup and sourcing are seller-only and live in
 * [SellerArticleData]; the seller works with both halves as a [SellerArticle].
 */
data class Article(
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val available: Boolean = false,
    val unit: String = "",
    val price: Double = 0.0,
    val weightPerPiece: Double = 0.0,
    val imageUrl: String = "",
    val category: String = "",
    val searchTerms: String = "",
    val detailInfo: String = "",
    val taxRate: Double = TaxRate.REDUCED.rate,
    /**
     * How much is left, coarsely, for articles whose seller gates them on stock.
     *
     * Derived and published by the seller's app alongside [available] — never typed.
     * A band and not a number: this node is readable by every signed-in user, and a
     * quantity would be both a promise the shop cannot keep once it is a few minutes
     * stale and a turnover feed for anyone who polls it. See
     * `doc/guides/stock-driven-availability-design.md` § "The scarcity band".
     */
    val scarcity: ArticleScarcity = ArticleScarcity.UNKNOWN,
    /**
     * What the price list declares about the fifteen allergens Terra lists.
     *
     * Public because it is the buy app that has to show it — an allergen a buyer
     * cannot see before ordering is of no use to them. [AllergenProfile.EMPTY], the
     * default, is every article imported before allergens were read and every article
     * the seller typed by hand, and it means "nothing is known": never render it as
     * free of anything. See `doc/reports/terra-allergen-data.md`.
     */
    val allergens: AllergenProfile = AllergenProfile.EMPTY,
    val mode: Int = MODE_UNDEFINED
) {
    companion object {
        const val MODE_ADDED = 0
        const val MODE_CHANGED = 1
        const val MODE_MOVED = 2
        const val MODE_REMOVED = 3
        const val MODE_UNDEFINED = -1
    }
}
