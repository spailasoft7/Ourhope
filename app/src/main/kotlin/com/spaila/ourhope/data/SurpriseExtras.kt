package com.spaila.ourhope.data

import android.net.Uri
import org.json.JSONObject

// The new surprise types. Returns null for items the original parser should handle.
object SurpriseExtras {
    class Result(val item: SurpriseItem?, val error: String? = null)

    fun parse(o: JSONObject, type: String, number: Int): Result? {
        fun str(key: String) = o.optString(key, "").takeIf { it.isNotBlank() }
        fun colour(key: String) = str(key)?.takeIf { it.matches(Regex("#[0-9a-fA-F]{6}")) }
            ?.let { android.graphics.Color.parseColor(it) }
        fun https(url: String) = url.takeIf {
            it.length <= 2000 && it.startsWith("https://") && !it.any { ch -> ch.isWhitespace() || ch in "\"'<>" }
        }
        fun fail(why: String) = Result(null, "Item #$number $why")
        val height = o.optInt("height", 260).coerceIn(80, 600)
        val caption = str("caption")?.take(500)

        return when {
            // Text or card with your own colours (#RRGGBB) or alignment
            (type == "text" || type == "card") &&
                listOf("background", "textColor", "border", "align").any { o.has(it) } -> {
                val text = str("text")?.take(4000) ?: return fail("needs \"text\".")
                Result(
                    SurpriseItem.Styled(
                        str("title")?.take(120), text, colour("background"), colour("textColor"),
                        colour("border"), str("align") ?: "center"
                    )
                )
            }
            type == "image" && o.has("url") -> {
                val url = https(str("url") ?: "") ?: return fail("image \"url\" must be https.")
                val page = "<img src=\"$url\" alt=\"This image couldn't load\" " +
                    "style=\"width:100%;height:100%;object-fit:contain\">"
                Result(SurpriseItem.Web(page, url, height, script = false, network = true, caption = caption))
            }
            type == "html" -> {
                val html = str("html")?.takeIf { it.length <= 100_000 } ?: return fail("needs \"html\" (up to 100 000 characters).")
                // Nothing may load from outside and no script may run
                val policy = "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; " +
                    "style-src 'unsafe-inline'; img-src data:\">"
                Result(SurpriseItem.Web(policy + html, null, height, script = false, network = false, caption = caption))
            }
            type == "embed" -> {
                val url = https(str("url") ?: "") ?: return fail("embed \"url\" must be https.")
                val player = playerFor(url)
                    ?: return Result(SurpriseItem.LinkItem(url, caption ?: "Open in browser", "This site can't be shown inside the app."))
                val page = "<iframe src=\"$player\" style=\"border:0;width:100%;height:100%\" " +
                    "allow=\"encrypted-media\" allowfullscreen></iframe>"
                Result(SurpriseItem.Web(page, url, height, script = true, network = true, caption = caption))
            }
            else -> null
        }
    }

    // Only YouTube and Spotify are allowed to run as players
    private fun playerFor(url: String): String? {
        val uri = Uri.parse(url)
        val parts = uri.pathSegments
        val id = Regex("[A-Za-z0-9_-]{5,40}")
        fun youTube(v: String?) = v?.takeIf { id.matches(it) }?.let { "https://www.youtube.com/embed/$it" }
        return when (uri.host) {
            "youtu.be" -> youTube(parts.firstOrNull())
            "youtube.com", "www.youtube.com", "m.youtube.com" ->
                youTube(uri.getQueryParameter("v") ?: parts.getOrNull(1)?.takeIf { parts[0] == "shorts" || parts[0] == "embed" })
            "open.spotify.com" ->
                if (parts.size >= 2 && parts[0] in listOf("track", "album", "playlist", "episode") && id.matches(parts[1]))
                    "https://open.spotify.com/embed/${parts[0]}/${parts[1]}" else null
            else -> null
        }
    }
}
