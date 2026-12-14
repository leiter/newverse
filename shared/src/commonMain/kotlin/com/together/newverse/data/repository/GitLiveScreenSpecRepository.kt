package com.together.newverse.data.repository

import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.data.firebase.DbRoot
import com.together.newverse.data.firebase.setValueAt
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.repository.ScreenSpecRepository
import com.together.newverse.domain.repository.StoredDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** `ui/{sellerId}/{screenId}`, read and written as the brand documents are ([BrandNodes]). */
class GitLiveScreenSpecRepository : ScreenSpecRepository {

    override fun observe(sellerId: String, screenId: String): Flow<StoredDocument<ScreenSpec>> {
        if (sellerId.isEmpty()) return flowOf(StoredDocument.None)
        return node(sellerId, screenId).valueEvents
            // Asked before reading, as for the brand: on iOS a missing node's value is
            // NSNull, which would read as unreadable and never fall back.
            .map { snapshot ->
                if (!snapshot.exists) StoredDocument.None
                else BrandNodes.fromValue(snapshot.value, ScreenSpec.serializer())
            }
    }

    override suspend fun save(sellerId: String, spec: ScreenSpec): Result<Unit> =
        // setValueAt, not setValue: `showHero` and `active` must arrive as booleans, and
        // from iOS a plain setValue stores 0 and 1, which the rules refuse.
        write(sellerId) { setValueAt("ui/$sellerId/${spec.id}", BrandNodes.toValue(spec, ScreenSpec.serializer())) }

    override suspend fun remove(sellerId: String, screenId: String): Result<Unit> =
        write(sellerId) { node(sellerId, screenId).removeValue() }

    private fun node(sellerId: String, screenId: String) = DbRoot.reference("ui").child(sellerId).child(screenId)

    private suspend fun write(sellerId: String, block: suspend () -> Unit): Result<Unit> {
        if (sellerId.isEmpty()) return Result.failure(IllegalStateException("no seller"))
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
