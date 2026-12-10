package com.example.vault.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class PhotoCategory(val folderName: String) {
    CUSTOMERS("customers"),
    PARTNERS("partners")
}

object PhotoStorageManager {
    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 80

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val tempDir = File(context.cacheDir, "camera_temp").apply { mkdirs() }
        val tempFile = File(tempDir, "cam_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    suspend fun savePhotoFromUri(
        context: Context,
        sourceUri: Uri,
        category: PhotoCategory
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sampleSize = 1
            val maxRaw = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxRaw / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val scale = minOf(
                MAX_DIMENSION_PX.toFloat() / decoded.width,
                MAX_DIMENSION_PX.toFloat() / decoded.height,
                1f
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val targetDir = File(context.filesDir, "photos/${category.folderName}").apply { mkdirs() }
            val outFile = File(targetDir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            scaled.recycle()
            outFile.absolutePath
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    }

    suspend fun deletePhotoFile(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.isFile) {
                file.delete()
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    fun deletePhotoFileAsync(scope: CoroutineScope, path: String?) {
        if (path.isNullOrBlank()) return
        scope.launch { deletePhotoFile(path) }
    }
}
