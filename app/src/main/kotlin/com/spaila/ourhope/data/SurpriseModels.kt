package com.spaila.ourhope.data

import android.graphics.Bitmap

enum class CardColor(val key: String) {
    PINK("pink"),
    LAVENDER("lavender"),
    PEACH("peach"),
    MINT("mint"),
    SKY("sky"),
    GOLD("gold");

    companion object {
        fun fromKey(value: String): CardColor? = values().firstOrNull { it.key.equals(value, ignoreCase = true) }
        val allowedKeys: String get() = values().joinToString(", ") { it.key }
    }
}

enum class CardLayout(val key: String) {
    CENTERED("centered"),
    LETTER("letter"),
    BANNER("banner"),
    NOTE("note"),
    LEFT("left"),
    HERO("hero");

    companion object {
        fun fromKey(value: String): CardLayout? = values().firstOrNull { it.key.equals(value, ignoreCase = true) }
        val allowedKeys: String get() = values().joinToString(", ") { it.key }
    }
}

enum class CardStyle(val key: String) {
    PIXEL("pixel"),
    MODERN("modern"),
    MINIMAL("minimal"),
    GRADIENT("gradient"),
    GLASS("glass"),
    CLASSIC("classic");

    companion object {
        fun fromKey(value: String): CardStyle? = values().firstOrNull { it.key.equals(value, ignoreCase = true) }
    }
}

enum class SurpriseAlign(val key: String) {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right"),
    JUSTIFY("justify");

    companion object {
        fun fromKey(value: String?): SurpriseAlign = when (value?.trim()?.lowercase()) {
            "left", "start" -> LEFT
            "right", "end" -> RIGHT
            "justify" -> JUSTIFY
            else -> CENTER
        }
    }
}

enum class TypographyStyle(val key: String) {
    DEFAULT("default"),
    SANS("sans"),
    SERIF("serif"),
    MONO("mono");

    companion object {
        fun fromKey(value: String?): TypographyStyle = when (value?.trim()?.lowercase()) {
            "sans", "sans-serif" -> SANS
            "serif" -> SERIF
            "mono", "monospace", "pixel" -> MONO
            else -> DEFAULT
        }
    }
}

enum class ImageSizeMode(val key: String, val defaultMaxHeightDp: Int) {
    SMALL("small", 180),
    MEDIUM("medium", 280),
    LARGE("large", 400),
    FULL("full", 560),
    AUTO("auto", 320);

    companion object {
        fun fromKey(value: String?): ImageSizeMode =
            values().firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class ImageFitMode(val key: String) {
    CONTAIN("contain"),
    COVER("cover"),
    FILL("fill");

    companion object {
        fun fromKey(value: String?): ImageFitMode = when (value?.trim()?.lowercase()) {
            "cover", "crop" -> COVER
            "fill", "stretch" -> FILL
            else -> CONTAIN
        }
    }
}

enum class LinkStyle(val key: String) {
    PIXEL("pixel"),
    MODERN("modern"),
    PILL("pill"),
    MINIMAL("minimal");

    companion object {
        fun fromKey(value: String?): LinkStyle =
            values().firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: PIXEL
    }
}

sealed class ImageSource {
    data class EmbeddedBitmap(val bitmap: Bitmap) : ImageSource()
    data class RemoteUrl(val url: String) : ImageSource()
}

sealed class SurpriseItem {
    data class TextItem(
        val title: String?,
        val text: String,
        val paragraphs: List<String> = emptyList(),
        val align: SurpriseAlign = SurpriseAlign.LEFT,
        val textColor: Int? = null,
        val titleColor: Int? = null,
        val background: Int? = null,
        val borderColor: Int? = null,
        val fontSizeSp: Int? = null,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val typography: TypographyStyle = TypographyStyle.DEFAULT,
        val usePixelStyle: Boolean = true
    ) : SurpriseItem()

    data class ImageItem(
        val source: ImageSource,
        val caption: String? = null,
        val alt: String? = null,
        val sizeMode: ImageSizeMode = ImageSizeMode.AUTO,
        val maxHeightDp: Int? = null,
        val fitMode: ImageFitMode = ImageFitMode.CONTAIN,
        val align: SurpriseAlign = SurpriseAlign.CENTER,
        val background: Int? = null,
        val borderColor: Int? = null,
        val cornerRadiusDp: Int = 0,
        val usePixelFrame: Boolean = true
    ) : SurpriseItem()

    data class LinkItem(
        val url: String,
        val label: String,
        val description: String? = null,
        val style: LinkStyle = LinkStyle.PIXEL,
        val background: Int? = null,
        val textColor: Int? = null,
        val accentColor: Int? = null,
        val borderColor: Int? = null,
        val align: SurpriseAlign = SurpriseAlign.LEFT
    ) : SurpriseItem()

    data class CardItem(
        val title: String,
        val text: String,
        val subtitle: String? = null,
        val footer: String? = null,
        val color: CardColor = CardColor.PINK,
        val layout: CardLayout = CardLayout.CENTERED,
        val style: CardStyle = CardStyle.PIXEL,
        val background: Int? = null,
        val gradientColors: List<Int> = emptyList(),
        val textColor: Int? = null,
        val titleColor: Int? = null,
        val borderColor: Int? = null,
        val borderWidthDp: Int = 2,
        val cornerRadiusDp: Int = 16,
        val typography: TypographyStyle = TypographyStyle.DEFAULT,
        val align: SurpriseAlign = SurpriseAlign.CENTER,
        val paddingDp: Int = 20
    ) : SurpriseItem()

    data class EmbedItem(
        val url: String,
        val embedUrl: String?,
        val platform: String,
        val title: String? = null,
        val caption: String? = null,
        val heightDp: Int = 260,
        val allowEmbed: Boolean = true,
        val fallbackReason: String? = null
    ) : SurpriseItem()

    data class HtmlItem(
        val sanitizedHtml: String,
        val title: String? = null,
        val caption: String? = null,
        val heightDp: Int = 280,
        val background: Int? = null
    ) : SurpriseItem()

    data class ErrorItem(
        val itemNumber: Int,
        val rawType: String?,
        val message: String,
        val fallbackUrl: String? = null
    ) : SurpriseItem()
}

data class SurpriseData(
    val version: Int,
    val title: String? = null,
    val subtitle: String? = null,
    val background: Int? = null,
    val items: List<SurpriseItem>
)

sealed class SurpriseLoadResult {
    data class Success(val data: SurpriseData) : SurpriseLoadResult()
    data class Error(val message: String) : SurpriseLoadResult()
}
