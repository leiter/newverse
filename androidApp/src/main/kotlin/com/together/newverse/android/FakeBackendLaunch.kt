package com.together.newverse.android

import android.app.Activity
import com.together.newverse.di.selectFakeBackend
import com.together.newverse.util.Log
import org.koin.core.context.loadKoinModules

private var launchHandled = false

/**
 * Picks the backend from the launch intent, debug builds only
 * (doc/plans/humus-branch.md, Phase 0b):
 *
 *   adb shell am start -S -n com.together.sell/com.together.newverse.android.SellMainActivity \
 *       --es backend fake --es scenario sample [--es fault orders:denied,articles:slow]
 *
 * Decided once per process, on the first launch, before any screen resolves a
 * repository. A later intent cannot switch a running process, hence `-S` (stop the
 * app first).
 */
internal fun Activity.selectBackendFromLaunch() {
    if (launchHandled) {
        if (intent?.getStringExtra("backend") != null) {
            Log.w("FakeBackend") { "backend extra ignored: the process already runs; launch with am start -S" }
        }
        return
    }
    launchHandled = true
    val module = selectFakeBackend(
        backend = intent?.getStringExtra("backend"),
        scenario = intent?.getStringExtra("scenario"),
        fault = intent?.getStringExtra("fault"),
    ) ?: return
    loadKoinModules(module)
}
