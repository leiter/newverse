package com.together.newverse.data.repository

import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.data.firebase.DbRoot
import com.together.newverse.domain.repository.BrandRepository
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
