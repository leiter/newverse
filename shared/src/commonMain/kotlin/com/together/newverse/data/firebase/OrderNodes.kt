package com.together.newverse.data.firebase

import com.together.newverse.data.repository.storedOrderOrigin
import com.together.newverse.data.repository.storedOrderStatus
import com.together.newverse.domain.model.BuyerProfile
import com.together.newverse.domain.model.DeliveryAddress
import com.together.newverse.domain.model.Fulfilment
import com.together.newverse.domain.model.Order
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.PriceCause
import com.together.newverse.domain.model.PriceComponent
import com.together.newverse.util.Log
import com.together.newverse.util.rethrowIfCancellation

/**
 * Reads an order, `orders/{sellerId}/{yyyyMMdd}/{orderId}`, from the raw value a
 * snapshot gives. Pure, so the same reading serves the repository, the tests and
 * the snapshot import of fake mode (`data/fake/SnapshotImport.kt`).
 */
internal object OrderNodes {

    private const val TAG = "OrderNodes"

    /** The order stored under [orderId], or null when [value] cannot be read as one. */
    fun orderFromMap(orderId: String, value: Map<*, *>): Order? =
        try {
            // Map articles
            val articlesData = value["articles"] as? List<*> ?: emptyList<Any>()
            val articles = articlesData.mapNotNull { articleData ->
                when (articleData) {
                    is Map<*, *> -> OrderedProduct(
                        id = articleData["id"] as? String ?: "",
                        productId = articleData["productId"] as? String ?: "",
                        productName = articleData["productName"] as? String ?: "",
                        unit = articleData["unit"] as? String ?: "",
                        price = (articleData["price"] as? Number)?.toDouble() ?: 0.0,
                        // Absent on every order written before per-market
                        // pricing. Left at 0.0 so OrderedProduct.basePriceOrPrice
                        // reads it back as unadjusted rather than as free.
                        basePrice = (articleData["basePrice"] as? Number)?.toDouble() ?: 0.0,
                        priceComponents = storedPriceComponents(articleData["priceComponents"]),
                        amount = articleData["amount"] as? String ?: "",
                        amountCount = (articleData["amountCount"] as? Number)?.toDouble() ?: 0.0,
                        piecesCount = (articleData["piecesCount"] as? Number)?.toInt() ?: -1
                    )
                    else -> null
                }
            }

            Order(
                id = orderId,
                buyerProfile = BuyerProfile(
                    id = value["buyerId"] as? String ?: "",
                    displayName = value["buyerName"] as? String ?: "",
                    emailAddress = value["buyerEmail"] as? String ?: ""
                ),
                createdDate = (value["createdDate"] as? Number)?.toLong() ?: 0L,
                sellerId = value["sellerId"] as? String ?: "",
                marketId = value["marketId"] as? String ?: "",
                // Absent on every order written before delivery existed, which
                // reads as PICKUP — those orders were all collected at a stall.
                fulfilment = Fulfilment.stored(value["fulfilment"] as? String),
                deliveryAddress = storedDeliveryAddress(value["deliveryAddress"]),
                // Absent on every order placed before the time was asked for
                // at checkout, and on every order whose buyer named none.
                pickupTime = value["pickupTime"] as? String ?: "",
                pickupName = value["pickupName"] as? String ?: "",
                pickupPhone = value["pickupPhone"] as? String ?: "",
                pricingRevision = (value["pricingRevision"] as? Number)?.toLong() ?: 0L,
                pickUpDate = (value["pickUpDate"] as? Number)?.toLong() ?: 0L,
                message = value["message"] as? String ?: "",
                notFavourite = value["notFavourite"] as? Boolean != false,
                articles = articles,
                status = storedOrderStatus(value["status"] as? String),
                hiddenBySeller = value["hiddenBySeller"] as? Boolean == true,
                hiddenByBuyer = value["hiddenByBuyer"] as? Boolean == true,
                origin = storedOrderOrigin(
                    raw = value["origin"] as? String,
                    legacyIsDemoOrder = value["isDemoOrder"] as? Boolean,
                    legacyStatus = value["status"] as? String
                )
            )
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.e(TAG) { "Error mapping order $orderId: ${e.message}" }
            null
        }

    /** Read back a delivery address; absent or unreadable gives [DeliveryAddress.NONE]. */
    fun storedDeliveryAddress(raw: Any?): DeliveryAddress {
        val data = raw as? Map<*, *> ?: return DeliveryAddress.NONE
        return DeliveryAddress(
            street = data["street"] as? String ?: "",
            houseNumber = data["houseNumber"] as? String ?: "",
            zipCode = data["zipCode"] as? String ?: "",
            city = data["city"] as? String ?: "",
            note = data["note"] as? String ?: ""
        )
    }

    /**
     * Read back a stored price breakdown.
     *
     * A component whose cause is not one this build knows is dropped rather than
     * guessed at: the enum may gain entries, and an older app reading a newer order
     * must not invent a cause. The gross price is stored in its own right, so a
     * dropped component costs the explanation, never the total.
     */
    fun storedPriceComponents(raw: Any?): List<PriceComponent> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val data = entry as? Map<*, *> ?: return@mapNotNull null
            val cause = (data["cause"] as? String)
                ?.let { name -> PriceCause.entries.firstOrNull { it.name == name } }
                ?: return@mapNotNull null
            PriceComponent(
                cause = cause,
                amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                note = data["note"] as? String ?: ""
            )
        }
    }
}
