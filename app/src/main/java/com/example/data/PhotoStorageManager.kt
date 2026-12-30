package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class PhotoStorageManager(private val context: Context) {

    private val appContext = context.applicationContext

    val photosDir: File
        get() = File(appContext.filesDir, PHOTOS_DIR).apply { mkdirs() }

    val reportsDir: File
        get() = File(appContext.filesDir, REPORTS_DIR).apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(appContext.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }

    fun createTempCameraUri(): Pair<File, Uri> {
        val file = File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file,
        )
        return file to uri
    }

    fun resolvePhotoFile(fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(photosDir, fileName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun fileProviderUriForReport(file: File): Uri =
        FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file,
        )

    suspend fun importAndCompressUri(sourceUri: Uri, maxEdgePx: Int = 1600): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempFile = File(cameraCacheDir, "import_${UUID.randomUUID()}.jpg")
                appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                } ?: error("Unable to open selected image.")

                val savedName = compressAndRotateToInternal(tempFile, maxEdgePx)
                tempFile.delete()
                savedName
            }
        }

    suspend fun finalizeCapturedFile(tempFile: File, maxEdgePx: Int = 1600): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(tempFile.exists() && tempFile.length() > 0L) {
                    "Captured image file is empty."
                }
                val savedName = compressAndRotateToInternal(tempFile, maxEdgePx)
                tempFile.delete()
                savedName
            }
        }

    suspend fun saveAnnotatedBitmap(fileName: String, bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetName = fileName.ifBlank { "fc_${UUID.randomUUID()}.jpg" }
                val dest = File(photosDir, targetName)
                FileOutputStream(dest).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    out.flush()
                }
                targetName
            }
        }

    suspend fun loadBitmapForDisplay(fileName: String, maxEdgePx: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = resolvePhotoFile(fileName) ?: return@withContext null
            decodeSampledBitmap(file, maxEdgePx)
        }

    fun deletePhoto(fileName: String) {
        if (fileName.isBlank()) return
        val file = File(photosDir, fileName)
        if (file.exists()) file.delete()
    }

    fun listGeneratedReports(): List<GeneratedReportFile> {
        return reportsDir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val hint = file.nameWithoutExtension.substringAfter("__", missingDelimiterValue = "")
                GeneratedReportFile(
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    sizeBytes = file.length(),
                    lastModifiedMillis = file.lastModified(),
                    inspectionIdHint = hint,
                )
            } ?: emptyList()
    }

    fun deleteReport(fileName: String): Boolean {
        val file = File(reportsDir, fileName)
        return file.exists() && file.delete()
    }

    private fun compressAndRotateToInternal(sourceFile: File, maxEdgePx: Int): String {
        val rawBitmap = decodeSampledBitmap(sourceFile, maxEdgePx)
            ?: error("Unable to decode image.")
        val rotationDegrees = readExifRotation(sourceFile)
        val rotated = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { if (it !== rawBitmap) rawBitmap.recycle() }
        } else {
            rawBitmap
        }

        val scale = maxEdgePx.toFloat() / max(rotated.width, rotated.height).toFloat()
        val finalBitmap = if (scale < 1f) {
            val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                .also { if (it !== rotated) rotated.recycle() }
        } else {
            rotated
        }

        val fileName = "fc_${UUID.randomUUID().toString().replace("-", "").take(16)}.jpg"
        val dest = File(photosDir, fileName)
        FileOutputStream(dest).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.flush()
        }
        finalBitmap.recycle()
        return fileName
    }

    private fun decodeSampledBitmap(file: File, maxEdgePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxEdgePx * 1.5f) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun readExifRotation(file: File): Float = try {
        val exif = ExifInterface(file.absolutePath)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }

    companion object {
        const val PHOTOS_DIR = "inspection_photos"
        const val REPORTS_DIR = "inspection_reports"
        const val CAMERA_CACHE_DIR = "camera_cache"
    }
}
