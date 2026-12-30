package com.spaila.ourhope.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spaila.ourhope.data.CardColor
import com.spaila.ourhope.data.CardLayout
import com.spaila.ourhope.data.SurpriseData
import com.spaila.ourhope.data.SurpriseItem
import com.spaila.ourhope.data.SurpriseLoadResult
import com.spaila.ourhope.data.SurpriseParser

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

@Composable
fun SurpriseScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // Memory-only: never saved to disk or saved instance state
    var surprise by remember { mutableStateOf<SurpriseData?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        (context as Activity).requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    val exitSurprise = {
        surprise = null
        errorMessage = null
        loading = false
    }

    BackHandler(enabled = surprise != null) { exitSurprise() }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        errorMessage = null
        val appContext = context.applicationContext
        Thread {
            val result = SurpriseParser.loadFromUri(appContext, uri)
            android.os.Handler(appContext.mainLooper).post {
                loading = false
                when (result) {
                    is SurpriseLoadResult.Success -> {
                        surprise = result.data
                        errorMessage = null
                    }
                    is SurpriseLoadResult.Error -> {
                        surprise = null
                        errorMessage = result.message
                    }
                }
            }
        }.start()
    }

    val openPicker = { if (!loading) picker.launch(arrayOf("*/*")) }

    PixelPinkBackdrop {
        val loaded = surprise
        val exitSwipePx = with(LocalDensity.current) { 100.dp.toPx() }

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .then(
                    if (loaded != null) {
                        Modifier.pointerInput(loaded) {
                            var drag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { drag = 0f },
                                onHorizontalDrag = { _, d -> drag += d },
                                onDragEnd = {
                                    if (drag >= exitSwipePx) exitSurprise()
                                    drag = 0f
                                },
                                onDragCancel = { drag = 0f }
                            )
                        }
                    } else Modifier
                )
        ) {
            if (loaded == null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIconButton(
                        icon = PixelIcon.HOME,
                        fillColor = PixelColors.Plum,
                        glossColor = PixelColors.PlumGloss,
                        shadeColor = PixelColors.PlumShadow,
                        onClick = onBack
                    )
                    PixelTitleRibbon("SURPRISE BOX")
                    PixelIconButton(
                        icon = PixelIcon.LOCK,
                        fillColor = PixelColors.GoldDeep,
                        glossColor = PixelColors.Gold,
                        shadeColor = PixelColors.GoldShadow,
                        iconColor = PixelColors.Ink,
                        accentColor = PixelColors.Ink,
                        onClick = openPicker
                    )
                }

                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    PixelPanel(
                        modifier = Modifier.widthIn(max = 560.dp),
                        fillColor = PixelColors.Cream,
                        accentFrame = PixelColors.RoseGloss,
                        showCornerBlossoms = true,
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 18.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Interactive gift box: tap the box itself to pick & unlock
                            PixelGiftBoxArt(
                                modifier = Modifier
                                    .size(112.dp)
                                    .clickable(enabled = !loading, onClick = openPicker)
                            )
                            BasicText(
                                "A special surprise is waiting for you. Upload your surprise file to unlock it.",
                                style = pixelTextStyle(
                                    color = PixelColors.Ink,
                                    size = 13.sp,
                                    bold = true,
                                    lineHeight = 20.sp
                                ).copy(textAlign = TextAlign.Center)
                            )
                            Spacer(Modifier.height(2.dp))
                            if (loading) {
                                BasicText(
                                    "OPENING YOUR SURPRISE...",
                                    style = pixelTextStyle(PixelColors.Rose, 12.sp, bold = true)
                                )
                            } else {
                                PixelButton(
                                    label = "TAP GIFT OR UPLOAD",
                                    icon = PixelIcon.SPARKLE,
                                    onClick = openPicker
                                )
                            }
                            errorMessage?.let { msg ->
                                Spacer(Modifier.height(4.dp))
                                PixelPanel(
                                    modifier = Modifier.fillMaxWidth(),
                                    fillColor = PixelColors.Blush,
                                    borderColor = PixelColors.Danger,
                                    shadowDp = 2.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    BasicText(
                                        msg,
                                        style = pixelTextStyle(PixelColors.Ink, 11.sp, lineHeight = 17.sp)
                                            .copy(textAlign = TextAlign.Center),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIconButton(
                        icon = PixelIcon.LOCK,
                        fillColor = PixelColors.Plum,
                        glossColor = PixelColors.PlumGloss,
                        shadeColor = PixelColors.PlumShadow,
                        onClick = exitSurprise
                    )
                    PixelTitleRibbon(
                        "YOUR SURPRISE",
                        if (loaded.items.size == 1) "1 ITEM" else "${loaded.items.size} ITEMS"
                    )
                    PixelButton(
                        label = "EXIT",
                        icon = PixelIcon.CLOSE,
                        fillColor = PixelColors.Plum,
                        glossColor = PixelColors.PlumGloss,
                        shadeColor = PixelColors.PlumShadow,
                        onClick = exitSurprise
                    )
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    loaded.items.forEachIndexed { index, item ->
                        Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                            when (item) {
                                is SurpriseItem.TextItem -> SurpriseTextPixel(item)
                                is SurpriseItem.ImageItem -> SurpriseImagePixel(item)
                                is SurpriseItem.LinkItem -> SurpriseLinkPixel(item) { url ->
                                    val opened = runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }.isSuccess
                                    if (!opened) {
                                        errorMessage = "Couldn't open that link — no browser found."
                                    }
                                }
                                is SurpriseItem.CardItem -> SurpriseCardPixel(item)
                            }
                        }
                        if (index == loaded.items.lastIndex) {
                            errorMessage?.let { msg ->
                                BasicText(msg, style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                            }
                            PixelButton(
                                label = "LOCK & EXIT",
                                icon = PixelIcon.LOCK,
                                onClick = exitSurprise
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BasicText(
                        "SWIPE RIGHT OR TAP EXIT TO LOCK BOX",
                        style = pixelTextStyle(PixelColors.Ink.copy(alpha = 0.78f), 10.sp, bold = true)
                    )
                }
            }
        }
    }
}

@Composable
private fun SurpriseTextPixel(item: SurpriseItem.TextItem) {
    PixelPanel(
        modifier = Modifier.fillMaxWidth(),
        fillColor = PixelColors.Cream,
        accentFrame = PixelColors.BlushShade,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (!item.title.isNullOrBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIconArt(PixelIcon.SPARKLE, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(14.dp))
                    BasicText(item.title, style = pixelTextStyle(PixelColors.BerryInk, 15.sp, bold = true))
                }
                Spacer(Modifier.height(8.dp))
            }
            BasicText(item.text, style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp))
        }
    }
}

@Composable
private fun SurpriseImagePixel(item: SurpriseItem.ImageItem) {
    val imageBitmap = remember(item.bitmap) { item.bitmap.asImageBitmap() }
    PixelPanel(
        modifier = Modifier.fillMaxWidth(),
        fillColor = PixelColors.Cream,
        showCornerBlossoms = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelPanel(
                modifier = Modifier.fillMaxWidth(),
                fillColor = PixelColors.Blush,
                innerShade = PixelColors.BlushShade,
                borderDp = 2.dp,
                shadowDp = 2.dp,
                contentPadding = PaddingValues(8.dp)
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = item.caption ?: "Surprise image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
                    )
                }
            }
            if (!item.caption.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                BasicText(
                    item.caption,
                    style = pixelTextStyle(PixelColors.Ink, 12.sp, lineHeight = 19.sp)
                        .copy(textAlign = TextAlign.Center)
                )
            }
        }
    }
}

@Composable
private fun SurpriseLinkPixel(item: SurpriseItem.LinkItem, onOpen: (String) -> Unit) {
    PixelPanel(
        modifier = Modifier.fillMaxWidth().clickable { onOpen(item.url) },
        fillColor = PixelColors.Blush,
        innerShade = PixelColors.BlushShade,
        accentFrame = PixelColors.RoseGloss,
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
                PixelIconArt(PixelIcon.LINK, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(22.dp))
                Column {
                    BasicText(item.label, style = pixelTextStyle(PixelColors.BerryInk, 14.sp, bold = true))
                    if (!item.description.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        BasicText(item.description, style = pixelTextStyle(PixelColors.Ink, 12.sp, lineHeight = 18.sp))
                    }
                    Spacer(Modifier.height(3.dp))
                    BasicText(item.url, style = pixelTextStyle(PixelColors.SoftInk, 10.sp))
                }
            }
            PixelButton("OPEN", icon = PixelIcon.LINK) { onOpen(item.url) }
        }
    }
}

@Composable
private fun SurpriseCardPixel(item: SurpriseItem.CardItem) {
    val palette = paletteFor(item.color)
    when (item.layout) {
        CardLayout.CENTERED -> PixelPanel(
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
        CardLayout.NOTE -> PixelPanel(
            modifier = Modifier.fillMaxWidth(),
            fillColor = palette.bg,
            innerShade = palette.shade,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // Stepped pixel tape strip at the top of the note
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
