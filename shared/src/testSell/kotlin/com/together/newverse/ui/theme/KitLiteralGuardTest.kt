package com.together.newverse.ui.theme

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Kit components take their sizes and shapes from the theme (`AppTheme.dimens`), so
 * a seller's theme can change them (doc/plans/humus-branch.md, rule 1). This fails
 * on a `N.dp`, or a shape with a number in it (`RoundedCornerShape(12`), in `ui/kit`.
 */
class KitLiteralGuardTest {

    /** Files not yet converted, each with the reason. */
    private val notYet = mapOf(
        // Moved in as it was; its amount controls become QuantityStepper, then it is tokenised.
        "ProductHero.kt" to "first-wave QuantityStepper",
    )

    private val literal = Regex("""\b\d+(\.\d+)?\.dp\b|CornerShape\(\s*\d""")

    @Test
    fun noSizeOrShapeLiteralInTheKit() {
        val kit = listOf(File("src"), File("shared/src")).first { it.isDirectory }
            .resolve("commonMain/kotlin/com/together/newverse/ui/kit")
        assertTrue(kit.isDirectory, "kit folder not found at $kit")
        val offenders = kit.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in notYet }
            .flatMap { f ->
                f.readLines().withIndex()
                    .filter { (_, l) -> val c = l.trimStart(); !c.startsWith("*") && !c.startsWith("//") && literal.containsMatchIn(c) }
                    .map { (i, l) -> "${f.name}:${i + 1}: ${l.trim()}" }
            }.toList()
        assertTrue(offenders.isEmpty(), "Size or shape literals in the kit:\n" + offenders.joinToString("\n"))
    }
}
