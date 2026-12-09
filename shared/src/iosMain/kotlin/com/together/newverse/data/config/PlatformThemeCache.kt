package com.together.newverse.data.config

import com.together.newverse.domain.repository.ThemeCache
import platform.Foundation.NSUserDefaults

/** The last theme that resolved, in NSUserDefaults, for the next cold start. */
class PlatformThemeCache : ThemeCache {

    private val defaults = NSUserDefaults.standardUserDefaults

    override fun load(sellerId: String): String? =
        if (defaults.stringForKey(KEY_SELLER) == sellerId) defaults.stringForKey(KEY_JSON) else null

    override fun save(sellerId: String, json: String) {
        defaults.setObject(sellerId, forKey = KEY_SELLER)
        defaults.setObject(json, forKey = KEY_JSON)
    }

    override fun clear() {
        defaults.removeObjectForKey(KEY_SELLER)
        defaults.removeObjectForKey(KEY_JSON)
    }

    private companion object {
        const val KEY_SELLER = "theme_seller_id"
        const val KEY_JSON = "theme_json"
    }
}
