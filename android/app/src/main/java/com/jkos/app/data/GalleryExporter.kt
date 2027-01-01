package com.jkos.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.DrawableRes
import java.io.File
import java.io.FileOutputStream

/**
 * Pure JVM-testable naming, MIME type, and summary rules for exporting bundled visuals
 * to the Android Gallery (`Pictures/jkOS/`) so the native HyperOS Photo widget can select
 * the `jkOS` album with ZERO extra storage permissions on Android 10+.
 */
object GalleryExportSpec {

    const val ALBUM_NAME = "jkOS"
    const val ALBUM_RELATIVE_PATH = "Pictures/jkOS"

    fun sanitizeFileName(id: String, isPng: Boolean = false): String {
        val cleaned = id.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .ifEmpty { "photo" }
        val ext = if (isPng) "png" else "jpg"
        return "jkOS_${cleaned}.$ext"
    }

    fun mimeTypeForFileName(fileName: String): String =
        if (fileName.endsWith(".png", ignoreCase = true)) "image/png" else "image/jpeg"

    fun formatSingleSaveMessage(label: String, alreadyExists: Boolean, success: Boolean): String = when {
        !success -> "Impossible d'enregistrer « $label »."
        alreadyExists -> "« $label » est déjà dans l'album $ALBUM_NAME."
        else -> "« $label » enregistrée dans $ALBUM_RELATIVE_PATH."
    }

    fun formatBatchSaveMessage(savedCount: Int, alreadyExistsCount: Int, failedCount: Int): String = when {
        savedCount > 0 && alreadyExistsCount == 0 && failedCount == 0 ->
            "$savedCount photo(s) enregistrée(s) dans l'album $ALBUM_NAME."
        savedCount > 0 && alreadyExistsCount > 0 ->
            "$savedCount nouvelle(s) photo(s) enregistrée(s) ($alreadyExistsCount déjà présentes) dans $ALBUM_NAME."
        savedCount == 0 && alreadyExistsCount > 0 && failedCount == 0 ->
            "Toutes les photos ($alreadyExistsCount) sont déjà dans l'album $ALBUM_NAME."
        else ->
            "$savedCount enregistrée(s), $failedCount erreur(s)."
    }
}

/**
 * 1-tap Gallery exporter targeting `Pictures/jkOS/` via `MediaStore.Images.Media`
 * (zero runtime storage permissions on Android 10+ / HyperOS, safe app-scoped fallback on API 26–28).
 */
object GalleryExporter {

    data class ExportItem(
        val id: String,
        val label: String,
        @DrawableRes val drawableRes: Int,
        val isPng: Boolean = false
    )

    data class SingleExportResult(
        val success: Boolean,
        val alreadyExists: Boolean
    )

    data class BatchExportResult(
        val savedCount: Int,
        val alreadyExistsCount: Int,
        val failedCount: Int
    )

    fun saveToGallery(context: Context, item: ExportItem): SingleExportResult {
        val fileName = GalleryExportSpec.sanitizeFileName(item.id, item.isPng)
        val mimeType = GalleryExportSpec.mimeTypeForFileName(fileName)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStoreQ(context, item.drawableRes, fileName, mimeType)
        } else {
            saveToAppExternalPicturesFallback(context, item.drawableRes, fileName)
        }
    }

    fun saveAllToGallery(
        context: Context,
        items: List<ExportItem>,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): BatchExportResult {
        var saved = 0
        var existing = 0
        var failed = 0
        val total = items.size

        items.forEachIndexed { index, item ->
            val res = saveToGallery(context, item)
            when {
                !res.success -> failed++
                res.alreadyExists -> existing++
                else -> saved++
            }
            onProgress?.invoke(index + 1, total)
        }

        return BatchExportResult(
            savedCount = saved,
            alreadyExistsCount = existing,
            failedCount = failed
        )
    }

    private fun saveViaMediaStoreQ(
        context: Context,
        @DrawableRes drawableRes: Int,
        fileName: String,
        mimeType: String
    ): SingleExportResult {
        val resolver = context.applicationContext.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        if (existsInMediaStore(resolver, collection, fileName)) {
            return SingleExportResult(success = true, alreadyExists = true)
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, GalleryExportSpec.ALBUM_RELATIVE_PATH)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = try {
            resolver.insert(collection, values)
        } catch (_: Exception) {
            null
        } ?: return SingleExportResult(success = false, alreadyExists = false)

        return try {
            context.resources.openRawResource(drawableRes).use { input ->
                resolver.openOutputStream(uri)?.use { output ->
                    input.copyTo(output)
                } ?: throw IllegalStateException("Cannot open MediaStore output stream")
            }
            val publishValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            SingleExportResult(success = true, alreadyExists = false)
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            SingleExportResult(success = false, alreadyExists = false)
        }
    }

    private fun existsInMediaStore(
        resolver: android.content.ContentResolver,
        collection: android.net.Uri,
        fileName: String
    ): Boolean {
        return try {
            val projection = arrayOf(MediaStore.Images.Media._ID)
            val selection = "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            val args = arrayOf(fileName, "${GalleryExportSpec.ALBUM_RELATIVE_PATH}%")
            resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                cursor.moveToFirst()
            } == true
        } catch (_: Exception) {
            false
        }
    }

    private fun saveToAppExternalPicturesFallback(
        context: Context,
        @DrawableRes drawableRes: Int,
        fileName: String
    ): SingleExportResult {
        val baseDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: return SingleExportResult(success = false, alreadyExists = false)
        val albumDir = File(baseDir, GalleryExportSpec.ALBUM_NAME).apply { mkdirs() }
        val destFile = File(albumDir, fileName)
        if (destFile.isFile && destFile.length() > 0L) {
            return SingleExportResult(success = true, alreadyExists = true)
        }
        return try {
            context.resources.openRawResource(drawableRes).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            SingleExportResult(success = destFile.isFile && destFile.length() > 0L, alreadyExists = false)
        } catch (_: Exception) {
            destFile.delete()
            SingleExportResult(success = false, alreadyExists = false)
        }
    }
}
