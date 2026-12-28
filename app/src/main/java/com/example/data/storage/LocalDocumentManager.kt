package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedDocumentFile(
    val filePath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long
)

class LocalDocumentManager(private val context: Context) {
    val documentsDir: File by lazy {
        File(context.filesDir, "athar_documents").apply { if (!exists()) mkdirs() }
    }

    suspend fun importDocumentFromUri(uri: Uri): ImportedDocumentFile? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
            val originalName = queryDisplayName(uri) ?: "doc_${System.currentTimeMillis()}"
            val ext = originalName.substringAfterLast('.', "").take(8).let {
                if (it.isNotBlank()) ".$it" else guessExtension(mime)
            }
            val safeName = "athar_doc_${UUID.randomUUID().toString().take(10)}$ext"
            val targetFile = File(documentsDir, safeName)

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            ImportedDocumentFile(
                filePath = targetFile.absolutePath,
                displayName = originalName,
                mimeType = mime,
                sizeBytes = targetFile.length()
            )
        }.getOrNull()
    }

    suspend fun deleteDocumentFile(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        val file = File(path)
        if (file.exists() && file.parentFile?.absolutePath == documentsDir.absolutePath) {
            file.delete()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun guessExtension(mime: String): String = when {
        mime.contains("pdf") -> ".pdf"
        mime.contains("png") -> ".png"
        mime.contains("jpeg") || mime.contains("jpg") -> ".jpg"
        mime.contains("text") -> ".txt"
        else -> ""
    }
}
