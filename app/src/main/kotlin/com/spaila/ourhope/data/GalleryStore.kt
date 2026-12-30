package com.spaila.ourhope.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class GalleryPage(
    val id: Long,
    val title: String,
    val text: String,
    val imageFile: String?
)

// Pages are saved locally in gallery.json; photos are copied at original quality into gallery_photos/
object GalleryStore {
    private const val MAX_DECODE_SIDE = 1600

    private fun file(context: Context) = File(context.filesDir, "gallery.json")
    private fun photosDir(context: Context): File = File(context.filesDir, "gallery_photos").apply {
        if (!exists()) mkdirs()
    }

    fun blankPage(): GalleryPage = GalleryPage(
        id = System.currentTimeMillis(),
        title = "",
        text = "",
        imageFile = null
    )

    fun load(context: Context): List<GalleryPage> {
        val f = file(context)
        if (!f.exists()) return listOf(blankPage())
        val loaded = runCatching {
            val array = JSONArray(f.readText())
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                val img = if (o.has("imageFile") && !o.isNull("imageFile")) {
                    o.getString("imageFile").takeIf { isSafeName(it) }
                } else null
                GalleryPage(
                    id = o.getLong("id"),
                    title = o.optString("title", ""),
                    text = o.optString("text", ""),
                    imageFile = img
                )
            }
        }.getOrElse {
            f.copyTo(File(context.filesDir, "gallery_damaged_${System.currentTimeMillis()}.json"), true)
            emptyList()
        }
        return if (loaded.isEmpty()) listOf(blankPage()) else loaded
    }

    fun save(context: Context, pages: List<GalleryPage>) {
        val safePages = if (pages.isEmpty()) listOf(blankPage()) else pages
        val array = JSONArray()
        safePages.forEach { page ->
            val obj = JSONObject()
                .put("id", page.id)
                .put("title", page.title)
                .put("text", page.text)
            if (page.imageFile != null && isSafeName(page.imageFile)) {
                obj.put("imageFile", page.imageFile)
            } else {
                obj.put("imageFile", JSONObject.NULL)
            }
            array.put(obj)
        }
        val temp = File(context.filesDir, "gallery.tmp")
        temp.writeText(array.toString())
        temp.renameTo(file(context))
    }

    // Copies the original image bytes verbatim into private app storage (no recompression)
    fun copyPhoto(context: Context, uri: Uri): String? {
        val app = context.applicationContext
        val dir = photosDir(app)
        val ext = when (app.contentResolver.getType(uri)?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/jpeg", "image/jpg" -> "jpg"
            else -> "img"
        }
        val finalName = "photo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
        val temp = File(dir, "$finalName.tmp")
        val target = File(dir, finalName)
        return runCatching {
            val stream = app.contentResolver.openInputStream(uri) ?: return null
            stream.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!temp.exists() || temp.length() == 0L) {
                temp.delete()
                return null
            }
            // Verify the copied file is actually a readable image
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                temp.delete()
                return null
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            finalName
        }.getOrElse {
            temp.delete()
            null
        }
    }

    fun deletePhoto(context: Context, filename: String?) {
        if (filename == null || !isSafeName(filename)) return
        val target = File(photosDir(context), filename)
        if (target.exists()) target.delete()
    }

    fun photoFile(context: Context, filename: String?): File? {
        if (filename == null || !isSafeName(filename)) return null
        val f = File(photosDir(context), filename)
        return f.takeIf { it.exists() }
    }

    // Decodes a screen-sized bitmap for smooth viewing while keeping the original file untouched on disk
    fun decodeForDisplay(context: Context, filename: String?): Bitmap? {
        val f = photoFile(context, filename) ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_SIDE)
            }
            val raw = BitmapFactory.decodeFile(f.path, opts) ?: return null
            applyExifRotation(f, raw)
        }.getOrNull()
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val degrees = runCatching {
            val exif = ExifInterface(file.path)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun isSafeName(name: String): Boolean =
        name.isNotBlank() && !name.contains('/') && !name.contains('\\') && !name.contains("..")

    private fun computeSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w > maxSide || h > maxSide) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }
}
