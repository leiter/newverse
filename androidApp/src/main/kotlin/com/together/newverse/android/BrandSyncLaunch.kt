package com.together.newverse.android

import com.together.newverse.data.brand.BrandSync
import org.koin.core.context.GlobalContext

/**
 * Starts following the seller's brand (theme, identity). Called by the launchers
 * after the backend is chosen, so fake mode syncs from the fake. Idempotent.
 */
internal fun startBrandSync() {
    GlobalContext.get().get<BrandSync>().start()
}
