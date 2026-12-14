package com.together.newverse.domain.repository

import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** What is stored as one brand document (theme, identity). */
sealed interface StoredDocument<out T> {
    /** No document: the app uses its bundled one. */
    data object None : StoredDocument<Nothing>

    /** A document that decoded. Whether it is usable is checked by the caller. */
    data class Found<T>(val value: T) : StoredDocument<T>

    /** Something is there but it is no document this app can read. */
    data class Unreadable(val reason: String) : StoredDocument<Nothing>
}

/** A stored document an editor cannot start from, see [valueToEdit]. */
class UnreadableDocumentException(reason: String) : Exception(reason)

/**
 * The document an editor starts from: null when none is stored. Throws when the read
 * fails or what is there cannot be read ([UnreadableDocumentException]), because an
 * editor that took either for "nothing stored" would save over it.
 */
suspend fun <T> Flow<StoredDocument<T>>.valueToEdit(): T? = when (val stored = first()) {
    StoredDocument.None -> null
    is StoredDocument.Found -> stored.value
    is StoredDocument.Unreadable -> throw UnreadableDocumentException(stored.reason)
}

/** The two brand documents, by their node name under `brand/{sellerId}`. */
enum class BrandDocument(val key: String) { THEME("theme"), IDENTITY("identity") }

/**
 * A seller's brand, `brand/{sellerId}` (doc/guides/whitelabel.md): the theme and the
 * identity, each its own document. Each flow ends with an exception on a failed
 * read (e.g. permission). Only the seller may write their own brand; the writes
 * report a refusal as a failure.
 */
interface BrandRepository {
    fun observeTheme(sellerId: String): Flow<StoredDocument<ThemeSpec>>

    fun observeIdentity(sellerId: String): Flow<StoredDocument<BrandIdentity>>

    suspend fun saveTheme(sellerId: String, theme: ThemeSpec): Result<Unit>

    suspend fun saveIdentity(sellerId: String, identity: BrandIdentity): Result<Unit>

    /** Removes [document], which brings back the bundled one. */
    suspend fun remove(sellerId: String, document: BrandDocument): Result<Unit>
}

/** The last usable copy of each brand document, kept on the device for the next cold start. */
interface BrandCache {
    /** The cached JSON of [document] ("theme", "identity"), if it was stored for [sellerId]. */
    fun load(sellerId: String, document: String): String?

    fun save(sellerId: String, document: String, json: String)

    fun clear(document: String)
}
