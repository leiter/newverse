package com.together.newverse.data.fake

import com.together.newverse.data.firebase.ArticleNodes
import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.data.firebase.MarketNodes
import com.together.newverse.data.firebase.OrderNodes
import com.together.newverse.data.firebase.ProfileNodes
import com.together.newverse.data.firebase.RawJson
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderOrigin
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec

/**
 * Seeds a [FakeBackend] from an RTDB export (doc/guides/testing.md, "Replaying a
 * snapshot"): a `/humus` capture, the whole dev tree, or a `firebase/fixtures/`
 * file. Everything goes through the same `*Nodes` readers the repositories use, so
 * what fake mode shows is what the app would read from that data.
 *
 * Read, for [sellerId]: articles with their private halves, markets, the seller
 * profile, orders (`orders` as stored, `demo_orders` as [OrderOrigin.DEMO]), access
 * records, the signed-in buyer's profile, and the brand. Not read: sales, stock,
 * published UI actions and the inbox; their fakes start empty.
 */
internal object SnapshotImport {

    /** What was imported, for the log line and the tests. */
    data class Summary(
        val articles: Int,
        val markets: Int,
        val orders: Int,
        val buyers: Int,
        val signedIn: String?,
    )

    fun parse(text: String): Map<*, *> {
        val root = RawJson.parse(text) as? Map<*, *> ?: error("the snapshot is not a JSON object")
        // A whole-tree export of the dev project holds the branch copy under /humus.
        val humus = root["humus"] as? Map<*, *>
        return if (humus != null && root["articles"] == null) humus else root
    }

    /**
     * @param userId who is signed in; null picks the seller in the sell app and, in
     *   the buy app, the first buyer the seller has approved.
     */
    fun seed(backend: FakeBackend, tree: Map<*, *>, sellerId: String, asSeller: Boolean, userId: String?): Summary {
        fun Map<*, *>.node(vararg path: String): Map<*, *>? =
            path.fold(this as Map<*, *>?) { at, key -> at?.get(key) as? Map<*, *> }

        val publicArticles = tree.node("articles", sellerId).orEmpty().entries.mapNotNull { (id, value) ->
            val map = value as? Map<*, *> ?: return@mapNotNull null
            id.toString() to ArticleNodes.articleFromMap(id.toString(), map)
        }.toMap()
        val privateHalves = tree.node("seller_articles", sellerId).orEmpty().entries.mapNotNull { (id, value) ->
            val map = value as? Map<*, *> ?: return@mapNotNull null
            id.toString() to ArticleNodes.sellerDataFromMap(map)
        }.toMap()
        publicArticles.values.forEach(backend.articles::addStoredArticle)
        backend.sellerArticles.setArticles(ArticleNodes.join(publicArticles, privateHalves))

        val markets = MarketNodes.parseMarkets(tree.node("markets")?.get(sellerId))
        backend.markets.seed(sellerId, *markets.toTypedArray())

        tree.node("seller_profile", sellerId)?.let {
            backend.profiles.setSellerProfile(ProfileNodes.sellerProfileFromMap(sellerId, it))
        }

        val orders = ordersUnder(tree.node("orders", sellerId)) +
            ordersUnder(tree.node("demo_orders", sellerId)).map { it.copy(origin = OrderOrigin.DEMO) }
        backend.orders.setOrders(orders)

        val access = tree.node("buyer_access_status", sellerId).orEmpty().entries.mapNotNull { (uid, value) ->
            val map = value as? Map<*, *> ?: return@mapNotNull null
            Triple(uid.toString(), ProfileNodes.accessStatusFromMap(map), map["displayName"] as? String ?: "")
        }
        access.forEach { (uid, status, name) -> backend.profiles.setAccessStatus(sellerId, uid, status, name) }

        tree.node("brand", sellerId)?.let { brand ->
            BrandNodes.fromValue(brand["theme"], ThemeSpec.serializer()).let { if (it is StoredDocument.Found) backend.brand.theme.value = it }
            BrandNodes.fromValue(brand["identity"], BrandIdentity.serializer()).let { if (it is StoredDocument.Found) backend.brand.identity.value = it }
        }

        val signedIn = when {
            asSeller -> userId ?: sellerId
            userId != null -> userId
            else -> access.firstOrNull { it.second == com.together.newverse.domain.model.AccessStatus.APPROVED }?.first
                ?: tree.node("buyer_profile")?.keys?.firstOrNull()?.toString()
        }
        if (signedIn != null) {
            backend.auth.setCurrentUserId(signedIn)
            if (!asSeller) {
                backend.profiles.currentBuyerId = signedIn
                tree.node("buyer_profile", signedIn)?.let {
                    backend.profiles.setBuyerProfile(ProfileNodes.buyerProfileFromMap(signedIn, it))
                }
            }
        }
        return Summary(publicArticles.size, markets.size, orders.size, access.size, signedIn)
    }

    /** Orders under `{yyyyMMdd}/{orderId}`. */
    private fun ordersUnder(byDate: Map<*, *>?): List<Order> =
        byDate.orEmpty().values.flatMap { day ->
            (day as? Map<*, *>).orEmpty().entries.mapNotNull { (id, value) ->
                (value as? Map<*, *>)?.let { OrderNodes.orderFromMap(id.toString(), it) }
            }
        }
}
