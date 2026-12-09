package com.together.newverse.data.firebase

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every database access has to go through [DbRoot], or a build working in a copy of
 * the tree (`/humus`) silently reads and writes the real one. This fails on any
 * `Firebase.database` use outside the places allowed to touch it directly.
 */
class DbRootGuardTest {

    private val allowed = setOf(
        "commonMain/kotlin/com/together/newverse/data/firebase/DbRoot.kt",
        // Native writes; they prefix through DbRoot.path.
        "iosMain/kotlin/com/together/newverse/data/firebase/FirebaseWrites.ios.kt",
        // Only logs the database it initialised.
        "commonMain/kotlin/com/together/newverse/data/firebase/GitLiveFirebaseInit.kt",
    )

    @Test
    fun nothingBypassesDbRoot() {
        val src = listOf(File("src"), File("shared/src")).first { it.isDirectory }
        val offenders = src.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(src).invariantSeparatorsPath to it }
            .filter { (path, _) -> path.substringBefore('/').endsWith("Main") }
            .filter { (path, _) -> path !in allowed && !path.startsWith("jsMain/") }
            .filter { (_, file) ->
                file.readLines().any { line ->
                    val code = line.trimStart()
                    !code.startsWith("*") && !code.startsWith("//") && code.contains("Firebase.database")
                }
            }
            .map { it.first }
            .toList()
        assertTrue(offenders.isEmpty(), "Use DbRoot instead of Firebase.database in: $offenders")
    }
}
