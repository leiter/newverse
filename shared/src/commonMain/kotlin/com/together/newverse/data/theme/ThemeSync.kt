package com.together.newverse.data.theme

import com.together.newverse.data.firebase.ThemeNodes
import com.together.newverse.domain.config.SellerConfig
import com.together.newverse.domain.repository.StoredTheme
import com.together.newverse.domain.repository.ThemeCache
import com.together.newverse.domain.repository.ThemeRepository
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import com.together.newverse.ui.theme.spec.ThemeResolution
import com.together.newverse.ui.theme.spec.ThemeSpec
import com.together.newverse.ui.theme.spec.resolveTheme
import com.together.newverse.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * The theme document the app is drawn with right now. `NewverseTheme` reads it;
 * [ThemeSync] writes it. Starts as the bundled theme, so previews, tests and the
 * first frame before any sync always have one.
 */
object ActiveTheme {
    private val current = MutableStateFlow(BodenschaetzeTheme)
    val spec: StateFlow<ThemeSpec> = current.asStateFlow()

    internal fun set(spec: ThemeSpec) {
        current.value = spec
    }
}

/**
 * Keeps [ActiveTheme] on the seller's stored theme: live first, then the last one
 * that resolved on this device, then the bundled one (doc/plans/humus-branch.md,
 * Phase 1). A document that does not resolve, in light or in dark, is never
 * applied and never cached.
 *
 * The seller is read once, at [start]. A buyer who switches seller gets the new
 * seller's theme on the next launch.
 */
class ThemeSync(
    private val repository: ThemeRepository,
    private val sellerConfig: SellerConfig,
    private val cache: ThemeCache,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val apply: (ThemeSpec) -> Unit = ActiveTheme::set,
) {
    private var job: Job? = null

    /** Applies the cached theme at once, then follows the stored one. Idempotent. */
    fun start() {
        if (job != null) return
        val sellerId = sellerConfig.sellerId
        cache.load(sellerId)?.let(ThemeNodes::decode)?.takeIf(::resolves)?.let(apply)
        job = scope.launch {
            repository.observeTheme(sellerId)
                // Keep whatever is applied: a failed read says nothing about the theme.
                .catch { e -> Log.w(TAG) { "theme read failed, keeping the current one: ${e.message}" } }
                .collect { stored -> take(sellerId, stored) }
        }
    }

    private fun take(sellerId: String, stored: StoredTheme) {
        when (stored) {
            StoredTheme.None -> {
                apply(BodenschaetzeTheme)
                cache.clear()
            }
            is StoredTheme.Found ->
                if (resolves(stored.spec)) {
                    apply(stored.spec)
                    cache.save(sellerId, ThemeNodes.encode(stored.spec))
                } else {
                    Log.w(TAG) { "stored theme '${stored.spec.id}' does not resolve; not applied" }
                }
            is StoredTheme.Unreadable ->
                Log.w(TAG) { "stored theme is unreadable, keeping the current one: ${stored.reason}" }
        }
    }

    private fun resolves(spec: ThemeSpec): Boolean =
        resolveTheme(spec, dark = false) is ThemeResolution.Valid &&
            resolveTheme(spec, dark = true) is ThemeResolution.Valid

    private companion object {
        const val TAG = "ThemeSync"
    }
}
