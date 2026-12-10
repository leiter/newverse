package com.together.newverse.domain.model

/**
 * The label a seller puts on an article (doc/plans/humus-branch.md, Phase 3,
 * "Article badge"). Closed on purpose: each key has a translated text and a colour
 * from the theme, and no free text reaches a buyer's screen.
 *
 * Stored by name at `articles/{sellerId}/{articleId}/badge`; absent means no badge.
 * [OFFER] is a label only: the price still comes from the market's price
 * conditions. What follows from stock ("knapp") is derived from
 * [ArticleScarcity] and is never a badge.
 */
enum class BadgeKey {
    REGIONAL,
    NEW,
    SEASON,
    OFFER;

    companion object {
        /** The stored name read back; a name this build does not know means no badge. */
        fun stored(name: String?): BadgeKey? = entries.firstOrNull { it.name == name }
    }
}
