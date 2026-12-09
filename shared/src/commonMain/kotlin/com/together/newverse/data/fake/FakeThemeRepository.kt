package com.together.newverse.data.fake

import com.together.newverse.domain.repository.StoredTheme
import com.together.newverse.domain.repository.ThemeCache
import com.together.newverse.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/** Fake ThemeRepository: the stored document is whatever [stored] holds. */
class FakeThemeRepository : ThemeRepository {

    val stored = MutableStateFlow<StoredTheme>(StoredTheme.None)

    /** When set, [observeTheme] fails with it, as a denied read would. */
    var failure: Exception? = null

    override fun observeTheme(sellerId: String): Flow<StoredTheme> =
        failure?.let { e -> flow { throw e } } ?: stored
}

/** ThemeCache in memory. In fake mode it keeps a fake theme out of the device's real cache. */
class InMemoryThemeCache : ThemeCache {
    private var entry: Pair<String, String>? = null

    override fun load(sellerId: String): String? = entry?.takeIf { it.first == sellerId }?.second

    override fun save(sellerId: String, json: String) {
        entry = sellerId to json
    }

    override fun clear() {
        entry = null
    }
}
