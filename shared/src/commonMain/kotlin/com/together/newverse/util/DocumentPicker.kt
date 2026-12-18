package com.together.newverse.util

/**
 * Result of a document picking operation
 */
sealed class DocumentPickerResult {
    data class Success(val content: String, val filename: String) : DocumentPickerResult()

    /**
     * A picked spreadsheet, unpacked: the XML parts of the workbook by entry name.
     *
     * An `.xlsx` is a zip of XML, so it cannot come back as decoded text the way a BNN
     * file does. Unpacking is the platform's job because no multiplatform zip reader is
     * in the build; reading the parts is `TerraAllergenSheet`'s, in common code.
     */
    data class Spreadsheet(
        val parts: Map<String, String>,
        val filename: String
    ) : DocumentPickerResult()

    data class Error(val message: String) : DocumentPickerResult()
    data object Cancelled : DocumentPickerResult()
}

/** The workbook parts a Terra price list is read from. */
object SpreadsheetParts {
    const val SHEET = "xl/worksheets/sheet1.xml"
    const val SHARED_STRINGS = "xl/sharedStrings.xml"

    /** Terra's sheet is sometimes `Sheet1.xml`; both spellings are accepted. */
    val wanted = setOf(SHEET, "xl/worksheets/Sheet1.xml", SHARED_STRINGS)

    fun sheetOf(parts: Map<String, String>): String? =
        parts[SHEET] ?: parts["xl/worksheets/Sheet1.xml"]

    fun sharedStringsOf(parts: Map<String, String>): String = parts[SHARED_STRINGS].orEmpty()
}

/**
 * Platform-specific document picker for text files (BNN import files)
 * Expect/Actual pattern for Android and iOS implementations
 */
expect class DocumentPicker {
    /**
     * Pick a document/text file
     * @return DocumentPickerResult with file content or error
     */
    suspend fun pickDocument(): DocumentPickerResult

    /**
     * Pick a price list spreadsheet and return its XML parts unpacked.
     *
     * Only the allergen columns are read from it; the BNN edition stays the import.
     * Returns [DocumentPickerResult.Error] where the platform has no zip reader.
     */
    suspend fun pickSpreadsheet(): DocumentPickerResult
}
