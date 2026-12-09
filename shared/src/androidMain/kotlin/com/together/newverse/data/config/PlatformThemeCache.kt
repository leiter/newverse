package com.together.newverse.data.config

import android.content.Context
import androidx.core.content.edit
import com.together.newverse.domain.repository.ThemeCache

/** The last theme that resolved, in SharedPreferences, for the next cold start. */
class PlatformThemeCache(private val context: Context) : ThemeCache {

    private val prefs get() = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    override fun load(sellerId: String): String? =
        prefs.takeIf { it.getString(KEY_SELLER, null) == sellerId }?.getString(KEY_JSON, null)

    override fun save(sellerId: String, json: String) {
        prefs.edit { putString(KEY_SELLER, sellerId).putString(KEY_JSON, json) }
    }

    override fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS_FILE = "newverse_theme"
        const val KEY_SELLER = "seller_id"
        const val KEY_JSON = "theme_json"
    }
}
