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
 * Or replay an RTDB export copied into the app's files (doc/guides/testing.md):
 *
 *   --es backend fake --es snapshot humus.json [--es user <uid>]
 *
 * Either may add `--es brand <id>` to start on another bundled brand pack
 * (debug builds carry every pack under brands/).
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
        snapshot = intent?.getStringExtra("snapshot")?.let { name -> readSnapshot(name)?.let { name to it } },
        user = intent?.getStringExtra("user"),
        brand = intent?.getStringExtra("brand"),
    ) ?: return
    loadKoinModules(module)
}

/** The export [name] from the app's files folder, or null (logged) when it is not there. */
private fun Activity.readSnapshot(name: String): String? {
    val file = java.io.File(filesDir, name)
    if (!file.isFile) {
        Log.e("FakeBackend") { "snapshot ${file.path} not found; copy it with adb shell run-as" }
        return null
    }
    return file.readText()
}
