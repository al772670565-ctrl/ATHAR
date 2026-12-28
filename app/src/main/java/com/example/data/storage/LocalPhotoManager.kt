package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class LocalMediaStats(
    val totalFiles: Int,
    val totalBytes: Long,
    val orphanedFiles: Int
)

class LocalPhotoManager(private val context: Context) {
    val photosDir: File by lazy {
        File(context.filesDir, "athar_photos").apply { if (!exists()) mkdirs() }
    }

    fun createCameraCaptureUri(): Pair<Uri, File> {
        val tempFile = File(context.cacheDir, "cam_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    suspend fun importPhotoFromUri(
        uri: Uri,
        highQuality: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val maxDimension = if (highQuality) 2048 else 1440
            val jpegQuality = if (highQuality) 92 else 84
            val destFile = File(photosDir, "athar_${UUID.randomUUID()}.jpg")

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

            if (boundsOptions.outWidth > 0 && boundsOptions.outHeight > 0) {
                var sampleSize = 1
                while (boundsOptions.outWidth / sampleSize > maxDimension ||
                    boundsOptions.outHeight / sampleSize > maxDimension
                ) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                if (decoded != null) {
                    FileOutputStream(destFile).use { out ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                    }
                    decoded.recycle()
                    return@withContext destFile.absolutePath
                }
            }

            // Fallback when raw bytes are non-bitmap stream in tests or unsupported format
            destFile.writeBytes(rawBytes)
            destFile.absolutePath
        }.getOrNull()
    }

    suspend fun importPhotoFromFile(
        sourceFile: File,
        highQuality: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
        val imported = importPhotoFromUri(Uri.fromFile(sourceFile), highQuality)
        runCatching { sourceFile.delete() }
        imported
    }

    suspend fun saveBitmapAsPhoto(
        bitmap: Bitmap,
        highQuality: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val destFile = File(photosDir, "athar_${UUID.randomUUID()}.jpg")
        val jpegQuality = if (highQuality) 92 else 85
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        }
        destFile.absolutePath
    }

    suspend fun deletePhotoFile(filePath: String?) = withContext(Dispatchers.IO) {
        if (filePath.isNullOrBlank()) return@withContext
        val file = File(filePath)
        if (file.exists() && file.parentFile?.absolutePath == photosDir.absolutePath) {
            file.delete()
        }
    }

    suspend fun getMediaStats(referencedPaths: Set<String>): LocalMediaStats = withContext(Dispatchers.IO) {
        val files = photosDir.listFiles()?.filter { it.isFile }.orEmpty()
        val totalBytes = files.sumOf { it.length() }
        val orphaned = files.count { it.absolutePath !in referencedPaths }
        LocalMediaStats(
            totalFiles = files.size,
            totalBytes = totalBytes,
            orphanedFiles = orphaned
        )
    }

    suspend fun cleanupOrphanedPhotos(referencedPaths: Set<String>): Int = withContext(Dispatchers.IO) {
        val files = photosDir.listFiles()?.filter { it.isFile }.orEmpty()
        var deleted = 0
        files.forEach { file ->
            if (file.absolutePath !in referencedPaths && file.delete()) {
                deleted++
            }
        }
        deleted
    }

    fun resolvePhotoFile(pathOrName: String): File {
        val file = File(pathOrName)
        return if (file.isAbsolute) file else File(photosDir, file.name)
    }
}
