package com.together.newverse.data.fake

import com.together.newverse.domain.repository.BrandCache
import com.together.newverse.domain.repository.BrandDocument
import com.together.newverse.domain.repository.BrandRepository
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/** Fake BrandRepository: the stored documents are whatever [theme] and [identity] hold. */
class FakeBrandRepository : BrandRepository {

    val theme = MutableStateFlow<StoredDocument<ThemeSpec>>(StoredDocument.None)
    val identity = MutableStateFlow<StoredDocument<BrandIdentity>>(StoredDocument.None)

    /** When set, every read fails with it, as a denied read would. */
    var failure: Exception? = null

    override fun observeTheme(sellerId: String): Flow<StoredDocument<ThemeSpec>> = orFail(theme)

    override fun observeIdentity(sellerId: String): Flow<StoredDocument<BrandIdentity>> = orFail(identity)

    /** When set, every write fails with it, as a refused write would. */
    var writeFailure: Exception? = null

    override suspend fun saveTheme(sellerId: String, theme: ThemeSpec): Result<Unit> =
        write { this.theme.value = StoredDocument.Found(theme) }

    override suspend fun saveIdentity(sellerId: String, identity: BrandIdentity): Result<Unit> =
        write { this.identity.value = StoredDocument.Found(identity) }

    override suspend fun remove(sellerId: String, document: BrandDocument): Result<Unit> = write {
        when (document) {
            BrandDocument.THEME -> theme.value = StoredDocument.None
            BrandDocument.IDENTITY -> identity.value = StoredDocument.None
        }
    }

    private fun write(block: () -> Unit): Result<Unit> =
        writeFailure?.let { Result.failure(it) } ?: Result.success(block())

    private fun <T> orFail(source: Flow<T>): Flow<T> = failure?.let { e -> flow { throw e } } ?: source
}

/** BrandCache in memory. In fake mode it keeps fake documents out of the device's real cache. */
class InMemoryBrandCache : BrandCache {
    private val entries = mutableMapOf<String, Pair<String, String>>()

    override fun load(sellerId: String, document: String): String? =
        entries[document]?.takeIf { it.first == sellerId }?.second

    override fun save(sellerId: String, document: String, json: String) {
        entries[document] = sellerId to json
    }

    override fun clear(document: String) {
        entries.remove(document)
    }
}
