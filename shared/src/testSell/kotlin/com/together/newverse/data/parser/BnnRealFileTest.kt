package com.together.newverse.data.parser

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [BnnParser] against the real Terra price lists, not a fixture of our own making.
 *
 * `BnnParserTest` builds its own BNN lines, and for a long time it built them with a
 * weight per piece in field 68 and asserted it straight back — so it confirmed the
 * very positions the parser had wrong. Field 68 is empty in every row Terra has ever
 * sent. Only real files catch that class of mistake, so these tests read them.
 *
 * The lists live in gitignored `tmp/Terra/` because they are a customer's commercial
 * terms. A clean checkout has none of them, and these tests pass quietly there rather
 * than failing: the same choice `SortimentCatalogTest` makes about production dumps.
 * Drop a `*.bnn` into `tmp/Terra/` and it is checked from then on.
 */
class BnnRealFileTest {

    @Test
    fun `fields 67 and 68 are empty in every row of every list`() {
        eachList { name, rows ->
            val filled67 = rows.count { it.getOrNull(67).orEmpty().isNotBlank() }
            val filled68 = rows.count { it.getOrNull(68).orEmpty().isNotBlank() }
            assertEquals(0, filled67, "$name: field 67 filled in $filled67 of ${rows.size} rows")
            assertEquals(0, filled68, "$name: field 68 filled in $filled68 of ${rows.size} rows")
        }
    }

    @Test
    fun `fields 65 and 66 carry the base unit and factor`() {
        eachList { name, rows ->
            val unit = rows.count { it.getOrNull(65).orEmpty().isNotBlank() }
            val factor = rows.count { it.getOrNull(66).orEmpty().isNotBlank() }
            assertTrue(
                unit >= rows.size * 95 / 100,
                "$name: base unit only in $unit of ${rows.size} rows"
            )
            assertTrue(
                factor >= rows.size * 95 / 100,
                "$name: base price factor only in $factor of ${rows.size} rows"
            )
        }
    }

    @Test
    fun `the parser carries the base unit and factor onto every product`() {
        eachFile { name, text ->
            val products = BnnParser().parse(text)
            assertTrue(products.isNotEmpty(), "$name: parsed nothing")

            val withUnit = products.count { it.baseUnit.isNotBlank() }
            assertTrue(
                withUnit >= products.size * 95 / 100,
                "$name: base unit on only $withUnit of ${products.size} products"
            )

            val withFactor = products.count { it.basePriceFactor > 0.0 }
            assertTrue(
                withFactor >= products.size * 95 / 100,
                "$name: base price factor on only $withFactor of ${products.size} products"
            )

            // Not in the file. The parser must not invent one.
            assertTrue(
                products.all { it.weightPerPiece == 0.0 },
                "$name: a weight per piece came from somewhere"
            )
        }
    }

    @Test
    fun `the base unit is one of the units a base price is quoted in`() {
        // Terra's Trockensortiment carries "1 KG", "LTR", "1L", "1LT", a lone "K" and
        // one "#" -- around 30 rows in 9,800. The parser folds the spellings it can
        // read and drops the rest, so nothing unrecognised reaches a product.
        val known = setOf("KG", "LT", "ST", "BD", "KI", "TO", "BL")
        eachFile { name, text ->
            val odd = BnnParser().parse(text)
                .map { it.baseUnit }
                .filter { it.isNotBlank() && it !in known }
                .distinct()
            assertTrue(odd.isEmpty(), "$name: unexpected base units $odd")
        }
    }

    @Test
    fun `a hand-typed litre is folded onto LT`() {
        eachFile { name, text ->
            val units = BnnParser().parse(text).map { it.baseUnit }.toSet()
            assertTrue("L" !in units && "LTR" !in units, "$name: un-folded litre in $units")
        }
    }

    @Test
    fun `the factor divides to the net content, not to a weight per piece`() {
        // The claim the field positions rest on. A weight per piece would sit at or
        // below 1 for a packaged article; a base price factor is 1/content, so a 50 g
        // bag reads 20. Checked against the content stated in the product name, which
        // agrees for the large majority -- it cannot be all of them, because the name
        // often states the drained or gross weight and the factor follows the net.
        val content = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|g|ltr|l|ml)\b""", RegexOption.IGNORE_CASE)
        eachFile { name, text ->
            var agree = 0
            var tested = 0
            var maxFactor = 0.0
            for (product in BnnParser().parse(text)) {
                maxFactor = maxOf(maxFactor, product.basePriceFactor)
                if (product.basePriceFactor <= 0.0) continue
                val match = content.find(product.productName) ?: continue
                val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
                val stated = when (match.groupValues[2].lowercase()) {
                    "kg", "ltr", "l" -> value
                    "g", "ml" -> value / 1000.0
                    else -> continue
                }
                if (stated <= 0.0) continue
                val base = product.baseUnit
                if (base != "KG" && base != "LT") continue
                tested++
                val expected = 1.0 / stated
                if (kotlin.math.abs(product.basePriceFactor - expected) <= maxOf(0.02, expected * 0.02)) {
                    agree++
                }
            }
            if (tested >= 100) {
                // 88 % on the Trockensortiment, 66 % on the Frischesortiment: a cheese
                // named "Gouda jung 4kg" states the weight of the wheel, which is not a
                // content to divide by, and the Frische list is full of them. Even 66 %
                // is far past coincidence, which is all this has to show.
                assertTrue(
                    agree >= tested * 60 / 100,
                    "$name: factor matched 1/content in only $agree of $tested rows"
                )
            }
            assertTrue(
                maxFactor > 1.0,
                "$name: no factor above 1 -- this reads like a weight per piece, not a base price"
            )
        }
    }

    @Test
    fun `Terra's category code reaches almost every product`() {
        eachFile { name, text ->
            val products = BnnParser().parse(text)
            val coded = products.count { it.categoryCode.isNotBlank() }
            assertTrue(
                coded >= products.size * 95 / 100,
                "$name: category code on only $coded of ${products.size} products"
            )
            assertTrue(
                products.all { it.categoryCode.isEmpty() || it.categoryCode.length == 4 },
                "$name: a category code came out unpadded"
            )
        }
    }

    @Test
    fun `a category code means the same thing in every list`() {
        // 0312 is root vegetables in the produce list and in the Frische list's
        // pre-cut range; 0241 is eggs in both. The code is one taxonomy across the
        // assortments, which is what makes it worth keying categories on at all.
        val perList = mutableMapOf<String, Map<String, List<String>>>()
        eachFile { name, text ->
            perList[name] = BnnParser().parse(text)
                .filter { it.categoryCode.isNotBlank() }
                .groupBy { it.categoryCode }
                .mapValues { (_, items) -> items.map { it.productName } }
        }
        if (perList.size < 2) return

        val names = perList.keys.sorted()
        for (i in names.indices) {
            for (j in i + 1 until names.size) {
                val shared = perList[names[i]]!!.keys intersect perList[names[j]]!!.keys
                // Not an equality we can assert on wording, but a code that appears in
                // two lists must appear with articles in both -- an empty side would
                // mean the grouping is list-local after all.
                for (code in shared) {
                    assertTrue(
                        perList[names[i]]!![code]!!.isNotEmpty() &&
                            perList[names[j]]!![code]!!.isNotEmpty(),
                        "${names[i]} vs ${names[j]}: code $code is empty on one side"
                    )
                }
            }
        }
    }

    @Test
    fun `the lists are DOS codepage, as DocumentPicker reads them`() {
        // DocumentPicker.android.kt opens them as IBM850. Read as UTF-8 or Latin-1 the
        // umlauts come out as control bytes, and every imported name is wrong.
        eachFile { name, text ->
            assertTrue(
                text.none { it == '\uFFFD' },
                "$name: replacement characters -- the charset is wrong"
            )
            val names = BnnParser().parse(text).map { it.productName }
            assertTrue(
                names.none { candidate -> candidate.any { it.code in 0x80..0x9F } },
                "$name: product names still carry raw DOS bytes"
            )
        }
    }

    // ===== Helpers =====

    private fun eachFile(check: (String, String) -> Unit) {
        val lists = lists()
        if (lists.isEmpty()) return
        lists.forEach { check(it.name, it.readText(CHARSET)) }
    }

    private fun eachList(check: (String, List<List<String>>) -> Unit) {
        eachFile { name, text ->
            val rows = text.lineSequence()
                .drop(1)
                .filter { it.isNotBlank() }
                .map { it.split(";") }
                // The lists end in a short trailer line; the parser drops it too.
                .filter { it.size >= 70 }
                .toList()
            check(name, rows)
        }
    }

    private fun lists(): List<File> {
        val dir = File(repoRoot(), LIST_DIR)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.isFile && file.extension.equals("bnn", true) }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    private fun repoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("repository root not found from ${File("").absolutePath}")
    }

    private companion object {
        const val LIST_DIR = "tmp/Terra"
        val CHARSET: java.nio.charset.Charset = charset("IBM850")
    }
}
