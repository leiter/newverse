package com.together.newverse.data.firebase

import com.together.newverse.data.repository.parseStoredContacts
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.BuyerProfile
import com.together.newverse.domain.model.DraftBasket
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.MarketClosure
import com.together.newverse.domain.model.OrderedProduct
import com.together.newverse.domain.model.SellerProfile

/**
 * Reads the profiles, `buyer_profile/{uid}` and `seller_profile/{sellerId}`, and an
 * access record, `buyer_access_status/{sellerId}/{uid}`, from the raw values a
 * snapshot gives. Pure, like [OrderNodes], for the repository and the snapshot
 * import of fake mode.
 */
internal object ProfileNodes {

    fun buyerProfileFromMap(userId: String, value: Map<*, *>): BuyerProfile {
        // Parse draft basket if exists
        val draftBasketData = value["draftBasket"] as? Map<*, *>
        val draftBasket = draftBasketData?.let { parseDraftBasket(it) }
        return BuyerProfile(
            id = userId,
            displayName = value["displayName"] as? String ?: "",
            emailAddress = value["emailAddress"] as? String ?: "",
            telephoneNumber = value["telephoneNumber"] as? String ?: "",
            photoUrl = value["photoUrl"] as? String ?: "",
            anonymous = value["anonymous"] as? Boolean == true,
            defaultMarket = value["defaultMarket"] as? String ?: "",
            defaultPickUpTime = value["defaultPickUpTime"] as? String ?: "",
            placedOrderIds = (value["placedOrderIds"] as? Map<*, *>)
                ?.entries?.mapNotNull { (k, v) ->
                    val key = k?.toString() ?: return@mapNotNull null
                    val id = v?.toString() ?: return@mapNotNull null
                    key to id
                }?.toMap() ?: emptyMap(),
            favouriteArticles = (value["favouriteArticles"] as? List<*>)
                ?.mapNotNull { it?.toString() } ?: emptyList(),
            draftBasket = draftBasket,
            street = value["street"] as? String ?: "",
            houseNumber = value["houseNumber"] as? String ?: "",
            isSelfPickup = value["isSelfPickup"] as? Boolean ?: false
        )
    }

    fun sellerProfileFromMap(sellerId: String, value: Map<*, *>): SellerProfile {
        // Deserialize markets
        val markets = when (val marketsData = value["markets"]) {
            is List<*> -> marketsData.mapNotNull { marketData ->
                when (marketData) {
                    is Map<*, *> -> Market(
                        id = marketData["id"] as? String ?: "",
                        name = marketData["name"] as? String ?: "",
                        street = marketData["street"] as? String ?: "",
                        houseNumber = marketData["houseNumber"] as? String ?: "",
                        city = marketData["city"] as? String ?: "",
                        zipCode = marketData["zipCode"] as? String ?: "",
                        dayOfWeek = marketData["dayOfWeek"] as? String ?: "",
                        begin = marketData["begin"] as? String ?: "",
                        end = marketData["end"] as? String ?: "",
                        dayIndex = (marketData["dayIndex"] as? Number)?.toInt() ?: -1,
                        contacts = parseStoredContacts(marketData["contacts"]),
                        // `active`, `priceConditions` and `pricingRevision`
                        // are still dropped here: /markets stays the source
                        // for those. Delivery is carried because the checkout
                        // gate has to answer it from whichever list it holds.
                        allowsDelivery = marketData["allowsDelivery"] as? Boolean ?: true
                    )
                    else -> null
                }
            }
            else -> emptyList()
        }

        return SellerProfile(
            id = sellerId,
            displayName = value["displayName"] as? String ?: "",
            firstName = value["firstName"] as? String ?: "",
            lastName = value["lastName"] as? String ?: "",
            street = value["street"] as? String ?: "",
            houseNumber = value["houseNumber"] as? String ?: "",
            city = value["city"] as? String ?: "",
            zipCode = value["zipCode"] as? String ?: "",
            telephoneNumber = value["telephoneNumber"] as? String ?: "",
            lat = value["lat"] as? String ?: "",
            lng = value["lng"] as? String ?: "",
            sellerId = value["sellerId"] as? String ?: sellerId,
            markets = markets,
            urls = (value["urls"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            contacts = parseStoredContacts(value["contacts"]),
            closures = parseClosures(value["closures"])
        )
    }

    /** The status of an access record; anything unreadable is [AccessStatus.NONE]. */
    fun accessStatusFromMap(value: Map<*, *>): AccessStatus {
        val statusName = value["status"] as? String ?: return AccessStatus.NONE
        return AccessStatus.entries.firstOrNull { it.name == statusName } ?: AccessStatus.NONE
    }

    fun parseDraftBasket(data: Map<*, *>): DraftBasket {
        val itemsData = data["items"] as? List<*> ?: emptyList<Any>()
        val items = itemsData.mapNotNull { itemData ->
            when (itemData) {
                is Map<*, *> -> OrderedProduct(
                    id = itemData["id"] as? String ?: "",
                    productId = itemData["productId"] as? String ?: "-1",
                    productName = itemData["productName"] as? String ?: "",
                    unit = itemData["unit"] as? String ?: "",
                    price = (itemData["price"] as? Number)?.toDouble() ?: 0.0,
                    amount = itemData["amount"] as? String ?: "",
                    amountCount = (itemData["amountCount"] as? Number)?.toDouble() ?: 0.0,
                    piecesCount = (itemData["piecesCount"] as? Number)?.toInt() ?: -1
                )
                else -> null
            }
        }

        return DraftBasket(
            items = items,
            selectedPickupDate = data["selectedPickupDate"] as? String,
            // Absent on drafts written before the slot picker, which is correct:
            // those were single-market sellers with nothing to record.
            selectedMarketId = data["selectedMarketId"] as? String ?: "",
            lastModified = (data["lastModified"] as? Number)?.toLong() ?: 0L
        )
    }

    fun parseClosures(data: Any?): List<MarketClosure> {
        val rows = when (data) {
            is List<*> -> data
            is Map<*, *> -> data.values.toList()
            else -> return emptyList()
        }
        return rows.mapNotNull { row ->
            val fields = row as? Map<*, *> ?: return@mapNotNull null
            val date = fields["date"] as? String ?: return@mapNotNull null
            if (date.isBlank()) return@mapNotNull null
            MarketClosure(
                date = date,
                marketId = fields["marketId"] as? String ?: "",
                reason = fields["reason"] as? String ?: ""
            )
        }
    }
}
