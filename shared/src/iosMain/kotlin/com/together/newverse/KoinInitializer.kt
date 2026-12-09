package com.together.newverse

import com.together.newverse.di.flavorAppModule
import com.together.newverse.di.iosDomainModule
import com.together.newverse.di.selectFakeBackend
import com.together.newverse.util.initializeImageLoader
import coil3.PlatformContext
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import com.together.newverse.data.theme.ThemeSync
import org.koin.mp.KoinPlatform
import platform.Foundation.NSProcessInfo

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
        //   xcrun simctl launch <udid> com.together.buy -backend fake -scenario sample
        // Loaded last, so its bindings replace the Firebase ones.
        selectFakeBackend(launchArgument("-backend"), launchArgument("-scenario"))?.let { modules(it) }
    }
    // Follow the seller's theme document; after startKoin, so fake mode syncs from the fake.
    KoinPlatform.getKoin().get<ThemeSync>().start()
}

/** The value after [name] in the process's launch arguments, or null. */
private fun launchArgument(name: String): String? {
    val args = NSProcessInfo.processInfo.arguments.map { it.toString() }
    val at = args.indexOf(name)
    return if (at >= 0) args.getOrNull(at + 1) else null
}

// Helper for SwiftUI
fun doInitKoin() = initKoin()
