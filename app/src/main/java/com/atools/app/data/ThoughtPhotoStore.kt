package com.atools.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Stores thought photos in app-internal storage. Unlike device icons, a
 * thought photo keeps its full frame (scaled down only to a sane maximum).
 */
class ThoughtPhotoStore(private val context: Context) {
    private val dir: File = File(context.filesDir, "thought_photos").apply { mkdirs() }

    /** Creates an empty file for the camera to write into. */
    fun newCaptureFile(): File = File(dir, "capture_${System.currentTimeMillis()}.jpg")

    /** Decodes, rotates and downscales [source], then saves as JPEG. */
    fun savePhoto(source: File): String? {
        val bitmap = decodeWithRotation(source) ?: return null
        val out = File(dir, "thought_${System.currentTimeMillis()}.jpg")
        FileOutputStream(out).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        }
        bitmap.recycle()
        return out.absolutePath
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).takeIf { it.exists() }?.delete()
        } catch (_: Exception) {
            // Ignore filesystem errors.
        }
    }

    fun load(path: String?, maxSide: Int = 1200): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val largest = maxOf(bounds.outWidth, bounds.outHeight)
            val sample = maxOf(1, largest / maxSide)
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeWithRotation(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / MAX_SIDE)
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val rotation = try {
            when (ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
        if (rotation == 0) return decoded
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        decoded.recycle()
        return rotated
    }

    companion object {
        private const val MAX_SIDE = 1600
    }
}
