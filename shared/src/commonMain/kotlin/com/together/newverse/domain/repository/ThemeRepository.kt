package com.together.newverse.domain.repository

import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow

/** What is stored as a seller's theme document. */
sealed interface StoredTheme {
    /** No document: the app uses its bundled theme. */
    data object None : StoredTheme

    /** A document that decoded. Whether it *resolves* (contrast, references) is checked by the caller. */
    data class Found(val spec: ThemeSpec) : StoredTheme

    /** Something is there but is no theme document this app can read. */
    data class Unreadable(val reason: String) : StoredTheme
}

/**
 * A seller's theme document, `brand/{sellerId}/theme` (doc/guides/theme.md,
 * doc/plans/humus-branch.md Phase 1).
 */
interface ThemeRepository {
    /** The stored document, live. Errors (e.g. permission) end the flow with an exception. */
    fun observeTheme(sellerId: String): Flow<StoredTheme>
}

/** The last theme that resolved, kept on the device for the next cold start. */
interface ThemeCache {
    /** The cached document's JSON, if it was stored for [sellerId]. */
    fun load(sellerId: String): String?

    fun save(sellerId: String, json: String)

    fun clear()
}
