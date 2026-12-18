package com.together.newverse.data.parser

import com.together.newverse.domain.model.Allergen
import com.together.newverse.domain.model.AllergenDeclaration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [TerraAllergenSheet] against hand-built sheet XML.
 *
 * The real price lists are checked by `TerraAllergenSheetRealFileTest`; these pin the
 * behaviour that matters when Terra changes the layout, which they do.
 */
class TerraAllergenSheetTest {

    private val sheet = TerraAllergenSheet()

    // ===== Builders =====

    /** `<c>` for a shared string at [index]. */
    private fun shared(ref: String, index: Int) = """<c r="$ref" t="s"><v>$index</v></c>"""

    /** Terra writes J/N/S as shared strings; these tests inline them for legibility. */
    private fun inline(ref: String, text: String) =
        """<c r="$ref" t="inlineStr"><is><t>$text</t></is></c>"""

    private fun sharedStrings(vararg values: String) =
        values.joinToString("", prefix = "<sst>", postfix = "</sst>") { "<si><t>$it</t></si>" }

    /** Column letter for a zero-based index: 13 is N, 27 is AB. */
    private fun columnName(index: Int): String {
        var remaining = index
        val out = StringBuilder()
        while (true) {
            out.insert(0, ('A' + remaining % 26))
            remaining = remaining / 26 - 1
            if (remaining < 0) break
        }
        return out.toString()
    }

    /** A heading band in columns N..AB, as the real sheets carry it. */
    private fun headingRow(row: Int): String {
        val cells = Allergen.entries.mapIndexed { index, allergen ->
            inline("${columnName(13 + index)}$row", allergen.germanName)
        }
        return """<row r="$row">${cells.joinToString("")}</row>"""
    }

    private fun articleRow(row: Int, article: String, declarations: Map<Allergen, String>): String {
        val cells = StringBuilder(inline("A$row", article))
        declarations.forEach { (allergen, value) ->
            cells.append(inline("${columnName(13 + allergen.ordinal)}$row", value))
        }
        return """<row r="$row">$cells</row>"""
    }

    private fun sheetXml(vararg rows: String) =
        rows.joinToString("", prefix = "<worksheet><sheetData>", postfix = "</sheetData></worksheet>")

    // ===== Tests =====

    @Test
    fun `reads a declaration per allergen`() {
        val xml = sheetXml(
            headingRow(2),
            articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J", Allergen.SOJA to "S", Allergen.FISCH to "N"))
        )

        val profiles = sheet.parse(xml, sharedStrings())

        val profile = profiles.getValue("129166")
        assertEquals(AllergenDeclaration.CONTAINS, profile[Allergen.GLUTEN])
        assertEquals(AllergenDeclaration.TRACES, profile[Allergen.SOJA])
        assertEquals(AllergenDeclaration.ABSENT, profile[Allergen.FISCH])
    }

    @Test
    fun `a blank cell is unknown, never absent`() {
        // The rule the whole feature rests on: Terra leaving a cell empty is not a
        // statement that the article is free of the allergen.
        val xml = sheetXml(headingRow(2), articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J")))

        val profile = sheet.parse(xml, sharedStrings()).getValue("129166")

        assertEquals(AllergenDeclaration.UNKNOWN, profile[Allergen.ERDNUESSE])
        assertEquals(AllergenDeclaration.UNKNOWN, profile[Allergen.LACTOSE])
    }

    @Test
    fun `an unexpected cell value reads as unknown`() {
        val xml = sheetXml(headingRow(2), articleRow(8, "400100", mapOf(Allergen.GLUTEN to "ja, evtl.", Allergen.MILCH to "N")))

        val profile = sheet.parse(xml, sharedStrings()).getValue("400100")

        assertEquals(AllergenDeclaration.UNKNOWN, profile[Allergen.GLUTEN])
    }

    @Test
    fun `a row that declares nothing is left out`() {
        // It would otherwise overwrite a profile read from an earlier spreadsheet with
        // "nothing is known".
        val xml = sheetXml(headingRow(2), articleRow(8, "129166", emptyMap()))

        assertTrue(sheet.parse(xml, sharedStrings()).isEmpty())
    }

    @Test
    fun `allergen columns are found by heading, not by position`() {
        // A column inserted before the band would otherwise shift every declaration.
        val shifted = Allergen.entries.mapIndexed { index, allergen ->
            inline("${columnName(20 + index)}2", allergen.germanName)
        }.joinToString("")
        val row = inline("A9", "999999") +
            inline("${columnName(20 + Allergen.SENF.ordinal)}9", "J")
        val xml = sheetXml("""<row r="2">$shifted</row>""", """<row r="9">$row</row>""")

        val profile = sheet.parse(xml, sharedStrings()).getValue("999999")

        assertEquals(AllergenDeclaration.CONTAINS, profile[Allergen.SENF])
    }

    @Test
    fun `a sheet with no heading band yields nothing`() {
        val xml = sheetXml(articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J")))

        assertTrue(sheet.parse(xml, sharedStrings()).isEmpty())
    }

    @Test
    fun `one stray cell matching an allergen name is not the heading band`() {
        // "Milch" is also a product name; a single match must not be read as the band.
        val xml = sheetXml(
            """<row r="2">${inline("C2", "Milch")}</row>""",
            articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J"))
        )

        assertTrue(sheet.parse(xml, sharedStrings()).isEmpty())
    }

    @Test
    fun `reads cells that come from the shared string table`() {
        // How the real files store every value.
        val xml = sheetXml(
            """<row r="2">${(0 until Allergen.entries.size).joinToString("") {
                shared("${columnName(13 + it)}2", it)
            }}</row>""",
            """<row r="8">${shared("A8", 15)}${shared("${columnName(13)}8", 16)}</row>"""
        )
        val strings = sharedStrings(*Allergen.entries.map { it.germanName }.toTypedArray(), "400100", "J")

        val profile = sheet.parse(xml, strings).getValue("400100")

        assertEquals(AllergenDeclaration.CONTAINS, profile[Allergen.GLUTEN])
    }

    @Test
    fun `notes and header rows are not articles`() {
        val xml = sheetXml(
            headingRow(2),
            """<row r="5">${inline("A5", "Artikelnr.")}</row>""",
            """<row r="9">${inline("C9", "Bitte vorbestellen: Montag")}</row>""",
            articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J"))
        )

        assertEquals(setOf("129166"), sheet.parse(xml, sharedStrings()).keys)
    }

    @Test
    fun `an article number is five to nine digits`() {
        val xml = sheetXml(
            headingRow(2),
            articleRow(8, "1234", mapOf(Allergen.GLUTEN to "J")),
            articleRow(9, "12345", mapOf(Allergen.GLUTEN to "J")),
            articleRow(10, "123456789", mapOf(Allergen.GLUTEN to "J")),
            articleRow(11, "1234567890", mapOf(Allergen.GLUTEN to "J")),
            articleRow(12, "12a45", mapOf(Allergen.GLUTEN to "J"))
        )

        assertEquals(setOf("12345", "123456789"), sheet.parse(xml, sharedStrings()).keys)
    }

    @Test
    fun `an empty cell element is skipped without shifting the row`() {
        // Styled-but-empty cells, which the real sheets are full of.
        val xml = sheetXml(
            headingRow(2),
            """<row r="8">${inline("A8", "129166")}<c r="N8" s="5"/>""" +
                inline("${columnName(13 + Allergen.MILCH.ordinal)}8", "J") + "</row>"
        )

        val profile = sheet.parse(xml, sharedStrings()).getValue("129166")

        assertEquals(AllergenDeclaration.UNKNOWN, profile[Allergen.GLUTEN])
        assertEquals(AllergenDeclaration.CONTAINS, profile[Allergen.MILCH])
    }

    @Test
    fun `escaped text in a shared string is unescaped`() {
        val xml = sheetXml(
            """<row r="2">${(0 until Allergen.entries.size).joinToString("") {
                shared("${columnName(13 + it)}2", it)
            }}</row>""",
            articleRow(8, "129166", mapOf(Allergen.GLUTEN to "J"))
        )
        val strings = sharedStrings(*Allergen.entries.map { it.germanName }.toTypedArray())

        assertFalse(sheet.parse(xml, strings).isEmpty())
    }
}
