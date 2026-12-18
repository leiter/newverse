package com.together.newverse.data.parser

import com.together.newverse.domain.model.Allergen
import com.together.newverse.domain.model.AllergenDeclaration
import com.together.newverse.domain.model.AllergenProfile
import com.together.newverse.util.Log

private const val TAG = "TerraAllergenSheet"

/**
 * Reads the allergen columns out of a Terra price list spreadsheet.
 *
 * The BNN edition of a price list carries no allergens at all; the `.xlsx` edition
 * carries fifteen columns of them, which is the only reason to read a spreadsheet.
 * Neither file is a superset of the other — BNN has the base unit, the base-price
 * factor and the category code, the spreadsheet has allergens — so this supplements a
 * BNN import by article number rather than replacing it.
 *
 * This class takes the two XML parts of the workbook as text and is otherwise pure, so
 * it runs and is tested on every platform. Unpacking the zip around them is the
 * platform's job.
 *
 * The sheet's shape, verified against `pl_food_2612` and `pl_frisch_2612`:
 * - row 2 names the allergens, in columns N to AB
 * - row 5 names the ordinary columns, of which only `Artikelnr.` in column A is needed
 * - a data row carries the article number in column A
 * - a cell holds `J`, `S`, `N` or nothing; see [AllergenDeclaration]
 *
 * The allergen columns are located by their headings rather than by position, so a
 * column inserted before them, or a sixteenth allergen appended, is read correctly
 * instead of silently shifting every declaration by one.
 */
class TerraAllergenSheet {

    /**
     * @param sheetXml `xl/worksheets/sheet1.xml`
     * @param sharedStringsXml `xl/sharedStrings.xml`
     * @return article number to profile, for every row that declares anything
     */
    fun parse(sheetXml: String, sharedStringsXml: String): Map<String, AllergenProfile> {
        val strings = sharedStrings(sharedStringsXml)
        val rows = rows(sheetXml, strings)
        val columns = allergenColumns(rows)
        if (columns.isEmpty()) {
            Log.w(TAG) { "No allergen headings found; is this a Terra price list?" }
            return emptyMap()
        }
        Log.d(TAG) { "Allergen columns: ${columns.size}" }

        val out = mutableMapOf<String, AllergenProfile>()
        for (row in rows) {
            val article = row[0]?.trim().orEmpty()
            if (!isArticleNumber(article)) continue
            val declarations = columns.mapValues { (_, column) ->
                AllergenDeclaration.fromCell(row[column].orEmpty())
            }
            val profile = AllergenProfile.of(declarations)
            // An article with nothing declared is not worth a row: it would overwrite a
            // profile from an earlier import with "nothing is known".
            if (profile.hasData) out[article] = profile
        }
        Log.d(TAG) { "Allergen profiles: ${out.size}" }
        return out
    }

    /** Terra's article numbers are five to nine digits. */
    private fun isArticleNumber(value: String): Boolean =
        value.length in 5..9 && value.all { it.isDigit() }

    /**
     * Allergen to column index, taken from whichever row holds the headings.
     *
     * Scanning every row rather than trusting row 2 costs nothing and survives Terra
     * adding a line above the band, which they have done before to the produce list.
     */
    private fun allergenColumns(rows: List<Map<Int, String>>): Map<Allergen, Int> {
        for (row in rows.take(HEADER_SEARCH_ROWS)) {
            val found = mutableMapOf<Allergen, Int>()
            for ((column, value) in row) {
                Allergen.byGermanName(value)?.let { found[it] = column }
            }
            // One stray cell reading "Milch" is a product name, not the heading band.
            if (found.size >= MIN_HEADINGS) return found
        }
        return emptyMap()
    }

    /** `<si>` entries, flattened: a shared string may be split across several `<t>`. */
    private fun sharedStrings(xml: String): List<String> {
        val out = mutableListOf<String>()
        var cursor = 0
        while (true) {
            val start = xml.indexOf("<si>", cursor).takeIf { it >= 0 } ?: break
            val end = xml.indexOf("</si>", start).takeIf { it >= 0 } ?: break
            out.add(textOf(xml, start, end))
            cursor = end + 5
        }
        return out
    }

    /** Every `<t>` body between [from] and [to], concatenated and unescaped. */
    private fun textOf(xml: String, from: Int, to: Int): String {
        val text = StringBuilder()
        var cursor = from
        while (true) {
            val open = xml.indexOf("<t", cursor).takeIf { it in from until to } ?: break
            val bodyStart = xml.indexOf('>', open).takeIf { it in open until to } ?: break
            if (xml.getOrNull(bodyStart - 1) == '/') { // <t/>, an empty run
                cursor = bodyStart + 1
                continue
            }
            val bodyEnd = xml.indexOf("</t>", bodyStart).takeIf { it in bodyStart until to } ?: break
            text.append(xml.substring(bodyStart + 1, bodyEnd))
            cursor = bodyEnd + 4
        }
        return unescape(text.toString())
    }

    private fun unescape(value: String): String =
        if ('&' !in value) value
        else value.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")

    /** Each `<row>` as column index to text. Absent cells are simply absent. */
    private fun rows(xml: String, strings: List<String>): List<Map<Int, String>> {
        val out = mutableListOf<Map<Int, String>>()
        var cursor = 0
        while (true) {
            val start = xml.indexOf("<row", cursor).takeIf { it >= 0 } ?: break
            val tagEnd = xml.indexOf('>', start).takeIf { it >= 0 } ?: break
            // `<row .../>` is an empty row. Looking for the first `/>` after the start
            // instead would stop at the first self-closing *cell*, of which the real
            // sheets have thousands, and truncate the row there.
            if (xml.getOrNull(tagEnd - 1) == '/') {
                cursor = tagEnd + 1
                continue
            }
            val end = xml.indexOf("</row>", tagEnd).takeIf { it >= 0 } ?: break
            out.add(cells(xml, tagEnd, end, strings))
            cursor = end + 1
        }
        return out
    }

    private fun cells(
        xml: String,
        from: Int,
        to: Int,
        strings: List<String>
    ): Map<Int, String> {
        val out = mutableMapOf<Int, String>()
        var cursor = from
        while (true) {
            val open = xml.indexOf("<c ", cursor).takeIf { it in from until to } ?: break
            val tagEnd = xml.indexOf('>', open).takeIf { it in open until to } ?: break
            val tag = xml.substring(open, tagEnd)
            val column = columnOf(attribute(tag, "r"))
            val empty = xml.getOrNull(tagEnd - 1) == '/'
            val cellEnd = if (empty) tagEnd else {
                xml.indexOf("</c>", tagEnd).takeIf { it in tagEnd..to } ?: tagEnd
            }
            if (!empty && column >= 0) {
                val type = attribute(tag, "t")
                val text = when (type) {
                    "s" -> valueOf(xml, tagEnd, cellEnd)
                        ?.toIntOrNull()
                        ?.let { strings.getOrNull(it) }
                        .orEmpty()
                    // An inline string keeps its text in <is><t>, not in <v>.
                    "inlineStr" -> textOf(xml, tagEnd, cellEnd)
                    else -> valueOf(xml, tagEnd, cellEnd).orEmpty()
                }
                if (text.isNotEmpty()) out[column] = text
            }
            cursor = cellEnd + 1
        }
        return out
    }

    private fun valueOf(xml: String, from: Int, to: Int): String? {
        val open = xml.indexOf("<v>", from).takeIf { it in from until to } ?: return null
        val close = xml.indexOf("</v>", open).takeIf { it in open until to } ?: return null
        return unescape(xml.substring(open + 3, close))
    }

    private fun attribute(tag: String, name: String): String {
        val marker = "$name=\""
        val start = tag.indexOf(marker).takeIf { it >= 0 } ?: return ""
        val from = start + marker.length
        val end = tag.indexOf('"', from).takeIf { it >= 0 } ?: return ""
        return tag.substring(from, end)
    }

    /** `A` is 0, `N` is 13, `AB` is 27. */
    private fun columnOf(reference: String): Int {
        var value = 0
        var seen = 0
        for (character in reference) {
            if (!character.isLetter()) break
            value = value * 26 + (character.uppercaseChar() - 'A' + 1)
            seen++
        }
        return if (seen == 0) -1 else value - 1
    }

    private companion object {
        /** The heading band sits in the first handful of rows. */
        const val HEADER_SEARCH_ROWS = 12

        /** Enough headings together to be the band rather than a coincidence. */
        const val MIN_HEADINGS = 5
    }
}
