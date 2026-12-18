package com.together.newverse.domain.model

/**
 * The allergens Terra declares, in the order its price list spreadsheets carry them.
 *
 * Fourteen of these are the substances Annex II of Regulation (EU) 1169/2011 requires
 * to be declared. [LACTOSE] is Terra's fifteenth and is not one of them: lactose is an
 * intolerance rather than an allergy, and Terra fills the column only where it can
 * assert the product is free of it.
 *
 * The order is the wire format — [AllergenProfile] stores one character per entry at
 * this ordinal — so entries are only ever appended, never reordered or removed.
 */
enum class Allergen(val germanName: String) {
    GLUTEN("Gluten"),
    MILCH("Milch"),
    LACTOSE("Lactose"),
    EIER("Eier"),
    SOJA("Soja"),
    ERDNUESSE("Erdnüsse"),
    SCHALENFRUECHTE("Schalenfrüchte"),
    SESAM("Sesam"),
    SENF("Senf"),
    SELLERIE("Sellerie"),
    LUPINEN("Lupinen"),
    FISCH("Fisch"),
    KREBSTIERE("Krebstiere"),
    WEICHTIERE("Weichtiere"),
    SCHWEFELDIOXID("Schwefeldioxid");

    companion object {
        /** Terra's own column heading, as the spreadsheets spell it. */
        fun byGermanName(name: String): Allergen? =
            entries.firstOrNull { it.germanName.equals(name.trim(), ignoreCase = true) }
    }
}

/**
 * What a price list says about one allergen in one article.
 *
 * Terra writes `J`, `N`, `S` or nothing. [UNKNOWN] is the one that matters: a blank
 * cell is not a statement that the article is free of the allergen, and must never be
 * shown as one. Around 500 articles per list carry no allergen row at all, and the
 * [LACTOSE][Allergen.LACTOSE] column is blank wherever Terra has not checked it.
 */
enum class AllergenDeclaration(val code: Char) {
    /** `J` — the article contains it. */
    CONTAINS('J'),

    /**
     * `S` — may contain traces.
     *
     * Terra ships no legend for the letter, so this reading is inferred from the data
     * and is not confirmed in writing: peanuts are declared `J` on 68 articles and `S`
     * on 612, and the letter clusters on tree nuts (19 %), soy (15 %) and sesame (14 %)
     * while barely appearing on fish or molluscs (1 %) — the shape of shared production
     * lines, not of ingredients. See `doc/reports/terra-allergen-data.md`.
     */
    TRACES('S'),

    /** `N` — free of it, as far as the list says. */
    ABSENT('N'),

    /** Blank. Nothing is known, and nothing may be claimed. */
    UNKNOWN('-');

    companion object {
        fun fromCode(code: Char): AllergenDeclaration =
            entries.firstOrNull { it.code == code.uppercaseChar() } ?: UNKNOWN

        /** Terra's cell value. Anything unexpected reads as [UNKNOWN], never as absent. */
        fun fromCell(value: String): AllergenDeclaration = when (value.trim().uppercase()) {
            "J" -> CONTAINS
            "S" -> TRACES
            "N" -> ABSENT
            else -> UNKNOWN
        }
    }
}

/**
 * One article's allergen declarations, as a fixed-length code.
 *
 * Stored as one character per [Allergen] in ordinal order, so the whole profile is
 * fifteen bytes on a node every signed-in user reads. A map of names would be some
 * twenty times that for nearly ten thousand articles, for the same information.
 *
 * [EMPTY] — all `-` — is what an article carries when no sheet has been imported for
 * it, and it reads as "nothing is known", not as "free of everything".
 */
data class AllergenProfile(val code: String = "") {

    /** What the list says about [allergen]. [AllergenDeclaration.UNKNOWN] if nothing. */
    operator fun get(allergen: Allergen): AllergenDeclaration =
        code.getOrNull(allergen.ordinal)
            ?.let { AllergenDeclaration.fromCode(it) }
            ?: AllergenDeclaration.UNKNOWN

    /** Whether anything at all is declared, so the UI can stay silent rather than lie. */
    val hasData: Boolean get() = code.any { it != AllergenDeclaration.UNKNOWN.code }

    /** Allergens the article contains. */
    val contains: List<Allergen>
        get() = Allergen.entries.filter { this[it] == AllergenDeclaration.CONTAINS }

    /** Allergens it may contain traces of. */
    val traces: List<Allergen>
        get() = Allergen.entries.filter { this[it] == AllergenDeclaration.TRACES }

    companion object {
        val EMPTY = AllergenProfile("")

        /**
         * A profile from one declaration per allergen. Missing entries read as unknown.
         */
        fun of(declarations: Map<Allergen, AllergenDeclaration>): AllergenProfile {
            val code = Allergen.entries.joinToString("") {
                (declarations[it] ?: AllergenDeclaration.UNKNOWN).code.toString()
            }
            return if (code.all { it == AllergenDeclaration.UNKNOWN.code }) EMPTY
            else AllergenProfile(code)
        }

        /**
         * A stored code, padded or trimmed to the allergens this build knows.
         *
         * A longer code comes from a build that declared more allergens; the extra
         * characters are dropped rather than misread against the wrong names.
         */
        fun parse(stored: String): AllergenProfile {
            val cleaned = stored.trim()
            if (cleaned.isEmpty()) return EMPTY
            val sized = cleaned.take(Allergen.entries.size)
                .padEnd(Allergen.entries.size, AllergenDeclaration.UNKNOWN.code)
            return if (sized.all { it == AllergenDeclaration.UNKNOWN.code }) EMPTY
            else AllergenProfile(sized)
        }
    }
}
