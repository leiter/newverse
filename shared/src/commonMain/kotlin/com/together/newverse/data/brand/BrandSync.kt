package com.together.newverse.data.brand

import com.together.newverse.data.firebase.BrandNodes
import com.together.newverse.domain.config.SellerConfig
import com.together.newverse.domain.repository.BrandCache
import com.together.newverse.domain.repository.BrandRepository
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.brand.problemsOf
import com.together.newverse.ui.theme.spec.ThemeResolution
import com.together.newverse.ui.theme.spec.ThemeSpec
import com.together.newverse.ui.theme.spec.resolveTheme
import com.together.newverse.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer

/**
 * The brand the app is drawn with right now. `NewverseTheme` reads both; [BrandSync]
 * writes them. They start as the bundled brand, so previews, tests and the first
 * frame before any sync always have one.
 */
object ActiveBrand {
    private val currentTheme = MutableStateFlow(BundledBrands.active.theme)
    private val currentIdentity = MutableStateFlow(BundledBrands.active.identity)

    val theme: StateFlow<ThemeSpec> = currentTheme.asStateFlow()
    val identity: StateFlow<BrandIdentity> = currentIdentity.asStateFlow()

    internal fun setTheme(spec: ThemeSpec) { currentTheme.value = spec }
    internal fun setIdentity(identity: BrandIdentity) { currentIdentity.value = identity }
}

/** A theme is usable when it resolves in light and in dark. */
internal fun themeResolves(spec: ThemeSpec): Boolean =
    resolveTheme(spec, dark = false) is ThemeResolution.Valid &&
        resolveTheme(spec, dark = true) is ThemeResolution.Valid

/**
 * Keeps one brand document applied: live first, then the last usable copy on this
 * device, then the bundled one (doc/plans/humus-branch.md, Phases 1 and 2). A
 * document that is not [usable] is never applied and never cached; a failed or
 * unreadable read keeps whatever is applied.
 */
class DocumentSync<T>(
    private val document: String,
    private val observe: (sellerId: String) -> Flow<StoredDocument<T>>,
    private val serializer: KSerializer<T>,
    /** The bundled document, read each time it is needed: the debug brand switcher can change it. */
    private val bundled: () -> T,
    private val usable: (T) -> Boolean,
    private val cache: BrandCache,
    private val apply: (T) -> Unit,
) {
    /**
     * Applies the cached copy at once, then follows the stored one, subscribing anew
     * whenever [sessions] (the signed-in user's id) changes: the documents are readable
     * only when signed in, and a refused read ends its subscription for good.
     */
    fun start(sellerId: String, scope: CoroutineScope, sessions: Flow<String?> = flowOf(null)): Job {
        cache.load(sellerId, document)
            ?.let { BrandNodes.decode(it, serializer) }
            ?.takeIf(usable)
            ?.let { showingBundled = false; apply(it) }
        return scope.launch {
            sessions.distinctUntilChanged().collectLatest {
                observe(sellerId)
                    .catch { e -> Log.w(TAG) { "$document read failed, keeping the current one: ${e.message}" } }
                    .collect { stored -> take(sellerId, stored) }
            }
        }
    }

    /** True while nothing stored or cached is applied, so the bundled document is what shows. */
    private var showingBundled = true

    /** The bundled document changed (debug brand switcher): show it, unless a stored one is applied. */
    fun bundledChanged() {
        if (showingBundled) apply(bundled())
    }

    private fun take(sellerId: String, stored: StoredDocument<T>) {
        when (stored) {
            StoredDocument.None -> {
                showingBundled = true
                apply(bundled())
                cache.clear(document)
            }
            is StoredDocument.Found ->
                if (usable(stored.value)) {
                    showingBundled = false
                    apply(stored.value)
                    cache.save(sellerId, document, BrandNodes.encode(stored.value, serializer))
                } else {
                    Log.w(TAG) { "stored $document is not usable; not applied" }
                }
            is StoredDocument.Unreadable ->
                Log.w(TAG) { "stored $document is unreadable, keeping the current one: ${stored.reason}" }
        }
    }

    private companion object {
        const val TAG = "BrandSync"
    }
}

/**
 * Keeps [ActiveBrand] on the seller's brand documents. The seller is read once, at
 * [start]; a buyer who switches seller gets the new brand on the next launch.
 * [sessions] is the signed-in user's id as it changes, see [DocumentSync.start].
 */
class BrandSync(
    private val repository: BrandRepository,
    private val sellerConfig: SellerConfig,
    private val cache: BrandCache,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val applyTheme: (ThemeSpec) -> Unit = ActiveBrand::setTheme,
    private val applyIdentity: (BrandIdentity) -> Unit = ActiveBrand::setIdentity,
    private val sessions: Flow<String?> = flowOf(null),
) {
    private var jobs: List<Job>? = null

    /** Idempotent. */
    fun start() {
        if (jobs != null) return
        val sellerId = sellerConfig.sellerId
        val theme = DocumentSync(
            document = "theme",
            observe = repository::observeTheme,
            serializer = ThemeSpec.serializer(),
            bundled = { BundledBrands.current.value.theme },
            usable = ::themeResolves,
            cache = cache,
            apply = applyTheme,
        )
        val identity = DocumentSync(
            document = "identity",
            observe = repository::observeIdentity,
            serializer = BrandIdentity.serializer(),
            bundled = { BundledBrands.current.value.identity },
            usable = { problemsOf(it).isEmpty() },
            cache = cache,
            apply = applyIdentity,
        )
        jobs = listOf(
            theme.start(sellerId, scope, sessions),
            identity.start(sellerId, scope, sessions),
            // The debug brand switcher: a new bundled pack shows wherever nothing is stored.
            scope.launch {
                BundledBrands.current.drop(1).collect {
                    theme.bundledChanged()
                    identity.bundledChanged()
                }
            },
        )
    }
}
