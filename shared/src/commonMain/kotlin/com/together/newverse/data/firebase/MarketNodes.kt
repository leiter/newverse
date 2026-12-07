package com.together.newverse.data.firebase

import com.together.newverse.data.repository.parseStoredContacts
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.PriceCause
import com.together.newverse.domain.model.PriceCondition
import com.together.newverse.domain.model.PriceEffect
import com.together.newverse.domain.model.PriceScope

/**
 * The stored shape of a market at `markets/{sellerId}/{marketId}`, read and written.
 *
 * Lifted out of `GitLiveMarketRepository`, where these four functions were private,
 * for the same reason [ArticleNodes] exists: the mapping is a set of decisions, not a
 * formality, and a second reader of the node must make the same ones. The Sortiment
 * page's generator is that second reader -- it parses a dump of this node offline and
 * prices it with the real [com.together.newverse.domain.model.resolvePrice], so a
 * price condition the app would drop must not be a condition the page honours.
 *
 * The repository still owns *where* the bytes come from, including the fallback to the
 * legacy `seller_profile/{sellerId}/markets` list. This object only knows the shape.
 */
internal object MarketNodes {

    /** Accepts both shapes: the keyed node, and the legacy list. */
    fun parseMarkets(raw: Any?): List<Market> {
        val rows: List<Any?> = when (raw) {
            is List<*> -> raw
            is Map<*, *> -> raw.values.toList()
            else -> return emptyList()
        }
        return rows.mapNotNull { row ->
            val fields = row as? Map<*, *> ?: return@mapNotNull null
            val id = fields["id"] as? String ?: return@mapNotNull null
            if (id.isEmpty()) return@mapNotNull null
            Market(
                id = id,
                name = fields["name"] as? String ?: "",
                street = fields["street"] as? String ?: "",
                houseNumber = fields["houseNumber"] as? String ?: "",
                city = fields["city"] as? String ?: "",
                zipCode = fields["zipCode"] as? String ?: "",
                dayOfWeek = fields["dayOfWeek"] as? String ?: "",
                begin = fields["begin"] as? String ?: "",
                end = fields["end"] as? String ?: "",
                dayIndex = (fields["dayIndex"] as? Number)?.toInt() ?: -1,
                contacts = parseStoredContacts(fields["contacts"]),
                // Absent means a record written before soft deletion existed, which
                // was by definition a live market.
                active = fields["active"] as? Boolean ?: true,
                allowsDelivery = fields["allowsDelivery"] as? Boolean ?: true,
                priceConditions = parseConditions(fields["priceConditions"]),
                pricingRevision = (fields["pricingRevision"] as? Number)?.toLong() ?: 0L
            )
        }
    }

    /**
     * Read stored price conditions.
     *
     * A cause or an effect this version does not know is dropped rather than
     * guessed at: applying an unknown adjustment to a price would be worse than
     * leaving it out, and the buyer would be shown a figure nobody could explain.
     */
    private fun parseConditions(raw: Any?): List<PriceCondition> {
        val rows = when (raw) {
            is List<*> -> raw
            is Map<*, *> -> raw.values.toList()
            else -> return emptyList()
        }
        return rows.mapNotNull { row ->
            val fields = row as? Map<*, *> ?: return@mapNotNull null
            val cause = PriceCause.entries.firstOrNull { it.name == fields["cause"] }
                ?: return@mapNotNull null
            val amount = (fields["amount"] as? Number)?.toDouble() ?: return@mapNotNull null
            val effect = when (fields["effect"] as? String) {
                "FACTOR" -> PriceEffect.Factor(amount)
                "SURCHARGE" -> PriceEffect.Surcharge(amount)
                "DISCOUNT" -> PriceEffect.Discount(amount)
                else -> return@mapNotNull null
            }
            val scopeValue = fields["scopeValue"] as? String ?: ""
            val scope = when (fields["scopeType"] as? String) {
                "CATEGORY" -> if (scopeValue.isBlank()) return@mapNotNull null else PriceScope.Category(scopeValue)
                "ARTICLE" -> if (scopeValue.isBlank()) return@mapNotNull null else PriceScope.SingleArticle(scopeValue)
                // Absent or "ALL": everything. A scope naming nothing would silently
                // apply to nothing, which is not what an unset scope means.
                else -> PriceScope.AllArticles
            }
            PriceCondition(cause, scope, effect, fields["note"] as? String ?: "")
        }
    }

    private fun conditionToMap(condition: PriceCondition): Map<String, Any?> {
        val (effect, amount) = when (val e = condition.effect) {
            is PriceEffect.Factor -> "FACTOR" to e.value
            is PriceEffect.Surcharge -> "SURCHARGE" to e.amount
            is PriceEffect.Discount -> "DISCOUNT" to e.amount
        }
        val (scopeType, scopeValue) = when (val s = condition.scope) {
            PriceScope.AllArticles -> "ALL" to ""
            is PriceScope.Category -> "CATEGORY" to s.name
            is PriceScope.SingleArticle -> "ARTICLE" to s.articleId
        }
        return mapOf(
            "cause" to condition.cause.name,
            "scopeType" to scopeType,
            "scopeValue" to scopeValue,
            "effect" to effect,
            "amount" to amount,
            "note" to condition.note
        )
    }

    fun marketToMap(market: Market): Map<String, Any?> = mapOf(
        "id" to market.id,
        "name" to market.name,
        "street" to market.street,
        "houseNumber" to market.houseNumber,
        "city" to market.city,
        "zipCode" to market.zipCode,
        "dayOfWeek" to market.dayOfWeek,
        "begin" to market.begin,
        "end" to market.end,
        "dayIndex" to market.dayIndex,
        "active" to market.active,
        "allowsDelivery" to market.allowsDelivery,
        "pricingRevision" to market.pricingRevision,
        "priceConditions" to market.priceConditions.map { conditionToMap(it) },
        "contacts" to market.contacts.filter { it.isUsable }.map { contact ->
            mapOf(
                "channel" to contact.channel.name,
                "value" to contact.value,
                "label" to contact.label
            )
        }
    )
}
