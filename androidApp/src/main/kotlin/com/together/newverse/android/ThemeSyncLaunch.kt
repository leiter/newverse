package com.together.newverse.android

import com.together.newverse.data.theme.ThemeSync
import org.koin.core.context.GlobalContext

/**
 * Starts following the seller's theme document. Called by the launchers after the
 * backend is chosen, so fake mode syncs from the fake. Idempotent.
 */
internal fun startThemeSync() {
    GlobalContext.get().get<ThemeSync>().start()
}
