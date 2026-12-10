package com.together.newverse.data.repository

import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.data.firebase.DbRoot
import com.together.newverse.domain.repository.BrandDocument
import com.together.newverse.domain.repository.BrandRepository
import dev.gitlive.firebase.database.DatabaseReference
import kotlinx.coroutines.CancellationException
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer

class GitLiveBrandRepository : BrandRepository {

    override fun observeTheme(sellerId: String): Flow<StoredDocument<ThemeSpec>> =
        observe(sellerId, "theme", ThemeSpec.serializer())

    override fun observeIdentity(sellerId: String): Flow<StoredDocument<BrandIdentity>> =
        observe(sellerId, "identity", BrandIdentity.serializer())

    override suspend fun saveTheme(sellerId: String, theme: ThemeSpec): Result<Unit> =
        write(sellerId, BrandDocument.THEME) { it.setValue(BrandNodes.toValue(theme, ThemeSpec.serializer())) }

    override suspend fun saveIdentity(sellerId: String, identity: BrandIdentity): Result<Unit> =
        write(sellerId, BrandDocument.IDENTITY) { it.setValue(BrandNodes.toValue(identity, BrandIdentity.serializer())) }

    override suspend fun remove(sellerId: String, document: BrandDocument): Result<Unit> =
        write(sellerId, document) { it.removeValue() }

    private suspend fun write(
        sellerId: String,
        document: BrandDocument,
        block: suspend (DatabaseReference) -> Unit,
    ): Result<Unit> {
        if (sellerId.isEmpty()) return Result.failure(IllegalStateException("no seller"))
        return try {
            block(DbRoot.reference("brand").child(sellerId).child(document.key))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun <T> observe(sellerId: String, document: String, serializer: KSerializer<T>): Flow<StoredDocument<T>> {
        if (sellerId.isEmpty()) return flowOf(StoredDocument.None)
        return DbRoot.reference("brand").child(sellerId).child(document).valueEvents
            // Ask whether the node exists before reading it: on iOS a missing node's
            // value is NSNull, not null, and would read as an unreadable document, so
            // a removed brand would never fall back to the bundled one.
            .map { snapshot ->
                if (!snapshot.exists) StoredDocument.None
                else BrandNodes.fromValue(snapshot.value, serializer)
            }
    }
}
