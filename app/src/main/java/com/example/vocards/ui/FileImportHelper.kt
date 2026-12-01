package com.example.vocards.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zwobble.mammoth.DocumentConverter

object FileImportHelper {
    private const val MAX_TEXT_CHARS = 2_000_000

    suspend fun extractText(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        extractTextBlocking(context.applicationContext, uri)
    }

    /** The user-visible file name for [uri], or null if it can't be determined. */
    fun displayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex != -1) cursor.getString(nameIndex) else null
        } ?: uri.lastPathSegment
    } catch (e: Exception) {
        null
    }

    private fun extractTextBlocking(context: Context, uri: Uri): String? {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri)
        val fileName = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex != -1) cursor.getString(nameIndex) else null
        } ?: uri.lastPathSegment ?: ""

        val isPdf = mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true)
        val isDocx = mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                mimeType == "application/msword" ||
                fileName.endsWith(".docx", ignoreCase = true) ||
                fileName.endsWith(".doc", ignoreCase = true)

        return try {
            when {
                isPdf -> {
                    PDFBoxResourceLoader.init(context)
                    contentResolver.openInputStream(uri).use { inputStream ->
                        PDDocument.load(inputStream).use { document ->
                            PDFTextStripper().getText(document)
                        }
                    }
                }
                isDocx -> {
                    contentResolver.openInputStream(uri).use { inputStream ->
                        val converter = DocumentConverter()
                        val result = converter.extractRawText(inputStream)
                        result.value
                    }
                }
                else -> { // Default to text/plain
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        inputStream.bufferedReader().use { reader ->
                            val text = reader.readText()
                            if (text.length > MAX_TEXT_CHARS) text.take(MAX_TEXT_CHARS) else text
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FileImportHelper", "Failed to extract text from $uri", e)
            null
        }
    }
}
