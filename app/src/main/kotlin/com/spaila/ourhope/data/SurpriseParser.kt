package com.spaila.ourhope.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * Reads and validates surprise JSON files in memory without saving anything to disk.
 * Backward compatible with v1 format and supports universal v2 content types:
 * text, image (base64 or HTTPS URL), link, card (pixel or custom modern styles), embed, html, and mixed.
 */
object SurpriseParser {
    const val MAX_FILE_BYTES = 5 * 1024 * 1024       // 5 MB max JSON file
    const val MAX_IMAGE_BYTES = 2 * 1024 * 1024      // 2 MB max decoded base64 image
    const val MAX_IMAGE_DIMENSION = 4096             // Prevent decompression bombs
    const val MAX_DECODE_SIDE = 1600                 // Safe in-memory display size
    const val MAX_ITEMS = 50
    const val MAX_TITLE_CHARS = 160
    const val MAX_TEXT_CHARS = 6000
    const val MAX_CAPTION_CHARS = 500
    const val MAX_LABEL_CHARS = 120
    const val MAX_URL_CHARS = 2000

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

        val version = if (root.has("version")) {
            when (val v = root.opt("version")) {
                is Int -> v
                is Long -> if (v in Int.MIN_VALUE..Int.MAX_VALUE) v.toInt() else -1
                else -> return SurpriseLoadResult.Error("The \"version\" field must be a number (1 or 2).")
            }
        } else {
            1
        }
        if (version !in 1..2) {
            return SurpriseLoadResult.Error("Unsupported surprise file version ($version). Use version 1 or 2.")
        }

        val topTitle = readOptionalString(root, "title", MAX_TITLE_CHARS)?.value
        val topSubtitle = readOptionalString(root, "subtitle", MAX_CAPTION_CHARS)?.value
        val topBackground = parseHexColor(root, "background")

        // Support either {"items": [...]} or a single-item root object {"type": "..."}
        val itemsArray: JSONArray = when {
            root.has("items") -> {
                root.opt("items") as? JSONArray
                    ?: return SurpriseLoadResult.Error("The \"items\" field must be a list.")
            }
            root.has("type") -> {
                JSONArray().put(root)
            }
            else -> {
                return SurpriseLoadResult.Error("The surprise file is missing its \"items\" list.")
            }
        }

        if (itemsArray.length() == 0) {
            return SurpriseLoadResult.Error("This surprise file doesn't have any items yet.")
        }
        if (itemsArray.length() > MAX_ITEMS) {
            return SurpriseLoadResult.Error("This surprise file has too many items (limit is $MAX_ITEMS).")
        }

        val flattened = flattenItems(itemsArray)
        if (flattened.isEmpty()) {
            return SurpriseLoadResult.Error("This surprise file doesn't have any items yet.")
        }
        if (flattened.size > MAX_ITEMS) {
            return SurpriseLoadResult.Error("This surprise file has too many items (limit is $MAX_ITEMS).")
        }

        val parsed = ArrayList<SurpriseItem>(flattened.size)
        var firstError: String? = null
        var validCount = 0

        flattened.forEachIndexed { idx, element ->
            val number = idx + 1
            val obj = element as? JSONObject
            if (obj == null) {
                val msg = "Item #$number must be a JSON object."
                if (firstError == null) firstError = msg
                parsed.add(SurpriseItem.ErrorItem(number, null, msg))
            } else {
                when (val result = parseItem(obj, number)) {
                    is ItemResult.Ok -> {
                        validCount++
                        parsed.add(result.item)
                    }
                    is ItemResult.Fail -> {
                        if (firstError == null) firstError = result.message
                        parsed.add(
                            SurpriseItem.ErrorItem(
                                itemNumber = number,
                                rawType = obj.opt("type") as? String,
                                message = result.message,
                                fallbackUrl = (obj.opt("url") as? String)?.takeIf { EmbedResolver.validateHttpsUrl(it) != null }
                            )
                        )
                    }
                }
            }
        }

        // If every single item failed, surface the error directly on the locked gift screen
        if (validCount == 0 && firstError != null) {
            return SurpriseLoadResult.Error(firstError!!)
        }

        return SurpriseLoadResult.Success(
            SurpriseData(
                version = version,
                title = topTitle,
                subtitle = topSubtitle,
                background = topBackground,
                items = parsed
            )
        )
    }

    // Allows "type": "mixed" with nested "items" as well as flat "items" arrays
    private fun flattenItems(array: JSONArray): List<Any?> {
        val out = ArrayList<Any?>(array.length())
        for (i in 0 until array.length()) {
            val el = array.opt(i)
            if (el is JSONObject && (el.opt("type") as? String)?.equals("mixed", ignoreCase = true) == true) {
                val nested = el.opt("items") as? JSONArray
                if (nested != null && nested.length() > 0) {
                    for (j in 0 until nested.length()) {
                        out.add(nested.opt(j))
                    }
                } else {
                    out.add(el)
                }
            } else {
                out.add(el)
            }
        }
        return out
    }

    private sealed class ItemResult {
        data class Ok(val item: SurpriseItem) : ItemResult()
        data class Fail(val message: String) : ItemResult()
    }

    private fun parseItem(obj: JSONObject, number: Int): ItemResult {
        val typeRaw = (obj.opt("type") as? String)?.trim()?.lowercase()
            ?: return ItemResult.Fail("Item #$number is missing a text \"type\" field.")

        return when (typeRaw) {
            "text" -> parseTextItem(obj, number)
            "image" -> parseImageItem(obj, number)
            "link" -> parseLinkItem(obj, number)
            "card" -> parseCardItem(obj, number)
            "embed" -> parseEmbedItem(obj, number)
            "html" -> parseHtmlItem(obj, number)
            else -> ItemResult.Fail(
                "Item #$number has an unknown type \"$typeRaw\". Use text, image, link, card, embed, html, or mixed."
            )
        }
    }

    private fun parseTextItem(obj: JSONObject, number: Int): ItemResult {
        val title = (readOptionalString(obj, "title", MAX_TITLE_CHARS)
            ?: readOptionalString(obj, "heading", MAX_TITLE_CHARS))
            ?.value

        val paragraphs = mutableListOf<String>()
        val paraArr = obj.optJSONArray("paragraphs")
        if (paraArr != null) {
            for (i in 0 until paraArr.length()) {
                val p = paraArr.optString(i, "").trim()
                if (p.isNotEmpty()) paragraphs.add(p.take(MAX_TEXT_CHARS))
            }
        }

        val rawText = (readOptionalString(obj, "text", MAX_TEXT_CHARS)?.value
            ?: readOptionalString(obj, "body", MAX_TEXT_CHARS)?.value)

        val text = rawText ?: paragraphs.joinToString("\n\n")
        if (text.isBlank()) {
            return ItemResult.Fail("Item #$number needs non-empty \"text\" or \"paragraphs\".")
        }

        val background = parseHexColor(obj, "background") ?: parseHexColor(obj, "backgroundColor")
        val textColor = parseHexColor(obj, "textColor") ?: parseHexColor(obj, "color")
        val titleColor = parseHexColor(obj, "titleColor")
        val borderColor = parseHexColor(obj, "border") ?: parseHexColor(obj, "borderColor")
        val align = SurpriseAlign.fromKey(obj.optString("align", "left"))
        val fontSizeSp = obj.optInt("fontSize", 0).takeIf { it in 10..42 }
        val bold = obj.optBoolean("bold", false)
        val italic = obj.optBoolean("italic", false)
        val typography = TypographyStyle.fromKey(obj.optString("typography", obj.optString("font", "default")))

        val hasCustomStyling = listOf(
            "background", "backgroundColor", "textColor", "color", "titleColor",
            "border", "borderColor", "align", "fontSize", "bold", "italic",
            "typography", "font", "style"
        ).any { obj.has(it) } && obj.optString("style", "").lowercase() != "pixel"

        return ItemResult.Ok(
            SurpriseItem.TextItem(
                title = title,
                text = text,
                paragraphs = paragraphs,
                align = align,
                textColor = textColor,
                titleColor = titleColor,
                background = background,
                borderColor = borderColor,
                fontSizeSp = fontSizeSp,
                bold = bold,
                italic = italic,
                typography = typography,
                usePixelStyle = !hasCustomStyling
            )
        )
    }

    private fun parseImageItem(obj: JSONObject, number: Int): ItemResult {
        val caption = readOptionalString(obj, "caption", MAX_CAPTION_CHARS)?.value
        val alt = readOptionalString(obj, "alt", MAX_CAPTION_CHARS)?.value
        val sizeMode = ImageSizeMode.fromKey(obj.optString("size", "auto"))
        val maxHeightDp = obj.optInt("maxHeight", obj.optInt("height", 0))
            .takeIf { it in 80..900 }
        val fitMode = ImageFitMode.fromKey(obj.optString("fit", obj.optString("scale", "contain")))
        val align = SurpriseAlign.fromKey(obj.optString("align", "center"))
        val background = parseHexColor(obj, "background") ?: parseHexColor(obj, "backgroundColor")
        val borderColor = parseHexColor(obj, "border") ?: parseHexColor(obj, "borderColor")
        val cornerRadiusDp = obj.optInt("cornerRadius", 0).coerceIn(0, 48)
        val usePixelFrame = obj.optString("style", "pixel").lowercase() != "modern" &&
            background == null && cornerRadiusDp == 0

        val urlRaw = readOptionalString(obj, "url", MAX_URL_CHARS)?.value?.trim()
            ?: readOptionalString(obj, "src", MAX_URL_CHARS)?.value?.trim()

        if (urlRaw != null) {
            if (EmbedResolver.validateHttpsUrl(urlRaw) == null) {
                return ItemResult.Fail("Item #$number image \"url\" must be a valid https:// address.")
            }
            return ItemResult.Ok(
                SurpriseItem.ImageItem(
                    source = ImageSource.RemoteUrl(urlRaw),
                    caption = caption,
                    alt = alt,
                    sizeMode = sizeMode,
                    maxHeightDp = maxHeightDp,
                    fitMode = fitMode,
                    align = align,
                    background = background,
                    borderColor = borderColor,
                    cornerRadiusDp = cornerRadiusDp,
                    usePixelFrame = usePixelFrame
                )
            )
        }

        val dataRaw = requiredString(obj, "data", MAX_IMAGE_BYTES * 2)
            ?: requiredString(obj, "base64", MAX_IMAGE_BYTES * 2)
            ?: return ItemResult.Fail("Item #$number image needs either base64 \"data\" or an https:// \"url\".")

        val bitmap = decodeBase64Bitmap(dataRaw, number)
            ?: return ItemResult.Fail("Item #$number isn't a valid PNG, JPEG, WebP, or GIF base64 image (max 2 MB).")

        return ItemResult.Ok(
            SurpriseItem.ImageItem(
                source = ImageSource.EmbeddedBitmap(bitmap),
                caption = caption,
                alt = alt,
                sizeMode = sizeMode,
                maxHeightDp = maxHeightDp,
                fitMode = fitMode,
                align = align,
                background = background,
                borderColor = borderColor,
                cornerRadiusDp = cornerRadiusDp,
                usePixelFrame = usePixelFrame
            )
        )
    }

    private fun decodeBase64Bitmap(dataRaw: String, number: Int): Bitmap? {
        val cleanBase64 = if (dataRaw.startsWith("data:", ignoreCase = true)) {
            val comma = dataRaw.indexOf(',')
            if (comma < 0) return null
            val meta = dataRaw.substring(5, comma).lowercase()
            val semi = meta.indexOf(';')
            if (semi < 0 || !meta.endsWith(";base64")) return null
            val mime = meta.substring(0, semi).trim()
            if (mime !in allowedDataUriMimes) return null
            dataRaw.substring(comma + 1)
        } else {
            dataRaw
        }.filterNot { it.isWhitespace() }

        if (cleanBase64.isEmpty()) return null
        val maxEncodedChars = ((MAX_IMAGE_BYTES + 2) / 3) * 4 + 4
        if (cleanBase64.length > maxEncodedChars) return null

        val imageBytes = try {
            Base64.decode(cleanBase64, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return null
        }

        if (imageBytes.isEmpty() || imageBytes.size > MAX_IMAGE_BYTES) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, bounds)
        val mime = bounds.outMimeType?.lowercase()
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || mime !in allowedImageMimes) return null
        if (bounds.outWidth > MAX_IMAGE_DIMENSION || bounds.outHeight > MAX_IMAGE_DIMENSION) return null

        val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_SIDE)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun parseLinkItem(obj: JSONObject, number: Int): ItemResult {
        val url = requiredString(obj, "url", MAX_URL_CHARS)?.trim()
            ?: return ItemResult.Fail("Item #$number link needs a valid \"url\" field.")

        val validHost = EmbedResolver.validateHttpsUrl(url)
            ?: return ItemResult.Fail("Item #$number link must be a valid https:// address.")

        val label = readOptionalString(obj, "label", MAX_LABEL_CHARS)?.value ?: validHost
        val description = readOptionalString(obj, "description", MAX_CAPTION_CHARS)?.value
        val style = LinkStyle.fromKey(obj.optString("style", "pixel"))
        val background = parseHexColor(obj, "background") ?: parseHexColor(obj, "backgroundColor")
        val textColor = parseHexColor(obj, "textColor")
        val accentColor = parseHexColor(obj, "accentColor") ?: parseHexColor(obj, "color")
        val borderColor = parseHexColor(obj, "border") ?: parseHexColor(obj, "borderColor")
        val align = SurpriseAlign.fromKey(obj.optString("align", "left"))

        return ItemResult.Ok(
            SurpriseItem.LinkItem(
                url = url,
                label = label,
                description = description,
                style = style,
                background = background,
                textColor = textColor,
                accentColor = accentColor,
                borderColor = borderColor,
                align = align
            )
        )
    }

    private fun parseCardItem(obj: JSONObject, number: Int): ItemResult {
        val title = readOptionalString(obj, "title", MAX_TITLE_CHARS)?.value ?: ""
        val text = requiredString(obj, "text", MAX_TEXT_CHARS)
            ?: readOptionalString(obj, "body", MAX_TEXT_CHARS)?.value
            ?: return ItemResult.Fail("Item #$number card needs non-empty \"text\".")

        val subtitle = readOptionalString(obj, "subtitle", MAX_TITLE_CHARS)?.value
        val footer = readOptionalString(obj, "footer", MAX_CAPTION_CHARS)?.value

        val colorKey = obj.optString("color", "pink").trim()
        val color = CardColor.fromKey(colorKey) ?: CardColor.PINK

        val layoutKey = obj.optString("layout", "centered").trim()
        val layout = CardLayout.fromKey(layoutKey) ?: CardLayout.CENTERED

        val background = parseHexColor(obj, "background") ?: parseHexColor(obj, "backgroundColor")
        val textColor = parseHexColor(obj, "textColor")
        val titleColor = parseHexColor(obj, "titleColor")
        val borderColor = parseHexColor(obj, "border") ?: parseHexColor(obj, "borderColor")
        val borderWidthDp = obj.optInt("borderWidth", 2).coerceIn(0, 8)
        val cornerRadiusDp = obj.optInt("cornerRadius", 16).coerceIn(0, 48)
        val paddingDp = obj.optInt("padding", 20).coerceIn(8, 48)
        val typography = TypographyStyle.fromKey(obj.optString("typography", obj.optString("font", "default")))
        val align = SurpriseAlign.fromKey(
            obj.optString("align", if (layout == CardLayout.CENTERED || layout == CardLayout.HERO) "center" else "left")
        )

        val gradientColors = mutableListOf<Int>()
        val gradArr = obj.optJSONArray("gradient")
        if (gradArr != null) {
            for (i in 0 until gradArr.length()) {
                parseHexString(gradArr.optString(i, ""))?.let { gradientColors.add(it) }
            }
        }

        val explicitStyle = CardStyle.fromKey(obj.optString("style", ""))
        val hasCustomVisuals = background != null || gradientColors.size >= 2 || textColor != null ||
            titleColor != null || borderColor != null || obj.has("cornerRadius") ||
            obj.has("typography") || obj.has("font") || layout == CardLayout.LEFT || layout == CardLayout.HERO

        val style = explicitStyle ?: if (hasCustomVisuals) CardStyle.MODERN else CardStyle.PIXEL

        // Preserve strict v1 error feedback if it's a pure v1 card with invalid color/layout
        if (style == CardStyle.PIXEL && !hasCustomVisuals) {
            if (title.isBlank()) {
                return ItemResult.Fail("Item #$number card needs a non-empty \"title\" (up to $MAX_TITLE_CHARS characters).")
            }
            if (obj.has("color") && CardColor.fromKey(colorKey) == null) {
                return ItemResult.Fail("Item #$number card has an unknown colour \"$colorKey\". Choose: ${CardColor.allowedKeys}.")
            }
            if (obj.has("layout") && CardLayout.fromKey(layoutKey) == null) {
                return ItemResult.Fail("Item #$number card has an unknown layout \"$layoutKey\". Choose: ${CardLayout.allowedKeys}.")
            }
        }

        return ItemResult.Ok(
            SurpriseItem.CardItem(
                title = title,
                text = text,
                subtitle = subtitle,
                footer = footer,
                color = color,
                layout = layout,
                style = style,
                background = background,
                gradientColors = gradientColors,
                textColor = textColor,
                titleColor = titleColor,
                borderColor = borderColor,
                borderWidthDp = borderWidthDp,
                cornerRadiusDp = cornerRadiusDp,
                typography = typography,
                align = align,
                paddingDp = paddingDp
            )
        )
    }

    private fun parseEmbedItem(obj: JSONObject, number: Int): ItemResult {
        val url = requiredString(obj, "url", MAX_URL_CHARS)?.trim()
            ?: return ItemResult.Fail("Item #$number embed needs an https:// \"url\".")

        val resolved = EmbedResolver.resolve(url)
            ?: return ItemResult.Fail("Item #$number embed \"url\" must be a valid https:// address.")

        val title = readOptionalString(obj, "title", MAX_TITLE_CHARS)?.value
        val caption = readOptionalString(obj, "caption", MAX_CAPTION_CHARS)?.value
        val heightDp = obj.optInt("height", if (resolved.platform == "Spotify") 180 else 280)
            .coerceIn(100, 640)

        return ItemResult.Ok(
            SurpriseItem.EmbedItem(
                url = resolved.originalUrl,
                embedUrl = resolved.embedUrl,
                platform = resolved.platform,
                title = title,
                caption = caption,
                heightDp = heightDp,
                allowEmbed = resolved.allowEmbed,
                fallbackReason = resolved.fallbackReason
            )
        )
    }

    private fun parseHtmlItem(obj: JSONObject, number: Int): ItemResult {
        val rawHtml = requiredString(obj, "html", SurpriseHtmlSanitizer.MAX_HTML_CHARS)
            ?: return ItemResult.Fail("Item #$number needs non-empty \"html\" (up to ${SurpriseHtmlSanitizer.MAX_HTML_CHARS} characters).")

        val title = readOptionalString(obj, "title", MAX_TITLE_CHARS)?.value
        val caption = readOptionalString(obj, "caption", MAX_CAPTION_CHARS)?.value
        val heightDp = obj.optInt("height", 280).coerceIn(80, 720)
        val bgHex = obj.optString("background", "").trim().takeIf { parseHexString(it) != null }
        val bgInt = bgHex?.let { parseHexString(it) }

        val sanitized = SurpriseHtmlSanitizer.sanitizeToDocument(rawHtml, bgHex)
        return ItemResult.Ok(
            SurpriseItem.HtmlItem(
                sanitizedHtml = sanitized,
                title = title,
                caption = caption,
                heightDp = heightDp,
                background = bgInt
            )
        )
    }

    private fun parseHexColor(obj: JSONObject, key: String): Int? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.optString(key, "").trim()
        return parseHexString(raw)
    }

    private fun parseHexString(raw: String): Int? {
        if (!raw.matches(Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})"))) return null
        return try {
            AndroidColor.parseColor(raw)
        } catch (_: IllegalArgumentException) {
            null
        }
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

    fun computeSampleSize(width: Int, height: Int, maxSide: Int): Int {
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
