package com.together.newverse.domain.repository

import com.together.newverse.domain.model.ScreenSpec
import kotlinx.coroutines.flow.Flow

/**
 * The screens a seller composes for the buy app, `ui/{sellerId}/{screenId}`
 * (domain/model/ScreenSpec.kt). Readable by every signed-in user, written only by the
 * seller. The flow ends with an exception on a failed read; writes report a refusal
 * as a failure.
 */
interface ScreenSpecRepository {
    fun observe(sellerId: String, screenId: String): Flow<StoredDocument<ScreenSpec>>

    suspend fun save(sellerId: String, spec: ScreenSpec): Result<Unit>

    /** Removes the screen, which brings back the bundled one. */
    suspend fun remove(sellerId: String, screenId: String): Result<Unit>
}
