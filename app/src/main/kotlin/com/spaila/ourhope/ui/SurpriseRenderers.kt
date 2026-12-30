package com.spaila.ourhope.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.spaila.ourhope.data.*
import java.io.ByteArrayInputStream

private data class PixelCardPalette(
    val bg: Color,
    val header: Color,
    val shade: Color,
    val accent: Color
)

private fun paletteFor(color: CardColor): PixelCardPalette = when (color) {
    CardColor.PINK -> PixelCardPalette(PixelColors.Blush, Color(0xFFFFC1DF), PixelColors.BlushShade, PixelColors.Rose)
    CardColor.LAVENDER -> PixelCardPalette(Color(0xFFF3ECFF), PixelColors.Lavender, Color(0xFFCBB6F7), PixelColors.LavenderAccent)
    CardColor.PEACH -> PixelCardPalette(Color(0xFFFFF1E6), PixelColors.Peach, Color(0xFFF5B790), PixelColors.PeachAccent)
    CardColor.MINT -> PixelCardPalette(Color(0xFFE8FAF2), PixelColors.Mint, Color(0xFF77CCA8), PixelColors.MintInk)
    CardColor.SKY -> PixelCardPalette(Color(0xFFE9F5FF), PixelColors.Sky, Color(0xFF9ACCF7), PixelColors.SkyAccent)
    CardColor.GOLD -> PixelCardPalette(Color(0xFFFFFBE6), PixelColors.Gold, Color(0xFFEED36A), PixelColors.GoldShadow)
}

private fun SurpriseAlign.toTextAlign(): TextAlign = when (this) {
    SurpriseAlign.LEFT -> TextAlign.Start
    SurpriseAlign.CENTER -> TextAlign.Center
    SurpriseAlign.RIGHT -> TextAlign.End
    SurpriseAlign.JUSTIFY -> TextAlign.Justify
}

private fun SurpriseAlign.toHorizontalAlignment(): Alignment.Horizontal = when (this) {
    SurpriseAlign.LEFT, SurpriseAlign.JUSTIFY -> Alignment.Start
    SurpriseAlign.CENTER -> Alignment.CenterHorizontally
    SurpriseAlign.RIGHT -> Alignment.End
}

private fun TypographyStyle.toFontFamily(): FontFamily = when (this) {
    TypographyStyle.DEFAULT, TypographyStyle.SANS -> FontFamily.SansSerif
    TypographyStyle.SERIF -> FontFamily.Serif
    TypographyStyle.MONO -> FontFamily.Monospace
}

private fun ImageFitMode.toContentScale(): ContentScale = when (this) {
    ImageFitMode.CONTAIN -> ContentScale.Fit
    ImageFitMode.COVER -> ContentScale.Crop
    ImageFitMode.FILL -> ContentScale.FillBounds
}

@Composable
fun SurpriseItemView(
    item: SurpriseItem,
    onOpenUrl: (String) -> Unit
) {
    when (item) {
        is SurpriseItem.TextItem -> SurpriseTextView(item)
        is SurpriseItem.ImageItem -> SurpriseImageView(item, onOpenUrl)
        is SurpriseItem.LinkItem -> SurpriseLinkView(item, onOpenUrl)
        is SurpriseItem.CardItem -> SurpriseCardView(item)
        is SurpriseItem.EmbedItem -> SurpriseEmbedView(item, onOpenUrl)
        is SurpriseItem.HtmlItem -> SurpriseHtmlView(item, onOpenUrl)
        is SurpriseItem.ErrorItem -> SurpriseErrorView(item, onOpenUrl)
    }
}

@Composable
private fun SurpriseTextView(item: SurpriseItem.TextItem) {
    if (item.usePixelStyle) {
        PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = PixelColors.Cream,
            accentFrame = PixelColors.BlushShade,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = item.align.toHorizontalAlignment()) {
                if (!item.title.isNullOrBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelIconArt(PixelIcon.SPARKLE, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(14.dp))
                        BasicText(
                            item.title,
                            style = pixelTextStyle(PixelColors.BerryInk, 15.sp, bold = true)
                                .copy(textAlign = item.align.toTextAlign())
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val bodyBlocks = if (item.paragraphs.isNotEmpty()) item.paragraphs else listOf(item.text)
                bodyBlocks.forEachIndexed { idx, para ->
                    if (idx > 0) Spacer(Modifier.height(8.dp))
                    BasicText(
                        para,
                        modifier = Modifier.fillMaxWidth(),
                        style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp)
                            .copy(textAlign = item.align.toTextAlign())
                    )
                }
            }
        }
        return
    }

    val bg = item.background?.let { Color(it) } ?: Color(0xFFFFFBF7)
    val fg = item.textColor?.let { Color(it) } ?: PixelColors.Ink
    val titleFg = item.titleColor?.let { Color(it) } ?: fg
    val border = item.borderColor?.let { Color(it) } ?: PixelColors.BlushShade
    val fontSize = (item.fontSizeSp ?: 15).sp
    val fontFamily = item.typography.toFontFamily()
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.5.dp, border, shape)
            .padding(20.dp),
        horizontalAlignment = item.align.toHorizontalAlignment()
    ) {
        if (!item.title.isNullOrBlank()) {
            BasicText(
                text = item.title,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = titleFg,
                    fontSize = (fontSize.value + 4f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = item.align.toTextAlign()
                )
            )
            Spacer(Modifier.height(10.dp))
        }
        val bodyBlocks = if (item.paragraphs.isNotEmpty()) item.paragraphs else listOf(item.text)
        bodyBlocks.forEachIndexed { idx, para ->
            if (idx > 0) Spacer(Modifier.height(10.dp))
            BasicText(
                text = para,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = fg,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value * 1.5f).sp,
                    fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
                    fontFamily = fontFamily,
                    textAlign = item.align.toTextAlign()
                )
            )
        }
    }
}

@Composable
private fun SurpriseImageView(item: SurpriseItem.ImageItem, onOpenUrl: (String) -> Unit) {
    val maxHeight = (item.maxHeightDp ?: item.sizeMode.defaultMaxHeightDp).dp
    val scale = item.fitMode.toContentScale()

    var remoteBitmap by remember(item.source) { mutableStateOf<Bitmap?>(null) }
    var remoteError by remember(item.source) { mutableStateOf<String?>(null) }
    var isLoading by remember(item.source) { mutableStateOf(item.source is ImageSource.RemoteUrl) }
    var retryTick by remember(item.source) { mutableStateOf(0) }

    LaunchedEffect(item.source, retryTick) {
        if (item.source is ImageSource.RemoteUrl) {
            isLoading = true
            remoteError = null
            val url = item.source.url
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                RemoteImageLoader.load(url)
            }
            when (result) {
                is RemoteImageResult.Success -> {
                    remoteBitmap = result.bitmap
                    remoteError = null
                }
                is RemoteImageResult.Error -> {
                    remoteBitmap = null
                    remoteError = result.message
                }
            }
            isLoading = false
        }
    }

    val activeBitmap: Bitmap? = when (item.source) {
        is ImageSource.EmbeddedBitmap -> item.source.bitmap
        is ImageSource.RemoteUrl -> remoteBitmap
    }

    val contentBlock: @Composable () -> Unit = {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = item.align.toHorizontalAlignment()
        ) {
            when {
                isLoading -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(PixelColors.Blush.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            "LOADING IMAGE...",
                            style = pixelTextStyle(PixelColors.BerryInk, 12.sp, bold = true)
                        )
                    }
                }
                remoteError != null && item.source is ImageSource.RemoteUrl -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(PixelColors.Blush)
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BasicText(
                            remoteError ?: "Image couldn't load.",
                            style = pixelTextStyle(PixelColors.Danger, 12.sp, bold = true)
                                .copy(textAlign = TextAlign.Center)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PixelButton("RETRY", icon = PixelIcon.SPARKLE) { retryTick++ }
                            PixelButton(
                                label = "OPEN LINK",
                                icon = PixelIcon.LINK,
                                fillColor = PixelColors.Plum,
                                glossColor = PixelColors.PlumGloss,
                                shadeColor = PixelColors.PlumShadow
                            ) { onOpenUrl(item.source.url) }
                        }
                    }
                }
                activeBitmap != null -> {
                    val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }
                    val imgShape = RoundedCornerShape(item.cornerRadiusDp.dp)
                    val widthModifier = when (item.sizeMode) {
                        ImageSizeMode.SMALL -> Modifier.widthIn(max = 260.dp)
                        ImageSizeMode.MEDIUM -> Modifier.widthIn(max = 440.dp)
                        ImageSizeMode.LARGE, ImageSizeMode.FULL, ImageSizeMode.AUTO -> Modifier.fillMaxWidth()
                    }
                    Box(
                        modifier = widthModifier
                            .clip(imgShape)
                            .then(
                                if (item.fitMode == ImageFitMode.COVER || item.fitMode == ImageFitMode.FILL) {
                                    Modifier.height(maxHeight)
                                } else {
                                    Modifier.heightIn(max = maxHeight)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = item.alt ?: item.caption ?: "Surprise image",
                            contentScale = scale,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (!item.caption.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                BasicText(
                    item.caption,
                    modifier = Modifier.fillMaxWidth(),
                    style = pixelTextStyle(PixelColors.Ink, 12.sp, lineHeight = 19.sp)
                        .copy(textAlign = item.align.toTextAlign())
                )
            }
        }
    }

    if (item.usePixelFrame) {
        PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = PixelColors.Cream,
            showCornerBlossoms = true,
            contentPadding = PaddingValues(14.dp)
        ) {
            PixelPanel(
                modifier = Modifier.fillMaxWidth(),
                fillColor = PixelColors.Blush,
                innerShade = PixelColors.BlushShade,
                borderDp = 2.dp,
                shadowDp = 2.dp,
                contentPadding = PaddingValues(8.dp)
            ) {
                contentBlock()
            }
        }
    } else {
        val bg = item.background?.let { Color(it) } ?: Color.White
        val border = item.borderColor?.let { Color(it) } ?: PixelColors.BlushShade
        val shape = RoundedCornerShape(item.cornerRadiusDp.coerceAtLeast(12).dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bg)
                .border(1.5.dp, border, shape)
                .padding(12.dp)
        ) {
            contentBlock()
        }
    }
}

@Composable
private fun SurpriseLinkView(item: SurpriseItem.LinkItem, onOpenUrl: (String) -> Unit) {
    when (item.style) {
        LinkStyle.PIXEL -> {
            PixelPanel(
                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(item.url) },
                fillColor = item.background?.let { Color(it) } ?: PixelColors.Blush,
                innerShade = PixelColors.BlushShade,
                accentFrame = item.accentColor?.let { Color(it) } ?: PixelColors.RoseGloss,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelIconArt(
                            PixelIcon.LINK,
                            color = item.accentColor?.let { Color(it) } ?: PixelColors.Rose,
                            accent = PixelColors.Gold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            BasicText(
                                item.label,
                                style = pixelTextStyle(item.textColor?.let { Color(it) } ?: PixelColors.BerryInk, 14.sp, bold = true)
                            )
                            if (!item.description.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                BasicText(
                                    item.description,
                                    style = pixelTextStyle(item.textColor?.let { Color(it) } ?: PixelColors.Ink, 12.sp, lineHeight = 18.sp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            BasicText(item.url, style = pixelTextStyle(PixelColors.SoftInk, 10.sp))
                        }
                    }
                    PixelButton("OPEN", icon = PixelIcon.LINK) { onOpenUrl(item.url) }
                }
            }
        }
        LinkStyle.PILL -> {
            val bg = item.background?.let { Color(it) } ?: PixelColors.Rose
            val fg = item.textColor?.let { Color(it) } ?: Color.White
            val shape = RoundedCornerShape(999.dp)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(bg)
                        .clickable { onOpenUrl(item.url) }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIconArt(PixelIcon.LINK, color = fg, accent = PixelColors.Gold, modifier = Modifier.size(16.dp))
                    BasicText(
                        item.label,
                        style = TextStyle(color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
        LinkStyle.MODERN, LinkStyle.MINIMAL -> {
            val bg = item.background?.let { Color(it) }
                ?: if (item.style == LinkStyle.MINIMAL) Color.White.copy(alpha = 0.85f) else Color.White
            val fg = item.textColor?.let { Color(it) } ?: PixelColors.Ink
            val accent = item.accentColor?.let { Color(it) } ?: PixelColors.Rose
            val border = item.borderColor?.let { Color(it) } ?: accent.copy(alpha = 0.35f)
            val shape = RoundedCornerShape(14.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(bg)
                    .border(1.5.dp, border, shape)
                    .clickable { onOpenUrl(item.url) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(
                        item.label,
                        style = TextStyle(color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    )
                    if (!item.description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        BasicText(
                            item.description,
                            style = TextStyle(color = fg, fontSize = 13.sp, lineHeight = 19.sp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        item.url,
                        style = TextStyle(color = fg.copy(alpha = 0.65f), fontSize = 11.sp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    BasicText("Open", style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun SurpriseCardView(item: SurpriseItem.CardItem) {
    if (item.style == CardStyle.PIXEL) {
        SurpriseCardPixel(item)
        return
    }

    val palette = paletteFor(item.color)
    val fontFamily = item.typography.toFontFamily()
    val shape = RoundedCornerShape(item.cornerRadiusDp.dp)
    val fg = item.textColor?.let { Color(it) } ?: PixelColors.Ink
    val titleFg = item.titleColor?.let { Color(it) } ?: when (item.style) {
        CardStyle.GRADIENT -> Color.White
        else -> palette.accent
    }
    val bodyFg = item.textColor?.let { Color(it) } ?: when (item.style) {
        CardStyle.GRADIENT -> Color.White.copy(alpha = 0.94f)
        else -> fg
    }
    val borderCol = item.borderColor?.let { Color(it) } ?: when (item.style) {
        CardStyle.GLASS -> Color.White.copy(alpha = 0.7f)
        CardStyle.MINIMAL -> Color.Transparent
        else -> palette.shade.copy(alpha = 0.6f)
    }

    val bgModifier = when {
        item.gradientColors.size >= 2 -> Modifier.background(
            Brush.linearGradient(item.gradientColors.map { Color(it) })
        )
        item.background != null -> Modifier.background(Color(item.background))
        item.style == CardStyle.GRADIENT -> Modifier.background(
            Brush.linearGradient(listOf(palette.accent, PixelColors.Plum))
        )
        item.style == CardStyle.GLASS -> Modifier.background(Color.White.copy(alpha = 0.76f))
        item.style == CardStyle.CLASSIC -> Modifier.background(Color(0xFFFFFBF2))
        else -> Modifier.background(Color.White)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(bgModifier)
            .then(
                if (item.borderWidthDp > 0 && borderCol != Color.Transparent) {
                    Modifier.border(item.borderWidthDp.dp, borderCol, shape)
                } else Modifier
            )
            .padding(item.paddingDp.dp),
        horizontalAlignment = item.align.toHorizontalAlignment()
    ) {
        if (!item.subtitle.isNullOrBlank()) {
            BasicText(
                item.subtitle.uppercase(),
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = titleFg.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    fontFamily = fontFamily,
                    textAlign = item.align.toTextAlign()
                )
            )
            Spacer(Modifier.height(6.dp))
        }
        if (item.title.isNotBlank()) {
            BasicText(
                item.title,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = titleFg,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = item.align.toTextAlign()
                )
            )
            Spacer(Modifier.height(10.dp))
        }
        BasicText(
            item.text,
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = bodyFg,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                fontFamily = fontFamily,
                textAlign = item.align.toTextAlign()
            )
        )
        if (!item.footer.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            BasicText(
                item.footer,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = bodyFg.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    fontFamily = fontFamily,
                    textAlign = item.align.toTextAlign()
                )
            )
        }
    }
}

@Composable
private fun SurpriseCardPixel(item: SurpriseItem.CardItem) {
    val palette = paletteFor(item.color)
    when (item.layout) {
        CardLayout.CENTERED, CardLayout.HERO -> PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = palette.bg,
            innerShade = palette.shade,
            accentFrame = palette.accent.copy(alpha = 0.45f),
            showCornerBlossoms = true,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    item.title,
                    style = pixelTextStyle(palette.accent, 17.sp, bold = true)
                        .copy(textAlign = TextAlign.Center)
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(24.dp).height(2.dp).background(palette.accent))
                    PixelIconArt(PixelIcon.HEART, color = palette.accent, accent = PixelColors.Gold, modifier = Modifier.size(12.dp))
                    Box(Modifier.width(24.dp).height(2.dp).background(palette.accent))
                }
                Spacer(Modifier.height(10.dp))
                BasicText(
                    item.text,
                    style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp)
                        .copy(textAlign = TextAlign.Center)
                )
            }
        }
        CardLayout.LETTER -> PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = palette.bg,
            innerShade = palette.shade,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val step = 22.dp.toPx()
                        var y = 44.dp.toPx()
                        while (y < size.height) {
                            drawRect(palette.shade.copy(alpha = 0.45f), Offset(0f, y), Size(size.width, 1.5.dp.toPx()))
                            y += step
                        }
                    }
            ) {
                Box(Modifier.fillMaxWidth().height(5.dp).background(palette.accent))
                Spacer(Modifier.height(10.dp))
                BasicText(item.title, style = pixelTextStyle(palette.accent, 16.sp, bold = true))
                Spacer(Modifier.height(8.dp))
                BasicText(item.text, style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp))
            }
        }
        CardLayout.BANNER -> PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = PixelColors.Cream,
            contentPadding = PaddingValues(0.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(3.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(palette.header)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelIconArt(PixelIcon.STAR, color = PixelColors.Ink, accent = PixelColors.Gold, modifier = Modifier.size(14.dp))
                        BasicText(item.title, style = pixelTextStyle(PixelColors.Ink, 15.sp, bold = true))
                    }
                }
                Box(Modifier.fillMaxWidth().height(3.dp).background(PixelColors.Ink))
                BasicText(
                    item.text,
                    modifier = Modifier.padding(18.dp),
                    style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp)
                )
            }
        }
        CardLayout.NOTE, CardLayout.LEFT -> PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = palette.bg,
            innerShade = palette.shade,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .width(64.dp)
                        .height(12.dp)
                        .drawBehind {
                            drawSteppedRect(PixelColors.Ink, 0f, 0f, size.width, size.height, 2.dp.toPx())
                            drawSteppedRect(palette.header, 2.dp.toPx(), 2.dp.toPx(), size.width - 4.dp.toPx(), size.height - 4.dp.toPx(), 1f)
                        }
                )
                Spacer(Modifier.height(10.dp))
                BasicText(item.title, modifier = Modifier.fillMaxWidth(), style = pixelTextStyle(palette.accent, 15.sp, bold = true))
                Spacer(Modifier.height(6.dp))
                BasicText(item.text, modifier = Modifier.fillMaxWidth(), style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SurpriseEmbedView(item: SurpriseItem.EmbedItem, onOpenUrl: (String) -> Unit) {
    var embedFailed by remember(item.url) { mutableStateOf(!item.allowEmbed || item.embedUrl == null) }
    var failureReason by remember(item.url) { mutableStateOf(item.fallbackReason) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(item.url) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.5.dp, PixelColors.BlushShade, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                BasicText(
                    item.title ?: item.platform,
                    style = TextStyle(color = PixelColors.BerryInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
                if (!item.caption.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        item.caption,
                        style = TextStyle(color = PixelColors.SoftInk, fontSize = 12.sp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PixelColors.Blush)
                    .clickable { onOpenUrl(item.url) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                BasicText(
                    "Open in Browser",
                    style = TextStyle(color = PixelColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        if (embedFailed || item.embedUrl == null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PixelColors.Blush)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(
                    failureReason ?: "${item.platform} couldn't be embedded directly inside the app.",
                    style = TextStyle(color = PixelColors.Ink, fontSize = 13.sp, textAlign = TextAlign.Center)
                )
                PixelButton("OPEN IN BROWSER", icon = PixelIcon.LINK) { onOpenUrl(item.url) }
            }
        } else {
            val targetEmbedUrl = item.embedUrl
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(item.heightDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF14111E))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = false
                                databaseEnabled = false
                                allowFileAccess = false
                                allowContentAccess = false
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
                                setGeolocationEnabled(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val reqUrl = request?.url?.toString() ?: return true
                                    if (request.isForMainFrame && EmbedResolver.validateHttpsUrl(reqUrl) != null) {
                                        onOpenUrl(reqUrl)
                                        return true
                                    }
                                    return !reqUrl.startsWith("https://", ignoreCase = true)
                                }

                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                    val scheme = request?.url?.scheme?.lowercase()
                                    if (scheme != "https" && scheme != "data" && scheme != "about") {
                                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                    return null
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame == true) {
                                        embedFailed = true
                                        failureReason = "Couldn't load embedded ${item.platform} content."
                                    }
                                }

                                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                                    if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                        embedFailed = true
                                        failureReason = "${item.platform} blocked embedding (HTTP ${errorResponse?.statusCode})."
                                    }
                                }

                                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                    embedFailed = true
                                    failureReason = "Embedded viewer stopped unexpectedly."
                                    return true
                                }
                            }
                            loadUrl(targetEmbedUrl)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SurpriseHtmlView(item: SurpriseItem.HtmlItem, onOpenUrl: (String) -> Unit) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(item.sanitizedHtml) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    val shape = RoundedCornerShape(16.dp)
    val bg = item.background?.let { Color(it) } ?: Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.5.dp, PixelColors.BlushShade, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!item.title.isNullOrBlank()) {
            BasicText(
                item.title,
                style = TextStyle(color = PixelColors.BerryInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(item.heightDp.dp)
                .clip(RoundedCornerShape(12.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.apply {
                            javaScriptEnabled = false
                            domStorageEnabled = false
                            databaseEnabled = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            setGeolocationEnabled(false)
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val reqUrl = request?.url?.toString() ?: return true
                                if (EmbedResolver.validateHttpsUrl(reqUrl) != null) {
                                    onOpenUrl(reqUrl)
                                }
                                return true
                            }

                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                val scheme = request?.url?.scheme?.lowercase()
                                if (scheme != "https" && scheme != "data" && scheme != "about") {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                return null
                            }
                        }
                        loadDataWithBaseURL("https://surprise.invalid/", item.sanitizedHtml, "text/html", "UTF-8", null)
                    }
                }
            )
        }
        if (!item.caption.isNullOrBlank()) {
            BasicText(
                item.caption,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(color = PixelColors.SoftInk, fontSize = 12.sp, textAlign = TextAlign.Center)
            )
        }
    }
}

@Composable
private fun SurpriseErrorView(item: SurpriseItem.ErrorItem, onOpenUrl: (String) -> Unit) {
    PixelPanel(
        modifier = Modifier.fillMaxWidth(),
        fillColor = PixelColors.Blush,
        borderColor = PixelColors.Danger,
        shadowDp = 2.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(
                item.message,
                style = pixelTextStyle(PixelColors.Danger, 12.sp, bold = true)
                    .copy(textAlign = TextAlign.Center)
            )
            if (item.fallbackUrl != null) {
                PixelButton("OPEN LINK", icon = PixelIcon.LINK) { onOpenUrl(item.fallbackUrl) }
            }
        }
    }
}
