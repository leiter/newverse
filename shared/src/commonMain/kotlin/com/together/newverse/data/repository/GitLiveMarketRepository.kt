package com.together.newverse.data.repository

import com.together.newverse.domain.model.Market
import com.together.newverse.domain.repository.MarketRepository
import com.together.newverse.util.Log
import com.together.newverse.util.rethrowIfCancellation
import com.together.newverse.data.firebase.MarketNodes
import com.together.newverse.data.firebase.setValueAt
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.database.database
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Markets at `markets/{sellerId}/{marketId}`.
 *
 * Reads tolerate both shapes: the node when it exists, and otherwise the legacy
 * `seller_profile/{sellerId}/markets` list. Writes only ever go to the node, so a
 * seller who edits anything moves themselves forward. The same two-step as
 * `storedOrderOrigin`, and it comes out when the migration script has been run
 * everywhere — see `doc/guides/market-pricing-and-access-design.md` §1.
 */
class GitLiveMarketRepository : MarketRepository {

    private companion object {
        private const val TAG = "MarketRepo"
    }

    private val database = com.together.newverse.data.firebase.DbRoot
    private val marketsRef = database.reference("markets")
    private val sellersRef = database.reference("seller_profile")

    override fun observeMarkets(sellerId: String): Flow<List<Market>> {
        if (sellerId.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return marketsRef.child(sellerId).valueEvents
            .map { snapshot -> MarketNodes.parseMarkets(snapshot.value).filter { it.active } }
            .catch { e ->
                Log.w(TAG) { "observeMarkets: falling back to the profile list - ${e.message}" }
                emit(legacyMarkets(sellerId).filter { it.active })
            }
    }

    override suspend fun getMarkets(sellerId: String, includeInactive: Boolean): Result<List<Market>> {
        return try {
            if (sellerId.isEmpty()) return Result.success(emptyList())

            val fromNode = MarketNodes.parseMarkets(marketsRef.child(sellerId).valueEvents.first().value)
            // An absent node means the seller has not been migrated, not that they
            // have no markets: an empty result there would silently hide their stalls.
            val markets = fromNode.ifEmpty { legacyMarkets(sellerId) }

            Result.success(if (includeInactive) markets else markets.filter { it.active })
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.e(TAG) { "getMarkets: ${e.message}" }
            Result.failure(e)
        }
    }

    override suspend fun saveMarket(sellerId: String, market: Market): Result<Unit> {
        return try {
            require(market.id.isNotEmpty()) { "a market needs an id before it can be saved" }
            setValueAt("markets/$sellerId/${market.id}", MarketNodes.marketToMap(market))
            Result.success(Unit)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.e(TAG) { "saveMarket: ${e.message}" }
            Result.failure(e)
        }
    }

    override suspend fun deactivateMarket(sellerId: String, marketId: String): Result<Unit> {
        return try {
            setValueAt("markets/$sellerId/$marketId/active", false)
            Result.success(Unit)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.e(TAG) { "deactivateMarket: ${e.message}" }
            Result.failure(e)
        }
    }

    override suspend fun migrateLegacyMarkets(sellerId: String, legacy: List<Market>): Result<Int> {
        return try {
            if (legacy.isEmpty()) return Result.success(0)

            val existing = MarketNodes.parseMarkets(marketsRef.child(sellerId).valueEvents.first().value)
                .map { it.id }
                .toSet()

            // Add-only. A market already in the node was written by the app or the
            // migration script, and is newer than whatever the profile list holds.
            val missing = legacy.filter { it.id.isNotEmpty() && it.id !in existing }
            missing.forEach { setValueAt("markets/$sellerId/${it.id}", MarketNodes.marketToMap(it)) }

            if (missing.isNotEmpty()) {
                Log.d(TAG) { "migrateLegacyMarkets: moved ${missing.size} market(s) for $sellerId" }
            }
            Result.success(missing.size)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.e(TAG) { "migrateLegacyMarkets: ${e.message}" }
            Result.failure(e)
        }
    }

    private suspend fun legacyMarkets(sellerId: String): List<Market> = try {
        MarketNodes.parseMarkets(sellersRef.child(sellerId).child("markets").valueEvents.first().value)
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        Log.w(TAG) { "legacyMarkets: $sellerId unreadable - ${e.message}" }
        emptyList()
    }
}
