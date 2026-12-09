package com.together.newverse.data.config

import kotlin.native.Platform

// iOS has no BuildConfig, so this keys off the same debug/release distinction that
// `copy-firebase-plist.sh` uses to choose the GoogleService-Info plist. The two must
// agree: a Release binary reads the production project and needs the production seller.
@OptIn(kotlin.experimental.ExperimentalNativeApi::class)
actual val defaultSellerId: String =
    if (Platform.isDebugBinary) TenantConfig.devSellerId else TenantConfig.prodSellerId
