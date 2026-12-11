package com.together.newverse.domain.model

import kotlinx.serialization.Serializable

/*
 * A screen the seller composes from data (doc/plans/humus-branch.md, Phase 5).
 *
 * The client owns structure: a small closed set of templates, each with its slots,
 * layout, scrolling and reading order. The server owns content and choice: which
 * sections, in what order, with what words. Stored at `ui/{sellerId}/{screenId}`.
 *
 * Everything that names a kind is stored as a string and read with a `fromStored`,
 * so a row written by a newer app degrades instead of failing to decode: an unknown
 * section kind is skipped, an unknown template or a newer schema falls back to the
 * bundled screen. Rules live here, on the model; the renderer asks.
 */

/** The templates this app can draw. */
enum class ScreenTemplate {
    /**
     * The buyer's home: the app's header (hero, search, filters), then a feed of
     * sections. Exactly one [SectionKind.CATALOGUE], the section search and filters
     * apply to.
     */
    FEED;

    companion object {
        fun fromStored(raw: String?): ScreenTemplate? = entries.firstOrNull { it.name == raw }
    }
}

enum class SectionKind {
    /** The whole catalogue, narrowed by the buyer's search and filters. */
    CATALOGUE,

    /** A handful of products from a [FeedSection.source], e.g. "Neu im Sortiment". */
    PRODUCTS,

    /** A heading and a few sentences from the seller. */
    NOTICE;

    companion object {
        fun fromStored(raw: String?): SectionKind? = entries.firstOrNull { it.name == raw }
    }
}

/**
 * Where a [SectionKind.PRODUCTS] section takes its products from. Stored as
 * `category:<name>`, `badge:<BadgeKey>` or `favourites`; anything else names no
 * source, and the section is skipped.
 */
sealed interface ProductSource {
    data class Category(val name: String) : ProductSource
    data class Badge(val badge: BadgeKey) : ProductSource
    data object Favourites : ProductSource

    fun stored(): String = when (this) {
        is Category -> "category:$name"
        is Badge -> "badge:${badge.name}"
        Favourites -> "favourites"
    }

    companion object {
        fun fromStored(raw: String): ProductSource? = when {
            raw == "favourites" -> Favourites
            raw.startsWith("category:") -> raw.removePrefix("category:").trim().takeIf { it.isNotEmpty() }?.let(::Category)
            raw.startsWith("badge:") -> BadgeKey.entries.firstOrNull { it.name == raw.removePrefix("badge:") }?.let(::Badge)
            else -> null
        }
    }
}

@Serializable
data class FeedSection(
    val id: String = "",
    /** A [SectionKind] name. */
    val kind: String = SectionKind.CATALOGUE.name,
    val title: String = "",
    val subtitle: String = "",
    /** For PRODUCTS: a [ProductSource], stored. */
    val source: String = "",
    /** For PRODUCTS: how many at most. */
    val limit: Int = DEFAULT_LIMIT,
    /** For NOTICE: the sentences. */
    val body: String = "",
    /** Off, not gone, as on `SellerUiAction`: parked without retyping it. */
    val active: Boolean = true,
    /** An [ActionAudience] name; null reads as everyone. */
    val audience: String? = null,
) {
    val sectionKind: SectionKind? get() = SectionKind.fromStored(kind)
    val productSource: ProductSource? get() = ProductSource.fromStored(source)

    /** Whether the app can draw this section at all, whoever is looking. */
    val isUsable: Boolean
        get() = id.isNotBlank() && title.length <= MAX_TITLE && subtitle.length <= MAX_TITLE &&
            ActionAudience.stored(audience) != null &&
            when (sectionKind) {
                SectionKind.CATALOGUE -> true
                SectionKind.PRODUCTS -> productSource != null && limit in 1..MAX_LIMIT && title.isNotBlank()
                SectionKind.NOTICE -> title.isNotBlank() && body.isNotBlank() && body.length <= MAX_BODY
                null -> false
            }

    companion object {
        const val DEFAULT_LIMIT = 6
        const val MAX_LIMIT = 12
        const val MAX_TITLE = 60
        const val MAX_BODY = 280
    }
}

@Serializable
data class ScreenSpec(
    val schema: Int = SCHEMA,
    val id: String = HOME,
    /** A [ScreenTemplate] name. */
    val template: String = ScreenTemplate.FEED.name,
    /** FEED: whether the header shows the hero card. Search and filters always show. */
    val showHero: Boolean = true,
    val sections: List<FeedSection> = emptyList(),
) {
    /**
     * Whether this spec can be drawn at all; otherwise the bundled screen is.
     * FEED: a known schema, exactly one usable CATALOGUE, at most [MAX_SECTIONS]
     * sections, no id twice.
     */
    val isUsable: Boolean
        get() = schema <= SCHEMA &&
            ScreenTemplate.fromStored(template) == ScreenTemplate.FEED &&
            sections.size <= MAX_SECTIONS &&
            sections.map { it.id }.toSet().size == sections.size &&
            sections.count { it.sectionKind == SectionKind.CATALOGUE } == 1 &&
            sections.single { it.sectionKind == SectionKind.CATALOGUE }.let { it.isUsable && it.active }

    /**
     * The sections one buyer sees, in the seller's order: usable, active, meant for
     * them. The catalogue cannot be switched off or narrowed to an audience (it is
     * where search and filters land), so it is always among them.
     */
    fun sectionsFor(isApproved: Boolean, isDemo: Boolean): List<FeedSection> = sections.filter { section ->
        section.isUsable && section.active &&
            (section.sectionKind == SectionKind.CATALOGUE ||
                ActionAudience.stored(section.audience)?.includes(isApproved, isDemo) == true)
    }

    companion object {
        const val SCHEMA = 1
        const val HOME = "home"
        const val MAX_SECTIONS = 6

        /** The catalogue section's id in the bundled home. */
        const val CATALOGUE_ID = "catalogue"

        /**
         * Today's home, the one drawn when the seller has composed nothing or what
         * they stored cannot be drawn. [catalogueTitle] and [catalogueSubtitle] are
         * the app's own words, from its string resources.
         */
        fun bundledHome(catalogueTitle: String, catalogueSubtitle: String) = ScreenSpec(
            sections = listOf(
                FeedSection(id = CATALOGUE_ID, kind = SectionKind.CATALOGUE.name, title = catalogueTitle, subtitle = catalogueSubtitle),
            ),
        )
    }
}

/**
 * The spec to draw: [stored] when it is usable, otherwise [bundled]. An empty title on
 * the stored catalogue keeps the bundled one, so a seller who reorders the feed is
 * not forced to restate the app's own heading.
 */
fun ScreenSpec?.orBundled(bundled: ScreenSpec): ScreenSpec {
    if (this == null || !isUsable) return bundled
    val fallback = bundled.sections.first { it.sectionKind == SectionKind.CATALOGUE }
    return copy(
        sections = sections.map { section ->
            if (section.sectionKind == SectionKind.CATALOGUE && section.title.isBlank()) {
                section.copy(title = fallback.title, subtitle = section.subtitle.ifBlank { fallback.subtitle })
            } else section
        },
    )
}

/**
 * The products a PRODUCTS section shows: on sale, from its source, in catalogue order,
 * at most its limit. Empty for any other kind or an unreadable source; a section with
 * nothing to show is not drawn.
 */
fun FeedSection.products(articles: List<Article>, favourites: Collection<String>): List<Article> {
    if (sectionKind != SectionKind.PRODUCTS) return emptyList()
    val source = productSource ?: return emptyList()
    return articles.asSequence()
        .filter { it.available }
        .filter { article ->
            when (source) {
                is ProductSource.Category -> article.category.equals(source.name, ignoreCase = true)
                is ProductSource.Badge -> article.badge == source.badge
                ProductSource.Favourites -> article.id in favourites
            }
        }
        .take(limit.coerceIn(1, FeedSection.MAX_LIMIT))
        .toList()
}
