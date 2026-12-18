package com.together.newverse.util

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "DocPicker"

/**
 * Android implementation of DocumentPicker
 * Uses Activity Result API for document selection
 * Uses Storage Access Framework which doesn't require permissions
 */
actual class DocumentPicker(private val activity: ComponentActivity) {

    private var pickDocumentLauncher: ActivityResultLauncher<Array<String>>? = null

    init {
        setupLauncher()
    }

    /**
     * Setup Activity Result launcher
     * Must be called before activity is started
     */
    private fun setupLauncher() {
        Log.d(TAG) { "Setting up launcher" }
        pickDocumentLauncher = activity.registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            Log.d(TAG) { "Callback received, uri=$uri" }
            val continuation = pendingDocumentContinuation
            pendingDocumentContinuation = null
            if (continuation != null) {
                Log.d(TAG) { "Resuming continuation" }
                continuation.resume(uri)
            } else {
                Log.w(TAG) { "No pending continuation!" }
            }
        }
    }

    companion object {
        private var pendingDocumentContinuation: kotlin.coroutines.Continuation<Uri?>? = null

        private const val XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }

    /**
     * Pick a document file (text/csv/bnn)
     */
    actual suspend fun pickDocument(): DocumentPickerResult {
        Log.d(TAG) { "pickDocument() called" }
        return try {
            val uri = suspendCancellableCoroutine<Uri?> { continuation ->
                Log.d(TAG) { "Setting continuation and launching picker" }
                pendingDocumentContinuation = continuation
                // Accept text files and any file type
                pickDocumentLauncher?.launch(arrayOf("text/*", "*/*"))
                    ?: Log.e(TAG) { "launcher is null!" }
            }

            Log.d(TAG) { "Got URI result: $uri" }
            if (uri != null) {
                val result = processDocumentUri(uri)
                Log.d(TAG) { "Processing result: $result" }
                result
            } else {
                Log.d(TAG) { "Cancelled" }
                DocumentPickerResult.Cancelled
            }
        } catch (e: Exception) {
            Log.e(TAG) { "Exception: ${e.message}" }
            e.printStackTrace()
            DocumentPickerResult.Error("Failed to open document picker: ${e.message}")
        }
    }

    /**
     * Pick a price list spreadsheet and unpack the parts the allergen reader needs.
     */
    actual suspend fun pickSpreadsheet(): DocumentPickerResult {
        Log.d(TAG) { "pickSpreadsheet() called" }
        return try {
            val uri = suspendCancellableCoroutine<Uri?> { continuation ->
                pendingDocumentContinuation = continuation
                pickDocumentLauncher?.launch(arrayOf(XLSX_MIME, "*/*"))
                    ?: Log.e(TAG) { "launcher is null!" }
            }
            if (uri == null) {
                Log.d(TAG) { "Cancelled" }
                return DocumentPickerResult.Cancelled
            }
            processSpreadsheetUri(uri)
        } catch (e: Exception) {
            Log.e(TAG) { "Exception: ${e.message}" }
            DocumentPickerResult.Error("Failed to open document picker: ${e.message}")
        }
    }

    /**
     * Unpack the wanted entries from the picked workbook.
     *
     * Read as a stream and only the wanted entries kept: the sheet of the
     * Trockensortiment is some 7 MB of XML and the rest of the zip -- styles, themes,
     * printer settings -- is of no interest.
     */
    private fun processSpreadsheetUri(uri: Uri): DocumentPickerResult {
        return try {
            val parts = mutableMapOf<String, String>()
            activity.contentResolver.openInputStream(uri).use { stream ->
                if (stream == null) {
                    return DocumentPickerResult.Error("Failed to open document stream")
                }
                java.util.zip.ZipInputStream(stream.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.name in SpreadsheetParts.wanted) {
                            // The zip stream must not be closed by the reader: the next
                            // entry is read from the same stream.
                            parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                        }
                        zip.closeEntry()
                    }
                }
            }
            val filename = getFilenameFromUri(uri) ?: "import.xlsx"
            if (SpreadsheetParts.sheetOf(parts) == null) {
                Log.w(TAG) { "No worksheet in $filename; entries=${parts.keys}" }
                return DocumentPickerResult.Error("Keine Tabelle in $filename gefunden")
            }
            Log.d(TAG) { "Unpacked ${parts.keys} from $filename" }
            DocumentPickerResult.Spreadsheet(parts, filename)
        } catch (e: Exception) {
            Log.e(TAG) { "Failed to unpack spreadsheet: ${e.message}" }
            DocumentPickerResult.Error("Failed to read spreadsheet: ${e.message}")
        }
    }

    /**
     * Process document URI and read content
     */
    private fun processDocumentUri(uri: Uri): DocumentPickerResult {
        return try {
            val inputStream = activity.contentResolver.openInputStream(uri)
                ?: return DocumentPickerResult.Error("Failed to open document stream")

            val content = inputStream.bufferedReader(charset("IBM850")).use { it.readText() }
            inputStream.close()

            // Extract filename from URI
            val filename = getFilenameFromUri(uri) ?: "import_${System.currentTimeMillis()}.bnn"

            DocumentPickerResult.Success(content, filename)

        } catch (e: Exception) {
            DocumentPickerResult.Error("Failed to read document: ${e.message}")
        }
    }

    /**
     * Extract filename from content URI
     */
    private fun getFilenameFromUri(uri: Uri): String? {
        return try {
            activity.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }
}
