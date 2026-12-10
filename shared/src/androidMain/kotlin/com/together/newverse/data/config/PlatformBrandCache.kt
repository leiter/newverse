package com.together.newverse.data.config

import android.content.Context
import androidx.core.content.edit
import com.together.newverse.domain.repository.BrandCache

/** The last usable brand documents, in SharedPreferences, for the next cold start. */
class PlatformBrandCache(private val context: Context) : BrandCache {

    private val prefs get() = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    override fun load(sellerId: String, document: String): String? =
        prefs.takeIf { it.getString(sellerKey(document), null) == sellerId }?.getString(jsonKey(document), null)

    override fun save(sellerId: String, document: String, json: String) {
        prefs.edit { putString(sellerKey(document), sellerId).putString(jsonKey(document), json) }
    }

    override fun clear(document: String) {
        prefs.edit { remove(sellerKey(document)).remove(jsonKey(document)) }
    }

    private fun sellerKey(document: String) = "${document}_seller_id"
    private fun jsonKey(document: String) = "${document}_json"

    private companion object {
        const val PREFS_FILE = "newverse_brand"
    }
}
