package com.together.newverse.data.brand

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * No app code names a brand: which brand a build is lives in its pack under
 * `brands/`, and the app reads it through `BundledBrands`. A name written out in
 * code or in a string resource is a place a second brand would have to edit.
 *
 * Checks every pack's id and display name, case-insensitively, in the shared
 * module's app source sets (Kotlin, Swift and resources). Tests may name brands.
 */
class BrandNameGuardTest {

    private fun repoRoot(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "brands").isDirectory }

    private val names: List<String> by lazy {
        File(repoRoot(), "brands").listFiles().orEmpty()
            .map { File(it, "brand.json") }
            .filter { it.isFile }
            .flatMap { file ->
                val brand = Json.parseToJsonElement(file.readText()).jsonObject
                listOf(
                    brand.getValue("id").jsonPrimitive.content,
                    brand.getValue("identity").jsonObject.getValue("displayName").jsonPrimitive.content,
                )
            }
    }

    @Test
    fun thereArePacksToCheck() {
        assertTrue(names.size >= 4, "brand names found: $names")
    }

    @Test
    fun noBrandIsNamedInAppCode() {
        val src = File(repoRoot(), "shared/src")
        val offenders = src.listFiles().orEmpty()
            .filter { it.isDirectory && !it.name.startsWith("test") && !it.name.endsWith("Test") }
            .flatMap { set ->
                set.walkTopDown()
                    .onEnter { it.name != "build" }
                    .filter { it.isFile && it.extension in setOf("kt", "swift", "xml") }
                    .mapNotNull { file ->
                        val text = file.readText()
                        names.firstOrNull { text.contains(it, ignoreCase = true) }
                            ?.let { "${file.relativeTo(src).invariantSeparatorsPath} names '$it'" }
                    }
                    .toList()
            }
        assertTrue(offenders.isEmpty(), "Brand named in app code (read it from BundledBrands):\n" + offenders.joinToString("\n"))
    }
}
