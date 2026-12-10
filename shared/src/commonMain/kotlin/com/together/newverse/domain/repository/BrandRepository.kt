package com.together.newverse.domain.repository

import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow

/** What is stored as one brand document (theme, identity). */
sealed interface StoredDocument<out T> {
    /** No document: the app uses its bundled one. */
    data object None : StoredDocument<Nothing>

    /** A document that decoded. Whether it is usable is checked by the caller. */
    data class Found<T>(val value: T) : StoredDocument<T>

    /** Something is there but it is no document this app can read. */
    data class Unreadable(val reason: String) : StoredDocument<Nothing>
}

/**
 * A seller's brand, `brand/{sellerId}` (doc/guides/whitelabel.md): the theme and the
 * identity, each its own document. Each flow ends with an exception on a failed
 * read (e.g. permission).
 */
interface BrandRepository {
    fun observeTheme(sellerId: String): Flow<StoredDocument<ThemeSpec>>

    fun observeIdentity(sellerId: String): Flow<StoredDocument<BrandIdentity>>
}

/** The last usable copy of each brand document, kept on the device for the next cold start. */
interface BrandCache {
    /** The cached JSON of [document] ("theme", "identity"), if it was stored for [sellerId]. */
    fun load(sellerId: String, document: String): String?

    fun save(sellerId: String, document: String, json: String)

    fun clear(document: String)
}
