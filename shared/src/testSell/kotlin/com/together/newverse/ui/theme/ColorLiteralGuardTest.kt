package com.together.newverse.ui.theme

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every colour comes from the theme document (doc/guides/theme.md), so a seller's
 * theme recolours the whole app. This fails on a colour literal anywhere else in
 * the app's code: `Color(0x…)`, or a named Compose colour that is not black,
 * white or transparent.
 */
class ColorLiteralGuardTest {

    /** Folders allowed to hold literals, below each `*Main/kotlin/com/together/newverse/`. */
    private val allowedFolders = listOf(
        "ui/theme/spec/",   // the bundled theme document itself
        "ui/debug/",        // fake-mode marker, deliberately outside any theme
    )

    /** Single files, each with the reason. */
    private val allowedFiles = setOf(
        // Google's red on the sign-in placeholder: a third-party brand mark, not ours to theme.
        "commonMain/kotlin/com/together/newverse/ui/screens/common/ForcedLoginScreen.kt",
    )

    private val literal = Regex("""Color\(0x|Color\.(Red|Green|Blue|Yellow|Cyan|Magenta|Gray|DarkGray|LightGray)\b""")

    @Test
    fun noColourLiteralOutsideTheTheme() {
        val shared = listOf(File("src"), File("shared/src")).first { it.isDirectory }
        val android = listOf(File("../androidApp/src"), File("androidApp/src")).firstOrNull { it.isDirectory }
        val roots = listOfNotNull(shared to "shared/src", android?.let { it to "androidApp/src" })

        val offenders = roots.flatMap { (root, label) ->
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { it.relativeTo(root).invariantSeparatorsPath to it }
                // App code only: no tests, no previews, and not the dead web target.
                .filter { (path, _) ->
                    val set = path.substringBefore('/')
                    (set.endsWith("Main") || set in setOf("main", "buy", "sell")) && set != "jsMain"
                }
                .filter { (path, _) -> path !in allowedFiles }
                .filter { (path, _) -> allowedFolders.none { "/com/together/newverse/$it" in "/$path" } }
                .filter { (path, _) -> "/preview/" !in path }
                .filter { (_, file) ->
                    file.readLines().any { line ->
                        val code = line.trimStart()
                        !code.startsWith("*") && !code.startsWith("//") && literal.containsMatchIn(code)
                    }
                }
                .map { "$label/${it.first}" }
                .toList()
        }
        assertTrue(offenders.isEmpty(), "Colour literals outside the theme document in: $offenders")
    }
}
