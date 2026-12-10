package com.together.newverse.data.config

import com.together.newverse.domain.repository.BrandCache
import platform.Foundation.NSUserDefaults

/** The last usable brand documents, in NSUserDefaults, for the next cold start. */
class PlatformBrandCache : BrandCache {

    private val defaults = NSUserDefaults.standardUserDefaults

    override fun load(sellerId: String, document: String): String? =
        if (defaults.stringForKey(sellerKey(document)) == sellerId) defaults.stringForKey(jsonKey(document)) else null

    override fun save(sellerId: String, document: String, json: String) {
        defaults.setObject(sellerId, forKey = sellerKey(document))
        defaults.setObject(json, forKey = jsonKey(document))
    }

    override fun clear(document: String) {
        defaults.removeObjectForKey(sellerKey(document))
        defaults.removeObjectForKey(jsonKey(document))
    }

    private fun sellerKey(document: String) = "brand_${document}_seller_id"
    private fun jsonKey(document: String) = "brand_${document}_json"
}
