package com.together.newverse.data.ui

import com.together.newverse.data.brand.DocumentSync
import com.together.newverse.domain.config.SellerConfig
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.repository.BrandCache
import com.together.newverse.domain.repository.ScreenSpecRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf

/**
 * The home the seller composed, for the buy app: live first, then the last usable
 * copy on this device, then nothing, which the screen draws as its bundled home
 * (`ScreenSpec.orBundled`). A stored spec that is not usable is never taken and never
 * cached; a failed read keeps what is there. The seller is read once, at [start].
 * [sessions] is the signed-in user's id as it changes, see [DocumentSync.start].
 */
class HomeScreenSource(
    private val repository: ScreenSpecRepository,
    private val sellerConfig: SellerConfig,
    private val cache: BrandCache,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val sessions: Flow<String?> = flowOf(null),
) {
    private val current = MutableStateFlow<ScreenSpec?>(null)

    /** Null until the seller has a usable home; the screen then draws its own. */
    val spec: StateFlow<ScreenSpec?> = current.asStateFlow()

    private var job: Job? = null

    /** Idempotent. */
    fun start() {
        if (job != null) return
        job = DocumentSync(
            document = CACHE_KEY,
            observe = { sellerId -> repository.observe(sellerId, ScreenSpec.HOME) },
            serializer = ScreenSpec.serializer(),
            // Removed: no spec, so the screen's own bundled home.
            bundled = { ScreenSpec(sections = emptyList()) },
            usable = ScreenSpec::isUsable,
            cache = cache,
            apply = { current.value = it.takeIf(ScreenSpec::isUsable) },
        ).start(sellerConfig.sellerId, scope, sessions)
    }

    private companion object {
        const val CACHE_KEY = "ui-home"
    }
}
