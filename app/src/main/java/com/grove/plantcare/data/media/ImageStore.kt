package com.grove.plantcare.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ImageStore(private val context: Context) {
    private val photosDir: File
        get() = File(context.filesDir, "plant_photos").apply { mkdirs() }

    private val captureDir: File
        get() = File(context.cacheDir, "camera").apply { mkdirs() }

    fun createCaptureTarget(): Pair<File, Uri> {
        val file = File(captureDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun persistFromUri(uri: Uri): String {
        val dest = File(photosDir, "plant_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to read image" }
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        compressInPlace(dest)
        return dest.absolutePath
    }

    fun persistFromFile(file: File): String {
        val dest = File(photosDir, "plant_${UUID.randomUUID()}.jpg")
        file.copyTo(dest, overwrite = true)
        compressInPlace(dest)
        return dest.absolutePath
    }

    fun photosDirectory(): File = photosDir

    fun clearAllPhotos() {
        photosDir.listFiles()?.forEach { it.delete() }
    }

    fun jpegBytesForUpload(path: String): ByteArray {
        val file = File(path)
        compressInPlace(file, maxSide = 1280, quality = 90)
        return file.readBytes()
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    private fun compressInPlace(file: File, maxSide: Int = 1600, quality: Int = 88) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val largest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        val sample = generateSequence(1) { it * 2 }.first { largest / it <= maxSide * 2 }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return
        val scaled = scale(bitmap, maxSide)
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
    }

    private fun scale(bitmap: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
