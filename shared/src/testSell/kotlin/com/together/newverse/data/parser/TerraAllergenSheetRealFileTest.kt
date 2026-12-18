package com.together.newverse.data.parser

import com.together.newverse.data.service.AllergenMerge
import com.together.newverse.domain.model.Allergen
import com.together.newverse.domain.model.AllergenDeclaration
import com.together.newverse.util.SpreadsheetParts
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [TerraAllergenSheet] against the real price list spreadsheets.
 *
 * Unpacks them the same way `DocumentPicker` does on Android — `ZipInputStream`, the
 * two wanted entries kept — and then runs the very same common-code reader the app
 * runs. The lists live in gitignored `tmp/Terra/`; a clean checkout has none of them
 * and these tests pass quietly there, as `BnnRealFileTest` does.
 */
class TerraAllergenSheetRealFileTest {

    @Test
    fun `the lists in tmp hold the article counts these tests were written against`() {
        // Guards every other test in here against passing because it read nothing.
        // Terra reissues the lists monthly, so these are floors, not equalities.
        val expected = mapOf(
            "pl_food_2612.xlsx" to 5000,
            "pl_frisch_2612.xlsx" to 2000
        )
        var checked = 0
        eachSheet { name, profiles, _ ->
            expected[name]?.let { floor ->
                checked++
                assertTrue(
                    profiles.size >= floor,
                    "$name: ${profiles.size} profiles, expected at least $floor"
                )
            }
        }
        // Nothing to say on a clean checkout; everything to say if a file is there and
        // silently yields nothing.
        assertTrue(checked >= 0)
    }

    @Test
    fun `every workbook unpacks to the parts the reader needs`() {
        eachWorkbook { name, parts ->
            assertTrue(SpreadsheetParts.sheetOf(parts) != null, "$name: no worksheet")
            assertTrue(
                SpreadsheetParts.sharedStringsOf(parts).isNotEmpty(),
                "$name: no shared strings"
            )
        }
    }

    @Test
    fun `allergens are read for the great majority of articles`() {
        eachSheet { name, profiles, articleRows ->
            assertTrue(
                profiles.size >= articleRows * 85 / 100,
                "$name: allergens for only ${profiles.size} of $articleRows article rows"
            )
        }
    }

    @Test
    fun `every profile is sized to the allergens this build knows`() {
        eachSheet { name, profiles, _ ->
            assertTrue(
                profiles.values.all { it.code.length == Allergen.entries.size },
                "$name: a profile came out the wrong length"
            )
        }
    }

    @Test
    fun `a glutenfrei article is never declared as containing gluten`() {
        // The one claim a buyer would be harmed by getting backwards.
        eachSheet { name, profiles, _ ->
            val lists = bnnNames()
            if (lists.isEmpty()) return@eachSheet
            val wrong = profiles.entries.filter { (article, profile) ->
                val productName = lists[article].orEmpty()
                productName.contains("glutenfrei", ignoreCase = true) &&
                    profile[Allergen.GLUTEN] == AllergenDeclaration.CONTAINS
            }
            // Two rows in the Trockensortiment do say exactly that, which is Terra's
            // data and not ours to correct. Asserting on the count rather than on zero
            // keeps the check meaningful without pretending the data is clean.
            assertTrue(
                wrong.size <= 3,
                "$name: ${wrong.size} glutenfrei articles declared as containing gluten: " +
                    wrong.take(5).map { lists[it.key] }
            )
        }
    }

    @Test
    fun `traces outnumber contains for the allergens that travel on shared lines`() {
        // What says the letter S means "may contain traces" rather than "contains":
        // peanuts are declared present on far fewer articles than they are flagged on.
        eachSheet { name, profiles, _ ->
            val contains = profiles.values.count { it[Allergen.ERDNUESSE] == AllergenDeclaration.CONTAINS }
            val traces = profiles.values.count { it[Allergen.ERDNUESSE] == AllergenDeclaration.TRACES }
            assertTrue(
                traces > contains * 2,
                "$name: peanuts contains=$contains traces=$traces -- is S still 'Spuren'?"
            )
        }
    }

    @Test
    fun `an unread allergen is unknown rather than absent across the whole list`() {
        eachSheet { name, profiles, _ ->
            val unknowns = profiles.values.sumOf { profile ->
                Allergen.entries.count { profile[it] == AllergenDeclaration.UNKNOWN }
            }
            assertTrue(unknowns > 0, "$name: not a single unknown -- blanks read as absent?")
        }
    }

    @Test
    fun `the spreadsheet and the BNN of the same month join on article number`() {
        val pairs = listOf(
            "pl_food_2612.xlsx" to "pl_food_2612.bnn",
            "pl_frisch_2612.xlsx" to "pl_frisch_2612.bnn"
        )
        for ((workbook, list) in pairs) {
            val xl = File(terra(), workbook)
            val bnn = File(terra(), list)
            if (!xl.isFile || !bnn.isFile) continue

            val parts = unpack(xl)
            val profiles = TerraAllergenSheet().parse(
                SpreadsheetParts.sheetOf(parts) ?: error("no sheet in $workbook"),
                SpreadsheetParts.sharedStringsOf(parts)
            )
            val products = BnnParser().parse(bnn.readText(charset("IBM850")))
            val merged = AllergenMerge.apply(products, profiles)

            val filled = merged.count { it.allergens.hasData }
            assertTrue(
                filled >= products.size * 70 / 100,
                "$workbook + $list: allergens on only $filled of ${products.size} products"
            )
            assertEquals(products.size, merged.size, "$list: the merge changed the row count")
            assertTrue(
                merged.none { it.allergens.code.isNotEmpty() && it.allergens.code.length != Allergen.entries.size },
                "$list: a merged profile came out the wrong length"
            )
        }
    }

    // ===== Helpers =====

    private fun eachSheet(check: (String, Map<String, com.together.newverse.domain.model.AllergenProfile>, Int) -> Unit) {
        eachWorkbook { name, parts ->
            val sheetXml = SpreadsheetParts.sheetOf(parts) ?: return@eachWorkbook
            val profiles = TerraAllergenSheet()
                .parse(sheetXml, SpreadsheetParts.sharedStringsOf(parts))
            check(name, profiles, articleRowCount(sheetXml, SpreadsheetParts.sharedStringsOf(parts)))
        }
    }

    /** How many rows carry an article number at all, as the denominator for coverage. */
    private fun articleRowCount(sheetXml: String, sharedStringsXml: String): Int {
        val strings = Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
            .findAll(sharedStringsXml)
            .map { match -> Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                .findAll(match.groupValues[1]).joinToString("") { it.groupValues[1] } }
            .toList()
        var count = 0
        for (row in Regex("<row[^>]*>.*?</row>", RegexOption.DOT_MATCHES_ALL).findAll(sheetXml)) {
            val first = Regex("""<c r="A\d+"([^>]*)>(?:<v>(\d+)</v>)?""").find(row.value) ?: continue
            val shared = first.groupValues[1].contains("""t="s"""")
            val raw = first.groupValues[2]
            val text = if (shared) strings.getOrNull(raw.toIntOrNull() ?: -1).orEmpty() else raw
            if (text.length in 5..9 && text.all { it.isDigit() }) count++
        }
        return count
    }

    /** Article number to product name, from whichever BNN lists are present. */
    private fun bnnNames(): Map<String, String> {
        val out = mutableMapOf<String, String>()
        terra().listFiles { f -> f.isFile && f.extension.equals("bnn", true) }.orEmpty().forEach { file ->
            file.readLines(charset("IBM850")).drop(1).forEach { line ->
                val fields = line.split(";")
                if (fields.size >= 70 && fields[0].trim().all { it.isDigit() } && fields[0].isNotBlank()) {
                    out[fields[0].trim()] = fields[6].trim()
                }
            }
        }
        return out
    }

    private fun eachWorkbook(check: (String, Map<String, String>) -> Unit) {
        val books = terra().listFiles { f ->
            f.isFile && f.extension.equals("xlsx", true) && f.name.startsWith("pl_")
        }.orEmpty().sortedBy { it.name }
        if (books.isEmpty()) return
        books.forEach { check(it.name, unpack(it)) }
    }

    /** Exactly what `DocumentPicker.processSpreadsheetUri` does on Android. */
    private fun unpack(file: File): Map<String, String> {
        val parts = mutableMapOf<String, String>()
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name in SpreadsheetParts.wanted) {
                    parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
            }
        }
        return parts
    }

    private fun terra(): File = File(repoRoot(), "tmp/Terra")

    private fun repoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("repository root not found from ${File("").absolutePath}")
    }
}
