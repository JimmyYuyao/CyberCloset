package com.wardrobe.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.wardrobe.shared.catalog.GarmentPhoto
import com.wardrobe.shared.catalog.WardrobeError
import com.wardrobe.shared.catalog.analyzeColors
import java.io.File
import java.util.UUID
import kotlin.math.max

internal class PhotoFiles(private val context: Context) {
    private val directory = File(context.filesDir, "wardrobe-photos")

    fun import(uri: Uri): GarmentPhoto {
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory) throw WardrobeError("无法创建照片目录。")
        val copied = File.createTempFile("wardrobe-import-", ".image", context.cacheDir)
        val photo = GarmentPhoto(UUID.randomUUID().toString())
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: throw WardrobeError("无法读取所选照片。")
            stream.use { input ->
                copied.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var written = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        if (written > 48L * 1024 * 1024) throw WardrobeError("此照片超过 48 MB，请选择较小的图片。")
                        output.write(buffer, 0, count)
                    }
                }
            }
            val decoded = scaledBitmap(copied, 1600)
            decoded.useBitmap { original ->
                val oriented = orient(original, copied)
                try {
                    writeJpeg(oriented, file(photo, false), 88)
                    val thumbnail = resize(oriented, 400)
                    try { writeJpeg(thumbnail, file(photo, true), 85) } finally { if (thumbnail !== oriented) thumbnail.recycle() }
                } finally { if (oriented !== original) oriented.recycle() }
            }
            return photo
        } catch (error: Exception) {
            delete(photo)
            throw error
        } finally {
            copied.delete()
        }
    }

    fun analyze(photo: GarmentPhoto) = scaledBitmap(file(photo, true), 64).useBitmap { bitmap ->
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        analyzeColors(pixels, bitmap.width, bitmap.height)
    }

    fun url(photo: GarmentPhoto, thumbnail: Boolean): String = Uri.fromFile(file(photo, thumbnail)).toString()

    fun delete(photo: GarmentPhoto) {
        file(photo, false).delete()
        file(photo, true).delete()
    }

    fun collectUnreferenced(keys: Set<String>) {
        val threshold = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        directory.listFiles().orEmpty().filter {
            it.isFile && it.lastModified() < threshold && it.name.substringBefore('.') !in keys
        }.forEach { it.delete() }
    }

    private fun file(photo: GarmentPhoto, thumbnail: Boolean): File {
        require(Regex("[0-9a-f-]{36}").matches(photo.key))
        return File(directory, if (thumbnail) "${photo.key}.thumb.jpg" else "${photo.key}.jpg")
    }

    private fun scaledBitmap(file: File, edge: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth < 1 || bounds.outHeight < 1) throw WardrobeError("此文件不是可读取的照片。")
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > edge * 2) sample *= 2
        val initial = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw WardrobeError("无法解码此照片。")
        val resized = resize(initial, edge)
        if (resized !== initial) initial.recycle()
        return resized
    }

    private fun resize(bitmap: Bitmap, edge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= edge) return bitmap
        val scale = edge.toFloat() / largest
        return Bitmap.createScaledBitmap(bitmap, max(1, (bitmap.width * scale).toInt()), max(1, (bitmap.height * scale).toInt()), true)
    }

    private fun orient(bitmap: Bitmap, file: File): Bitmap {
        val meta = try { ExifInterface(file) } catch (_: java.io.IOException) { return bitmap }
        val degrees = meta.rotationDegrees
        if (degrees == 0 && !meta.isFlipped) return bitmap
        val matrix = Matrix().apply {
            if (meta.isFlipped) postScale(-1f, 1f)
            if (degrees != 0) postRotate(degrees.toFloat())
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun writeJpeg(bitmap: Bitmap, file: File, quality: Int) {
        file.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it)) throw WardrobeError("无法保存照片。") }
    }

    private inline fun <T> Bitmap.useBitmap(block: (Bitmap) -> T): T = try { block(this) } finally { recycle() }
}
