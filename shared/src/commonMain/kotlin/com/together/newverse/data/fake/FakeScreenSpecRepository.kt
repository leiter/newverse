package com.together.newverse.data.fake

import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.repository.ScreenSpecRepository
import com.together.newverse.domain.repository.StoredDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Fake ScreenSpecRepository: the stored screens, by id, are whatever [screens] holds. */
class FakeScreenSpecRepository : ScreenSpecRepository {

    val screens = MutableStateFlow<Map<String, StoredDocument<ScreenSpec>>>(emptyMap())

    /** When set, every read fails with it; [writeFailure] the same for writes. */
    var failure: Exception? = null
    var writeFailure: Exception? = null

    override fun observe(sellerId: String, screenId: String): Flow<StoredDocument<ScreenSpec>> =
        failure?.let { e -> flow { throw e } } ?: screens.map { it[screenId] ?: StoredDocument.None }

    override suspend fun save(sellerId: String, spec: ScreenSpec): Result<Unit> =
        write { screens.value = screens.value + (spec.id to StoredDocument.Found(spec)) }

    override suspend fun remove(sellerId: String, screenId: String): Result<Unit> =
        write { screens.value = screens.value - screenId }

    private fun write(block: () -> Unit): Result<Unit> =
        writeFailure?.let { Result.failure(it) } ?: Result.success(block())
}
