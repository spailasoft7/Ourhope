package com.spaila.ourhope.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class RemoteImageResult {
    data class Success(val bitmap: Bitmap) : RemoteImageResult()
    data class Error(val message: String) : RemoteImageResult()
}

/**
 * Safely fetches and validates HTTPS image URLs without assuming every URL is an image.
 */
object RemoteImageLoader {
    private const val MAX_REMOTE_IMAGE_BYTES = 5 * 1024 * 1024
    private const val MAX_REDIRECTS = 3
    private val allowedMimes = setOf("image/png", "image/jpeg", "image/jpg", "image/webp", "image/gif")

    private val cache = object : LruCache<String, Bitmap>(16) {}

    fun clearCache() {
        cache.evictAll()
    }

    fun load(urlString: String): RemoteImageResult {
        cache.get(urlString)?.let { cached ->
            if (!cached.isRecycled) return RemoteImageResult.Success(cached)
            cache.remove(urlString)
        }

        if (EmbedResolver.validateHttpsUrl(urlString) == null) {
            return RemoteImageResult.Error("Image URL must be a valid https:// address.")
        }

        var currentUrl = urlString
        var redirects = 0
        var conn: HttpURLConnection? = null

        try {
            while (true) {
                val url = URL(currentUrl)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "image/png,image/jpeg,image/webp,image/gif,image/*;q=0.8")
                    setRequestProperty("User-Agent", "OurHope-SurpriseViewer/1.0")
                }

                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                        return RemoteImageResult.Error("Image link redirected too many times.")
                    }
                    val resolved = URL(url, location).toString()
                    if (EmbedResolver.validateHttpsUrl(resolved) == null) {
                        return RemoteImageResult.Error("Blocked redirect to non-HTTPS image URL.")
                    }
                    currentUrl = resolved
                    redirects++
                    continue
                }

                if (code !in 200..299) {
                    return RemoteImageResult.Error("Couldn't load image (server returned HTTP $code).")
                }

                val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase()
                if (contentType != null && !contentType.startsWith("image/") && contentType != "application/octet-stream") {
                    return RemoteImageResult.Error("This link returned \"$contentType\" instead of an image.")
                }

                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_REMOTE_IMAGE_BYTES) {
                    return RemoteImageResult.Error("Remote image is too large (limit is 5 MB).")
                }

                val bytes = conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > MAX_REMOTE_IMAGE_BYTES) {
                            return RemoteImageResult.Error("Remote image is too large (limit is 5 MB).")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }

                if (bytes.isEmpty()) {
                    return RemoteImageResult.Error("The image URL returned empty data.")
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val mime = bounds.outMimeType?.lowercase()
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || mime !in allowedMimes) {
                    return RemoteImageResult.Error("This URL does not point to a valid PNG, JPEG, WebP, or GIF image.")
                }
                if (bounds.outWidth > SurpriseParser.MAX_IMAGE_DIMENSION || bounds.outHeight > SurpriseParser.MAX_IMAGE_DIMENSION) {
                    return RemoteImageResult.Error("Image dimensions are too large (max ${SurpriseParser.MAX_IMAGE_DIMENSION}px).")
                }

                val sample = SurpriseParser.computeSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    SurpriseParser.MAX_DECODE_SIDE
                )
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bitmap = try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                } catch (_: OutOfMemoryError) {
                    return RemoteImageResult.Error("Image couldn't be decoded safely (out of memory).")
                } ?: return RemoteImageResult.Error("Image data couldn't be decoded.")

                cache.put(urlString, bitmap)
                return RemoteImageResult.Success(bitmap)
            }
        } catch (e: Exception) {
            return RemoteImageResult.Error("Couldn't load image: ${e.message ?: "network error"}")
        } finally {
            conn?.disconnect()
        }
    }
}
