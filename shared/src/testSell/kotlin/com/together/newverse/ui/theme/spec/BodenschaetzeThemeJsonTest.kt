package com.together.newverse.ui.theme.spec

import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `firebase/brand/bodenschaetze.theme.json` is [BodenschaetzeTheme], written out:
 * the document pushed to `brand/{sellerId}/theme`. The Kotlin value is the source;
 * this keeps the file in step with it.
 *
 *   ./gradlew :shared:testSellDebugUnitTest --tests '*BodenschaetzeThemeJson*' -Dtheme.write=true
 *
 * rewrites the file; without the flag a stale file fails the build.
 */
class BodenschaetzeThemeJsonTest {

    private val json = Json {
        prettyPrint = true
        // Written in full, so the stored document says what it means without
        // relying on this app's defaults.
        encodeDefaults = true
    }

    private fun repoRoot(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "firebase").isDirectory }

    private val file get() = File(repoRoot(), "firebase/brand/bodenschaetze.theme.json")

    @Test
    fun fileIsCurrent() {
        val expected = json.encodeToString(ThemeSpec.serializer(), BodenschaetzeTheme) + "\n"
        if (System.getProperty("theme.write") == "true") {
            file.parentFile.mkdirs()
            file.writeText(expected)
        }
        assertTrue(file.isFile, "missing ${file.path}: run with -Dtheme.write=true")
        assertEquals(expected, file.readText(), "stale ${file.path}: run with -Dtheme.write=true")
    }

    @Test
    fun fileRoundTrips() {
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(ThemeSpec.serializer(), file.readText())
        assertEquals(BodenschaetzeTheme, decoded)
    }
}
