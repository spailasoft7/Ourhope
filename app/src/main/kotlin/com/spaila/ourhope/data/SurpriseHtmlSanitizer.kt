package com.spaila.ourhope.data

/**
 * Sanitizes creator-supplied HTML for safe rendering inside a sandboxed WebView
 * with JavaScript disabled and a restrictive Content-Security-Policy.
 */
object SurpriseHtmlSanitizer {
    const val MAX_HTML_CHARS = 100_000

    private val blockedPairedTags = listOf(
        "script", "noscript", "iframe", "frame", "frameset",
        "object", "embed", "applet", "base", "form", "textarea", "select"
    )

    private val blockedSingleTags = Regex(
        """<\s*/?\s*(?:script|noscript|iframe|frame|frameset|object|embed|applet|base|meta|link|form|input)\b[^>]*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val inlineEventAttr = Regex(
        """\s+on[a-z0-9_-]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val dangerousUrlAttr = Regex(
        """(\b(?:href|src|xlink:href|action|formaction|poster|data)\s*=\s*)(?:"\s*(?:javascript|vbscript|file|content|data\s*:\s*(?!image/))[^"]*"|'\s*(?:javascript|vbscript|file|content|data\s*:\s*(?!image/))[^']*'|(?:\s*(?:javascript|vbscript|file|content):[^\s>]*))""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val httpUrlInAttr = Regex(
        """(\b(?:href|src|poster)\s*=\s*["'])\s*http://""",
        RegexOption.IGNORE_CASE
    )

    private val cssExpression = Regex(
        """expression\s*\([^)]*\)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val cssDangerousUrl = Regex(
        """url\s*\(\s*['"]?\s*(?:javascript|vbscript|file|content|http:|data\s*:\s*(?!image/))[^)]*\)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val cssImport = Regex(
        """@import\b[^;]*;?""",
        RegexOption.IGNORE_CASE
    )

    fun sanitizeToDocument(rawHtml: String, backgroundHex: String? = null): String {
        var clean = rawHtml.take(MAX_HTML_CHARS)

        // Remove paired dangerous tags and their inner contents
        for (tag in blockedPairedTags) {
            val paired = Regex(
                """<\s*$tag\b[^>]*>.*?<\s*/\s*$tag\s*>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            clean = clean.replace(paired, "")
        }

        // Remove any remaining single/unclosed dangerous tags
        clean = clean.replace(blockedSingleTags, "")

        // Remove inline event handlers (onclick, onload, onerror, etc.)
        clean = clean.replace(inlineEventAttr, "")

        // Neutralize dangerous URI schemes in attributes
        clean = clean.replace(dangerousUrlAttr, "$1\"#blocked\"")

        // Upgrade or block plain http:// attributes (HTTPS only)
        clean = clean.replace(httpUrlInAttr, "$1https://")

        // Sanitize CSS expressions, @import, and non-HTTPS url(...)
        clean = clean.replace(cssExpression, "none")
        clean = clean.replace(cssDangerousUrl, "none")
        clean = clean.replace(cssImport, "")

        val bgStyle = if (backgroundHex != null) "background:$backgroundHex;" else "background:transparent;"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=2.0">
              <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src https: data:; font-src https: data:; media-src https:; connect-src 'none'; script-src 'none'; form-action 'none'; base-uri 'none';">
              <style>
                *, *::before, *::after { box-sizing: border-box; }
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  $bgStyle
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                  overflow-wrap: break-word;
                }
                .surprise-root {
                  padding: 12px;
                  width: 100%;
                }
                img, svg, video { max-width: 100%; height: auto; }
              </style>
            </head>
            <body>
              <div class="surprise-root">$clean</div>
            </body>
            </html>
        """.trimIndent()
    }
}
