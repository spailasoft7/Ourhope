package com.spaila.ourhope.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URI

enum class CardColor(val key: String) {
    PINK("pink"),
    LAVENDER("lavender"),
    PEACH("peach"),
    MINT("mint"),
    SKY("sky"),
    GOLD("gold");

    companion object {
        fun fromKey(value: String): CardColor? = values().firstOrNull { it.key == value }
        val allowedKeys: String get() = values().joinToString(", ") { it.key }
    }
}

enum class CardLayout(val key: String) {
    CENTERED("centered"),
    LETTER("letter"),
    BANNER("banner"),
    NOTE("note");

    companion object {
        fun fromKey(value: String): CardLayout? = values().firstOrNull { it.key == value }
        val allowedKeys: String get() = values().joinToString(", ") { it.key }
    }
}

sealed class SurpriseItem {
    data class TextItem(val title: String?, val text: String) : SurpriseItem()
    data class ImageItem(val bitmap: Bitmap, val caption: String?) : SurpriseItem()
    data class LinkItem(val url: String, val label: String, val description: String?) : SurpriseItem()
    data class Styled(
        val title: String?, val text: String, val background: Int?, val textColor: Int?,
        val border: Int?, val align: String
    ) : SurpriseItem()
    data class Web(
        val html: String, val openUrl: String?, val height: Int,
        val script: Boolean, val network: Boolean, val caption: String?
    ) : SurpriseItem()
    data class CardItem(
        val title: String,
        val text: String,
        val color: CardColor,
        val layout: CardLayout
    ) : SurpriseItem()
}

data class SurpriseData(val version: Int, val items: List<SurpriseItem>)

sealed class SurpriseLoadResult {
    data class Success(val data: SurpriseData) : SurpriseLoadResult()
    data class Error(val message: String) : SurpriseLoadResult()
}

// Reads and strictly validates a surprise JSON file in memory without saving anything to disk
object SurpriseParser {
    const val MAX_FILE_BYTES = 5 * 1024 * 1024       // 5 MB max JSON file
    const val MAX_IMAGE_BYTES = 2 * 1024 * 1024      // 2 MB max decoded image
    const val MAX_IMAGE_DIMENSION = 4096             // Prevent decompression bombs
    const val MAX_DECODE_SIDE = 1600                 // Safe in-memory display size
    const val MAX_ITEMS = 50
    const val MAX_TITLE_CHARS = 120
    const val MAX_TEXT_CHARS = 4000
    const val MAX_CAPTION_CHARS = 500
    const val MAX_LABEL_CHARS = 120
    const val MAX_URL_CHARS = 2000

    private val allowedTopKeys = setOf("version", "items")
    private val allowedTextKeys = setOf("type", "title", "text")
    private val allowedImageKeys = setOf("type", "data", "caption")
    private val allowedLinkKeys = setOf("type", "url", "label", "description")
    private val allowedCardKeys = setOf("type", "title", "text", "color", "layout")
    private val allowedImageMimes = setOf("image/png", "image/jpeg", "image/webp", "image/gif")
    private val allowedDataUriMimes = setOf("image/png", "image/jpeg", "image/jpg", "image/webp", "image/gif")

    fun loadFromUri(context: Context, uri: Uri): SurpriseLoadResult {
        val bytes = try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return SurpriseLoadResult.Error("Couldn't open that file. Please try choosing it again.")
            stream.use { readLimited(it, MAX_FILE_BYTES) }
                ?: return SurpriseLoadResult.Error("That surprise file is too large (limit is 5 MB).")
        } catch (_: Exception) {
            return SurpriseLoadResult.Error("Couldn't read that file. Please pick a valid JSON file.")
        }

        if (bytes.isEmpty()) {
            return SurpriseLoadResult.Error("That file is empty.")
        }

        val text = try {
            String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        } catch (_: Exception) {
            return SurpriseLoadResult.Error("That file isn't readable text.")
        }

        return parse(text)
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    fun parse(jsonText: String): SurpriseLoadResult {
        val trimmed = jsonText.trim()
        if (!trimmed.startsWith("{")) {
            return SurpriseLoadResult.Error("That file doesn't look like a surprise JSON file.")
        }
        val root = try {
            JSONObject(trimmed)
        } catch (_: JSONException) {
            return SurpriseLoadResult.Error("That JSON file has a formatting error and couldn't be read.")
        }

        val badTopKey = firstUnexpectedKey(root, allowedTopKeys)
        if (badTopKey != null) {
            return SurpriseLoadResult.Error("Unexpected field \"$badTopKey\" at the top of the file.")
        }

        if (!root.has("version")) {
            return SurpriseLoadResult.Error("The surprise file is missing its \"version\" number.")
        }
        val versionValue = root.opt("version")
        val version = if (versionValue is Int) {
            versionValue
        } else if (versionValue is Long) {
            if (versionValue in Int.MIN_VALUE..Int.MAX_VALUE) versionValue.toInt() else -1
        } else {
            return SurpriseLoadResult.Error("The \"version\" field must be the number 1.")
        }
        if (version != 1) {
            return SurpriseLoadResult.Error("Unsupported surprise file version ($version). Only version 1 is supported.")
        }

        if (!root.has("items")) {
            return SurpriseLoadResult.Error("The surprise file is missing its \"items\" list.")
        }
        val itemsArray = root.opt("items") as? JSONArray
            ?: return SurpriseLoadResult.Error("The \"items\" field must be a list.")

        if (itemsArray.length() == 0) {
            return SurpriseLoadResult.Error("This surprise file doesn't have any items yet.")
        }
        if (itemsArray.length() > MAX_ITEMS) {
            return SurpriseLoadResult.Error("This surprise file has too many items (limit is $MAX_ITEMS).")
        }

        val parsed = ArrayList<SurpriseItem>(itemsArray.length())
        for (i in 0 until itemsArray.length()) {
            val number = i + 1
            val obj = itemsArray.opt(i) as? JSONObject
                ?: return SurpriseLoadResult.Error("Item #$number must be a JSON object.")
            when (val result = parseItem(obj, number)) {
                is ItemResult.Ok -> parsed.add(result.item)
                is ItemResult.Fail -> return SurpriseLoadResult.Error(result.message)
            }
        }

        return SurpriseLoadResult.Success(SurpriseData(version, parsed))
    }

    private sealed class ItemResult {
        data class Ok(val item: SurpriseItem) : ItemResult()
        data class Fail(val message: String) : ItemResult()
    }

    private fun parseItem(obj: JSONObject, number: Int): ItemResult {
        val typeRaw = obj.opt("type") as? String
            ?: return ItemResult.Fail("Item #$number is missing a text \"type\" field.")

        SurpriseExtras.parse(obj, typeRaw, number)?.let {
            return it.item?.let { item -> ItemResult.Ok(item) } ?: ItemResult.Fail(it.error ?: "Unsupported item.")
        }

        return when (typeRaw) {
            "text" -> parseTextItem(obj, number)
            "image" -> parseImageItem(obj, number)
            "link" -> parseLinkItem(obj, number)
            "card" -> parseCardItem(obj, number)
            else -> ItemResult.Fail("Item #$number has an unknown type \"$typeRaw\". Use text, image, link, or card.")
        }
    }

    private fun parseTextItem(obj: JSONObject, number: Int): ItemResult {
        firstUnexpectedKey(obj, allowedTextKeys)?.let {
            return ItemResult.Fail("Item #$number has an unexpected field \"$it\".")
        }
        val title = readOptionalString(obj, "title", MAX_TITLE_CHARS)
            ?: return ItemResult.Fail("Item #$number has an invalid \"title\" (must be text up to $MAX_TITLE_CHARS characters).")

        val text = requiredString(obj, "text", MAX_TEXT_CHARS)
            ?: return ItemResult.Fail("Item #$number needs non-empty \"text\" (up to $MAX_TEXT_CHARS characters).")

        return ItemResult.Ok(SurpriseItem.TextItem(title.value, text))
    }

    private fun parseImageItem(obj: JSONObject, number: Int): ItemResult {
        firstUnexpectedKey(obj, allowedImageKeys)?.let {
            return ItemResult.Fail("Item #$number has an unexpected field \"$it\".")
        }
        val dataRaw = requiredString(obj, "data", MAX_IMAGE_BYTES * 2)
            ?: return ItemResult.Fail("Item #$number needs valid base64 image \"data\".")

        val caption = readOptionalString(obj, "caption", MAX_CAPTION_CHARS)
            ?: return ItemResult.Fail("Item #$number has an invalid \"caption\" (must be text up to $MAX_CAPTION_CHARS characters).")

        val cleanBase64 = if (dataRaw.startsWith("data:", ignoreCase = true)) {
            val comma = dataRaw.indexOf(',')
            if (comma < 0) return ItemResult.Fail("Item #$number has a malformed image data URI.")
            val meta = dataRaw.substring(5, comma).lowercase()
            val semi = meta.indexOf(';')
            if (semi < 0 || !meta.endsWith(";base64")) {
                return ItemResult.Fail("Item #$number image data must be base64 encoded.")
            }
            val mime = meta.substring(0, semi).trim()
            if (mime !in allowedDataUriMimes) {
                return ItemResult.Fail("Item #$number uses an unsupported image type. Use PNG, JPEG, WebP, or GIF.")
            }
            dataRaw.substring(comma + 1)
        } else {
            dataRaw
        }.filterNot { it.isWhitespace() }

        if (cleanBase64.isEmpty()) {
            return ItemResult.Fail("Item #$number image data is empty.")
        }
        val maxEncodedChars = ((MAX_IMAGE_BYTES + 2) / 3) * 4 + 4
        if (cleanBase64.length > maxEncodedChars) {
            return ItemResult.Fail("Item #$number image is too large (limit is 2 MB).")
        }

        val imageBytes = try {
            Base64.decode(cleanBase64, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return ItemResult.Fail("Item #$number image isn't valid base64 data.")
        }

        if (imageBytes.isEmpty() || imageBytes.size > MAX_IMAGE_BYTES) {
            return ItemResult.Fail("Item #$number image is too large (limit is 2 MB).")
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, bounds)
        val mime = bounds.outMimeType?.lowercase()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || mime !in allowedImageMimes) {
            return ItemResult.Fail("Item #$number isn't a valid PNG, JPEG, WebP, or GIF image.")
        }
        if (bounds.outWidth > MAX_IMAGE_DIMENSION || bounds.outHeight > MAX_IMAGE_DIMENSION) {
            return ItemResult.Fail("Item #$number image dimensions are too large (max ${MAX_IMAGE_DIMENSION}px).")
        }

        val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_SIDE)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = try {
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOpts)
        } catch (_: OutOfMemoryError) {
            return ItemResult.Fail("Item #$number image couldn't be loaded safely.")
        } ?: return ItemResult.Fail("Item #$number image couldn't be decoded.")

        return ItemResult.Ok(SurpriseItem.ImageItem(bitmap, caption.value))
    }

    private fun parseLinkItem(obj: JSONObject, number: Int): ItemResult {
        firstUnexpectedKey(obj, allowedLinkKeys)?.let {
            return ItemResult.Fail("Item #$number has an unexpected field \"$it\".")
        }
        val url = requiredString(obj, "url", MAX_URL_CHARS)?.trim()
            ?: return ItemResult.Fail("Item #$number needs a valid \"url\" field.")

        val validHost = validateHttpsUrl(url)
            ?: return ItemResult.Fail("Item #$number link must be a valid https:// address.")

        val labelOpt = readOptionalString(obj, "label", MAX_LABEL_CHARS)
            ?: return ItemResult.Fail("Item #$number has an invalid \"label\" (must be text up to $MAX_LABEL_CHARS characters).")
        val label = labelOpt.value ?: validHost

        val descriptionOpt = readOptionalString(obj, "description", MAX_CAPTION_CHARS)
            ?: return ItemResult.Fail("Item #$number has an invalid \"description\" (must be text up to $MAX_CAPTION_CHARS characters).")
        val description = descriptionOpt.value

        return ItemResult.Ok(SurpriseItem.LinkItem(url, label, description))
    }

    private fun parseCardItem(obj: JSONObject, number: Int): ItemResult {
        firstUnexpectedKey(obj, allowedCardKeys)?.let {
            return ItemResult.Fail("Item #$number has an unexpected field \"$it\".")
        }
        val title = requiredString(obj, "title", MAX_TITLE_CHARS)
            ?: return ItemResult.Fail("Item #$number card needs a non-empty \"title\" (up to $MAX_TITLE_CHARS characters).")

        val text = requiredString(obj, "text", MAX_TEXT_CHARS)
            ?: return ItemResult.Fail("Item #$number card needs non-empty \"text\" (up to $MAX_TEXT_CHARS characters).")

        val colorKey = requiredString(obj, "color", 32)
            ?: return ItemResult.Fail("Item #$number card needs a \"color\" (${CardColor.allowedKeys}).")
        val color = CardColor.fromKey(colorKey)
            ?: return ItemResult.Fail("Item #$number card has an unknown colour \"$colorKey\". Choose: ${CardColor.allowedKeys}.")

        val layoutKey = requiredString(obj, "layout", 32)
            ?: return ItemResult.Fail("Item #$number card needs a \"layout\" (${CardLayout.allowedKeys}).")
        val layout = CardLayout.fromKey(layoutKey)
            ?: return ItemResult.Fail("Item #$number card has an unknown layout \"$layoutKey\". Choose: ${CardLayout.allowedKeys}.")

        return ItemResult.Ok(SurpriseItem.CardItem(title, text, color, layout))
    }

    private fun firstUnexpectedKey(obj: JSONObject, allowed: Set<String>): String? {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k !in allowed) return k
        }
        return null
    }

    private fun requiredString(obj: JSONObject, key: String, maxLen: Int): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val v = obj.opt(key) as? String ?: return null
        if (v.isBlank() || v.length > maxLen) return null
        return v
    }

    private class OptStr(val value: String?)

    private fun readOptionalString(obj: JSONObject, key: String, maxLen: Int): OptStr? {
        if (!obj.has(key) || obj.isNull(key)) return OptStr(null)
        val v = obj.opt(key) as? String ?: return null
        if (v.length > maxLen) return null
        return OptStr(v.takeIf { it.isNotBlank() })
    }

    private fun validateHttpsUrl(raw: String): String? {
        if (raw.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return null
        val parsed = try {
            URI(raw)
        } catch (_: Exception) {
            return null
        }
        if (!"https".equals(parsed.scheme, ignoreCase = true)) return null
        val host = parsed.host ?: return null
        if (host.isBlank()) return null
        return host
    }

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
