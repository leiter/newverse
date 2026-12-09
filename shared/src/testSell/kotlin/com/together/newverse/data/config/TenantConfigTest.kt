package com.together.newverse.data.config

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The seller ids live in one place, `shared/build.gradle.kts`, and reach the app
 * through BuildKonfig ([TenantConfig]) or the Android BuildConfig. A second copy
 * is how a release build once pointed at the dev seller and showed an empty
 * catalogue (2026-10-08).
 */
class TenantConfigTest {

    @Test
    fun aDebugBuildIsBoundToTheDevSeller() {
        assertEquals(TenantConfig.devSellerId, defaultSellerId)
    }

    @Test
    fun noSellerIdIsWrittenOutInAppCode() {
        val ids = listOf(TenantConfig.devSellerId, TenantConfig.prodSellerId)
        val shared = listOf(File("src"), File("shared/src")).first { it.isDirectory }
        val android = listOf(File("../androidApp/src"), File("androidApp/src")).firstOrNull { it.isDirectory }
        val ios = listOf(File("../iosApp"), File("iosApp")).firstOrNull { it.isDirectory }

        val offenders = listOfNotNull(shared, android, ios).flatMap { root ->
            root.walkTopDown()
                .onEnter { it.name != "build" && it.name != "Pods" }
                .filter { it.isFile && it.extension in setOf("kt", "swift") }
                .filter { file ->
                    val set = file.relativeTo(root).invariantSeparatorsPath.substringBefore('/')
                    // App code only; tests may name the ids they test against.
                    !set.startsWith("test") && !set.endsWith("Test") && set != "androidTest"
                }
                .filter { file -> ids.any { it in file.readText() } }
                .map { it.path }
                .toList()
        }
        assertTrue(offenders.isEmpty(), "Seller ids written out (use TenantConfig / SellerConfig): $offenders")
    }
}
