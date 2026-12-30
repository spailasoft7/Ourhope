package com.spaila.ourhope.data

import android.net.Uri
import java.net.URI
import java.net.URLEncoder

data class ResolvedEmbed(
    val originalUrl: String,
    val embedUrl: String?,
    val platform: String,
    val allowEmbed: Boolean,
    val fallbackReason: String? = null
)

object EmbedResolver {
    private val safeIdRegex = Regex("[A-Za-z0-9_-]{4,64}")
    private val numericIdRegex = Regex("[0-9]{4,20}")

    // Hosts that are known to disallow third-party framing via X-Frame-Options / CSP
    private val knownBlockedHosts = setOf(
        "google.com", "www.google.com",
        "github.com", "www.github.com",
        "instagram.com", "www.instagram.com",
        "facebook.com", "www.facebook.com",
        "x.com", "twitter.com",
        "whatsapp.com", "web.whatsapp.com"
    )

    fun validateHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return null
        if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F || it in "\"'<>" }) {
            return null
        }
        val parsed = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        if (!"https".equals(parsed.scheme, ignoreCase = true)) return null
        if (!parsed.userInfo.isNullOrEmpty()) return null
        val host = parsed.host?.lowercase() ?: return null
        if (host.isBlank()) return null
        return host
    }

    fun resolve(rawUrl: String): ResolvedEmbed? {
        val trimmed = rawUrl.trim()
        val host = validateHttpsUrl(trimmed) ?: return null
        val uri = Uri.parse(trimmed)
        val segments = uri.pathSegments

        // 1. YouTube
        if (host == "youtu.be") {
            val id = segments.firstOrNull()?.takeIf { safeIdRegex.matches(it) }
            if (id != null) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://www.youtube-nocookie.com/embed/$id?rel=0&playsinline=1",
                    platform = "YouTube",
                    allowEmbed = true
                )
            }
        }
        if (host in setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com")) {
            val vParam = uri.getQueryParameter("v")?.takeIf { safeIdRegex.matches(it) }
            val pathId = when (segments.firstOrNull()) {
                "embed", "shorts", "live" -> segments.getOrNull(1)?.takeIf { safeIdRegex.matches(it) }
                else -> null
            }
            val id = vParam ?: pathId
            if (id != null) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://www.youtube-nocookie.com/embed/$id?rel=0&playsinline=1",
                    platform = "YouTube",
                    allowEmbed = true
                )
            }
            val listId = uri.getQueryParameter("list")?.takeIf { safeIdRegex.matches(it) }
            if (listId != null) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://www.youtube-nocookie.com/embed/videoseries?list=$listId",
                    platform = "YouTube Playlist",
                    allowEmbed = true
                )
            }
        }

        // 2. Spotify
        if (host == "open.spotify.com") {
            val kind = segments.getOrNull(0)
            val id = segments.getOrNull(1)
            if (kind in setOf("track", "album", "playlist", "episode", "show", "artist") &&
                id != null && safeIdRegex.matches(id)
            ) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://open.spotify.com/embed/$kind/$id",
                    platform = "Spotify",
                    allowEmbed = true
                )
            }
        }

        // 3. Vimeo
        if (host in setOf("vimeo.com", "www.vimeo.com", "player.vimeo.com")) {
            val videoId = if (host == "player.vimeo.com" && segments.getOrNull(0) == "video") {
                segments.getOrNull(1)
            } else {
                segments.firstOrNull()
            }?.takeIf { numericIdRegex.matches(it) }
            if (videoId != null) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://player.vimeo.com/video/$videoId",
                    platform = "Vimeo",
                    allowEmbed = true
                )
            }
        }

        // 4. SoundCloud
        if (host in setOf("soundcloud.com", "www.soundcloud.com", "m.soundcloud.com") && segments.size >= 2) {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            return ResolvedEmbed(
                originalUrl = trimmed,
                embedUrl = "https://w.soundcloud.com/player/?url=$encoded&color=%23e04f91&auto_play=false&show_teaser=true",
                platform = "SoundCloud",
                allowEmbed = true
            )
        }

        // 5. CodePen
        if (host in setOf("codepen.io", "www.codepen.io") && segments.size >= 3 && segments[1] == "pen") {
            val user = segments[0]
            val penId = segments[2]
            if (safeIdRegex.matches(penId)) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://codepen.io/$user/embed/$penId?default-tab=result",
                    platform = "CodePen",
                    allowEmbed = true
                )
            }
        }

        // 6. Canva
        if (host in setOf("canva.com", "www.canva.com") && segments.size >= 2 && segments[0] == "design") {
            val designId = segments[1]
            if (safeIdRegex.matches(designId)) {
                return ResolvedEmbed(
                    originalUrl = trimmed,
                    embedUrl = "https://www.canva.com/design/$designId/view?embed",
                    platform = "Canva",
                    allowEmbed = true
                )
            }
        }

        // 7. Known blocked hosts
        if (host in knownBlockedHosts) {
            return ResolvedEmbed(
                originalUrl = trimmed,
                embedUrl = null,
                platform = host,
                allowEmbed = false,
                fallbackReason = "$host does not allow embedding inside apps. Open it in your browser instead."
            )
        }

        // 8. Generic HTTPS webpage / embeddable URL (attempts sandboxed load with fallback)
        return ResolvedEmbed(
            originalUrl = trimmed,
            embedUrl = trimmed,
            platform = host,
            allowEmbed = true
        )
    }
}
