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
 * Stores device thumbnails in app-internal storage and trims camera photos
 * down to a small square icon before saving.
 */
class DevicePhotoStore(private val context: Context) {
    private val dir: File = File(context.filesDir, "device_photos").apply { mkdirs() }

    /** Creates an empty file for the camera to write into. */
    fun newCaptureFile(): File = File(dir, "capture_${System.currentTimeMillis()}.jpg")

    /**
     * Decodes [source], center-crops it to a square and writes a 160x160 JPEG.
     * Returns the saved path, or null when the source cannot be decoded.
     */
    fun saveAsIcon(source: File, outputName: String = "device_${System.currentTimeMillis()}.jpg"): String? {
        val bitmap = decodeWithRotation(source) ?: return null
        val side = min(bitmap.width, bitmap.height)
        val left = (bitmap.width - side) / 2
        val top = (bitmap.height - side) / 2
        val square = Bitmap.createBitmap(bitmap, left, top, side, side)
        val icon = Bitmap.createScaledBitmap(square, ICON_SIZE, ICON_SIZE, true)
        val out = File(dir, outputName)
        FileOutputStream(out).use { stream ->
            icon.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        }
        if (square !== bitmap) square.recycle()
        if (icon !== square) icon.recycle()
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

    fun load(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            BitmapFactory.decodeFile(path)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeWithRotation(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sample = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / TARGET_SIDE)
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
        private const val ICON_SIZE = 160
        private const val TARGET_SIDE = 640
    }
}
