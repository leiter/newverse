package com.together.newverse.data.repository

import com.together.newverse.domain.model.ContactChannel
import com.together.newverse.domain.model.SellerContact

/**
 * Read a stored list of [SellerContact] rows, from a seller's profile or a market's.
 *
 * One function rather than one per repository: both nodes store contacts in the same
 * shape, and when the two copies of this parsing existed side by side they drifted —
 * `IN_APP_MESSAGE` was added to the model and to both write paths while both read
 * paths kept dropping it, so the row was written, accepted by the rules, and silently
 * discarded on the way back in. Neither copy was wrong on its own terms; there were
 * simply two places to remember.
 *
 * Total and never throws. A row whose channel this version does not know is dropped
 * rather than guessed at, so a list written by a newer app degrades to the entries
 * this one understands instead of failing to parse at all.
 */
internal fun parseStoredContacts(data: Any?): List<SellerContact> {
    val rows = when (data) {
        is List<*> -> data
        // RTDB returns a sparse list as a map keyed by index.
        is Map<*, *> -> data.values.toList()
        else -> return emptyList()
    }
    return rows.mapNotNull { row ->
        val fields = row as? Map<*, *> ?: return@mapNotNull null
        val channel = ContactChannel.fromStored(fields["channel"] as? String)
            ?: return@mapNotNull null
        // A channel the app answers itself carries no value: `IN_APP_MESSAGE` is
        // addressed by the seller's own id, which the buy app already holds. Blank is
        // that row's normal stored state, and an absent field is the same thing, so
        // neither can be grounds for dropping it. Every other channel *is* its value,
        // and a blank one is a row nobody could be reached through.
        val value = fields["value"] as? String ?: ""
        if (value.isBlank() && !channel.opensInApp) return@mapNotNull null
        SellerContact(
            channel = channel,
            value = value,
            label = fields["label"] as? String ?: ""
        )
    }
}
