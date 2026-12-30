package com.spaila.ourhope.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spaila.ourhope.data.EmbedResolver
import com.spaila.ourhope.data.RemoteImageLoader
import com.spaila.ourhope.data.SurpriseData
import com.spaila.ourhope.data.SurpriseLoadResult
import com.spaila.ourhope.data.SurpriseParser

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
        RemoteImageLoader.clearCache()
    }

    val openUrlSafely: (String) -> Unit = { url ->
        if (EmbedResolver.validateHttpsUrl(url) == null) {
            errorMessage = "Blocked unsafe link (only https:// links can be opened)."
        } else {
            val opened = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.isSuccess
            if (!opened) {
                errorMessage = "Couldn't open that link — no browser found."
            }
        }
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
        val customBgModifier = if (loaded?.background != null) {
            Modifier.background(Color(loaded.background).copy(alpha = 0.85f))
        } else {
            Modifier
        }

        Column(
            Modifier
                .fillMaxSize()
                .then(customBgModifier)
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
                        loaded.title ?: "YOUR SURPRISE",
                        loaded.subtitle ?: if (loaded.items.size == 1) "1 ITEM" else "${loaded.items.size} ITEMS"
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
                        Box(Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
                            SurpriseItemView(item = item, onOpenUrl = openUrlSafely)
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
