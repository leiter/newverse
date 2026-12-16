package com.together.newverse

import com.together.newverse.di.flavorAppModule
import com.together.newverse.di.iosDomainModule
import com.together.newverse.di.selectFakeBackend
import com.together.newverse.util.initializeImageLoader
import coil3.PlatformContext
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import com.together.newverse.data.brand.BrandSync
import org.koin.mp.KoinPlatform
import platform.Foundation.NSProcessInfo
import platform.Foundation.create

/**
 * Initialize Koin for iOS
 * This is called from SwiftUI when the app starts
 */
fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    // Configure Coil ImageLoader with caching
    initializeImageLoader(PlatformContext.INSTANCE)

    startKoin {
        appDeclaration()
        // Platform domain module first, flavour module second: a later definition
        // wins, and the buy flavour replaces SellerConfig with the buyer's own.
        modules(iosDomainModule, flavorAppModule)
        // Fake mode, debug builds only (doc/plans/humus-branch.md, Phase 0b):
        //   xcrun simctl launch <udid> com.together.buy -backend fake -scenario sample [-brand <id>]
        // Loaded last, so its bindings replace the Firebase ones.
        selectFakeBackend(
            backend = launchArgument("-backend"),
            scenario = launchArgument("-scenario"),
            fault = launchArgument("-fault"),
            snapshot = launchArgument("-snapshot")?.let { name -> readSnapshot(name)?.let { name to it } },
            user = launchArgument("-user"),
            brand = launchArgument("-brand"),
        )?.let { modules(it) }
    }
    // Follow the seller's brand; after startKoin, so fake mode syncs from the fake.
    KoinPlatform.getKoin().get<BrandSync>().start()
}

/** The value after [name] in the process's launch arguments, or null. */
private fun launchArgument(name: String): String? {
    val args = NSProcessInfo.processInfo.arguments.map { it.toString() }
    val at = args.indexOf(name)
    return if (at >= 0) args.getOrNull(at + 1) else null
}

// Helper for SwiftUI
fun doInitKoin() = initKoin()

/** The export [name] from the app's Documents folder, or null (logged) when it is not there. */
@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
private fun readSnapshot(name: String): String? {
    val documents = platform.Foundation.NSSearchPathForDirectoriesInDomains(
        platform.Foundation.NSDocumentDirectory, platform.Foundation.NSUserDomainMask, true,
    ).firstOrNull() as? String ?: return null
    val path = "$documents/$name"
    val text = platform.Foundation.NSString.create(
        contentsOfFile = path, encoding = platform.Foundation.NSUTF8StringEncoding, error = null,
    )?.toString()
    if (text == null) com.together.newverse.util.Log.e("FakeBackend") { "snapshot $path not found" }
    return text
}
