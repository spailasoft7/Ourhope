package com.spaila.ourhope.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spaila.ourhope.data.GalleryPage
import com.spaila.ourhope.data.GalleryStore

@Composable
fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var pages by remember { mutableStateOf(GalleryStore.load(context)) }
    var pageIndex by rememberSaveable { mutableStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var isNewPage by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf(0L) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftText by rememberSaveable { mutableStateOf("") }
    var draftImageFile by rememberSaveable { mutableStateOf<String?>(null) }
    var originalImageFile by rememberSaveable { mutableStateOf<String?>(null) }
    var sessionCopiedFiles by remember { mutableStateOf(setOf<String>()) }
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var copyingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    // Preload current + neighbor photos so real page flips reveal the next/prev photo instantly!
    val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }

    val safeIndex = pageIndex.coerceIn(0, maxOf(pages.size - 1, 0))
    val currentPage = pages[safeIndex]

    LaunchedEffect(editing) {
        (context as Activity).requestedOrientation =
            if (editing) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    LaunchedEffect(safeIndex, pages) {
        val neighbors = listOfNotNull(
            pages.getOrNull(safeIndex - 1)?.imageFile,
            pages.getOrNull(safeIndex)?.imageFile,
            pages.getOrNull(safeIndex + 1)?.imageFile
        ).toSet()
        // Drop far-away entries to keep memory light
        val toDrop = bitmapCache.keys.filter { it !in neighbors && it != draftImageFile }
        toDrop.forEach { bitmapCache.remove(it) }

        val appContext = context.applicationContext
        neighbors.filter { it !in bitmapCache }.forEach { filename ->
            Thread {
                val bmp = GalleryStore.decodeForDisplay(appContext, filename)
                if (bmp != null) {
                    android.os.Handler(appContext.mainLooper).post {
                        bitmapCache[filename] = bmp
                    }
                }
            }.start()
        }
    }

    LaunchedEffect(draftImageFile, editing) {
        if (!editing) return@LaunchedEffect
        val filename = draftImageFile ?: return@LaunchedEffect
        if (filename in bitmapCache) return@LaunchedEffect
        val appContext = context.applicationContext
        Thread {
            val bmp = GalleryStore.decodeForDisplay(appContext, filename)
            if (bmp != null) {
                android.os.Handler(appContext.mainLooper).post {
                    bitmapCache[filename] = bmp
                }
            }
        }.start()
    }

    fun saveList(newPages: List<GalleryPage>) {
        val normalized = if (newPages.isEmpty()) listOf(GalleryStore.blankPage()) else newPages
        pages = normalized
        GalleryStore.save(context, normalized)
    }

    fun startEdit(page: GalleryPage, newPage: Boolean) {
        showActions = false
        confirmDelete = false
        isNewPage = newPage
        editingId = page.id
        draftTitle = page.title
        draftText = page.text
        draftImageFile = page.imageFile
        originalImageFile = page.imageFile
        sessionCopiedFiles = emptySet()
        photoError = null
        editing = true
    }

    fun cancelEdit() {
        sessionCopiedFiles.forEach {
            bitmapCache.remove(it)
            GalleryStore.deletePhoto(context, it)
        }
        sessionCopiedFiles = emptySet()
        photoError = null
        copyingPhoto = false
        editing = false
    }

    fun saveEdit() {
        val cleanTitle = draftTitle.trim()
        val cleanText = draftText.trim()
        val keptImage = draftImageFile

        sessionCopiedFiles.filter { it != keptImage }.forEach {
            bitmapCache.remove(it)
            GalleryStore.deletePhoto(context, it)
        }
        if (originalImageFile != null && originalImageFile != keptImage) {
            bitmapCache.remove(originalImageFile)
            GalleryStore.deletePhoto(context, originalImageFile)
        }
        sessionCopiedFiles = emptySet()

        val updatedPage = GalleryPage(editingId, cleanTitle, cleanText, keptImage)
        if (isNewPage) {
            if (cleanTitle.isNotEmpty() || cleanText.isNotEmpty() || keptImage != null) {
                val updatedList = pages + updatedPage
                saveList(updatedList)
                pageIndex = updatedList.lastIndex
            }
        } else {
            val updatedList = pages.map { if (it.id == editingId) updatedPage else it }
            saveList(updatedList)
        }
        photoError = null
        editing = false
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        copyingPhoto = true
        photoError = null
        val appContext = context.applicationContext
        Thread {
            val copiedName = GalleryStore.copyPhoto(appContext, uri)
            val preview = if (copiedName != null) GalleryStore.decodeForDisplay(appContext, copiedName) else null
            android.os.Handler(appContext.mainLooper).post {
                copyingPhoto = false
                if (copiedName != null) {
                    if (preview != null) bitmapCache[copiedName] = preview
                    sessionCopiedFiles = sessionCopiedFiles + copiedName
                    draftImageFile = copiedName
                } else {
                    photoError = "Couldn't read that photo. Try another image."
                }
            }
        }.start()
    }

    BackHandler(enabled = editing || showActions) {
        if (editing) cancelEdit() else { showActions = false; confirmDelete = false }
    }

    PixelPinkBackdrop {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .imePadding()
        ) {
            if (editing) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIconButton(
                        icon = PixelIcon.CLOSE,
                        fillColor = PixelColors.Plum,
                        glossColor = PixelColors.PlumGloss,
                        shadeColor = PixelColors.PlumShadow,
                        onClick = { cancelEdit() }
                    )
                    PixelTitleRibbon(if (isNewPage) "NEW PAGE" else "EDIT PAGE")
                    PixelIconButton(
                        icon = PixelIcon.CHECK,
                        enabled = !copyingPhoto,
                        onClick = { saveEdit() }
                    )
                }
                Spacer(Modifier.height(12.dp))

                PixelPanel(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    fillColor = PixelColors.Cream,
                    accentFrame = PixelColors.BlushShade,
                    showCornerBlossoms = true,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Tap photo frame directly to pick/replace photo
                        PixelPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 170.dp, max = 270.dp)
                                .clickable(enabled = !copyingPhoto) {
                                    photoPicker.launch(arrayOf("image/*"))
                                },
                            fillColor = PixelColors.Blush,
                            innerShade = PixelColors.BlushShade,
                            borderDp = 2.5.dp,
                            shadowDp = 2.dp,
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                val bmp = draftImageFile?.let { bitmapCache[it] }
                                if (copyingPhoto) {
                                    BasicText("SAVING ORIGINAL...", style = pixelTextStyle(PixelColors.Rose, 12.sp, bold = true))
                                } else if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Selected photo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 248.dp)
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        PixelIconArt(PixelIcon.CAMERA, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(34.dp))
                                        Spacer(Modifier.height(8.dp))
                                        BasicText(
                                            if (draftImageFile != null) "LOADING PHOTO..." else "TAP TO PICK PHOTO",
                                            style = pixelTextStyle(PixelColors.BerryInk, 12.sp, bold = true)
                                        )
                                        BasicText("Original quality kept", style = pixelTextStyle(PixelColors.SoftInk, 10.sp))
                                    }
                                }
                            }
                        }

                        if (draftImageFile != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PixelButton("REPLACE", icon = PixelIcon.CAMERA, enabled = !copyingPhoto) {
                                    photoPicker.launch(arrayOf("image/*"))
                                }
                                PixelButton(
                                    "REMOVE",
                                    icon = PixelIcon.CLOSE,
                                    fillColor = PixelColors.Plum,
                                    glossColor = PixelColors.PlumGloss,
                                    shadeColor = PixelColors.PlumShadow,
                                    enabled = !copyingPhoto
                                ) { draftImageFile = null }
                            }
                        }

                        photoError?.let { msg ->
                            PixelPanel(
                                modifier = Modifier.fillMaxWidth(),
                                fillColor = PixelColors.Blush,
                                borderColor = PixelColors.Danger,
                                shadowDp = 2.dp,
                                contentPadding = PaddingValues(10.dp)
                            ) {
                                BasicText(msg, style = pixelTextStyle(PixelColors.Ink, 12.sp))
                            }
                        }

                        BasicText("TITLE (OPTIONAL)", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                        val titleStyle = pixelTextStyle(PixelColors.Ink, 15.sp, bold = true)
                        PixelPanel(
                            modifier = Modifier.fillMaxWidth(),
                            fillColor = PixelColors.White,
                            borderDp = 2.dp,
                            shadowDp = 2.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            BasicTextField(
                                value = draftTitle,
                                onValueChange = { if (it.length <= 120) draftTitle = it },
                                singleLine = true,
                                textStyle = titleStyle,
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { field ->
                                    if (draftTitle.isEmpty()) {
                                        BasicText("Memory title...", style = titleStyle.copy(color = Color(0xFF9C8EB2)))
                                    }
                                    field()
                                }
                            )
                        }

                        BasicText("WORDS (OPTIONAL)", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                        val bodyStyle = pixelTextStyle(PixelColors.Ink, 14.sp, lineHeight = 22.sp)
                        PixelPanel(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
                            fillColor = PixelColors.White,
                            borderDp = 2.dp,
                            shadowDp = 2.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            BasicTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                textStyle = bodyStyle,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 126.dp),
                                decorationBox = { field ->
                                    if (draftText.isEmpty()) {
                                        BasicText("Write about this moment...", style = bodyStyle.copy(color = Color(0xFF9C8EB2)))
                                    }
                                    field()
                                }
                            )
                        }
                    }
                }
            } else {
                // Minimal pixel top chrome (gestures handle flipping, editing & options)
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
                    PixelTitleRibbon("MY GALLERY", "${safeIndex + 1} / ${pages.size}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelIconButton(
                            icon = PixelIcon.PLUS,
                            onClick = { startEdit(GalleryStore.blankPage(), newPage = true) }
                        )
                        PixelIconButton(
                            icon = PixelIcon.MENU,
                            fillColor = PixelColors.Plum,
                            glossColor = PixelColors.PlumGloss,
                            shadeColor = PixelColors.PlumShadow,
                            onClick = { showActions = !showActions; confirmDelete = false }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(Modifier.fillMaxWidth().weight(1f)) {
                    PixelSpineFlipBook(
                        pageCount = pages.size,
                        currentIndex = safeIndex,
                        onPageChange = {
                            pageIndex = it
                            showActions = false
                            confirmDelete = false
                        },
                        onTapPage = {
                            if (showActions) {
                                showActions = false
                                confirmDelete = false
                            } else {
                                startEdit(currentPage, newPage = false)
                            }
                        },
                        onLongPressPage = {
                            confirmDelete = false
                            showActions = true
                        },
                        modifier = Modifier.fillMaxSize(),
                        leftHalf = { idx ->
                            val pg = pages[idx.coerceIn(0, pages.lastIndex)]
                            val imageOnLeft = idx % 2 == 0
                            if (imageOnLeft) {
                                GalleryImageHalf(pg, bitmapCache[pg.imageFile])
                            } else {
                                GalleryTextHalf(pg, idx)
                            }
                        },
                        rightHalf = { idx ->
                            val pg = pages[idx.coerceIn(0, pages.lastIndex)]
                            val imageOnLeft = idx % 2 == 0
                            if (imageOnLeft) {
                                GalleryTextHalf(pg, idx)
                            } else {
                                GalleryImageHalf(pg, bitmapCache[pg.imageFile])
                            }
                        }
                    )

                    // Floating pixel action tray (shown on long-press or menu icon)
                    if (showActions) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        ) {
                            PixelPanel(
                                fillColor = PixelColors.Blush,
                                accentFrame = PixelColors.RoseGloss,
                                shadowDp = 4.dp,
                                contentPadding = PaddingValues(10.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PixelButton("EDIT", icon = PixelIcon.EDIT) {
                                        startEdit(currentPage, newPage = false)
                                    }
                                    PixelButton(
                                        if (confirmDelete) "SURE?" else "DELETE",
                                        icon = PixelIcon.TRASH,
                                        fillColor = if (confirmDelete) PixelColors.Danger else PixelColors.Plum,
                                        glossColor = if (confirmDelete) PixelColors.DangerGloss else PixelColors.PlumGloss,
                                        shadeColor = if (confirmDelete) PixelColors.DangerShadow else PixelColors.PlumShadow
                                    ) {
                                        if (confirmDelete) {
                                            val toRemove = currentPage
                                            bitmapCache.remove(toRemove.imageFile)
                                            GalleryStore.deletePhoto(context, toRemove.imageFile)
                                            val remaining = pages.filter { it.id != toRemove.id }
                                            saveList(remaining)
                                            pageIndex = safeIndex.coerceIn(0, maxOf(pages.size - 1, 0))
                                            showActions = false
                                            confirmDelete = false
                                        } else {
                                            confirmDelete = true
                                        }
                                    }
                                    PixelIconButton(
                                        icon = PixelIcon.CLOSE,
                                        fillColor = PixelColors.Plum,
                                        glossColor = PixelColors.PlumGloss,
                                        shadeColor = PixelColors.PlumShadow,
                                        size = 36.dp
                                    ) {
                                        showActions = false
                                        confirmDelete = false
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelPageDots(count = pages.size, currentIndex = safeIndex)
                    BasicText(
                        "SWIPE TO FLIP · TAP TO EDIT · HOLD FOR OPTIONS",
                        style = pixelTextStyle(color = PixelColors.Ink.copy(alpha = 0.78f), size = 10.sp, bold = true)
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryImageHalf(page: GalleryPage, bitmap: Bitmap?) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        // Polaroid-style stepped pixel photo frame
        PixelPanel(
            modifier = Modifier.fillMaxSize(),
            fillColor = PixelColors.Blush,
            innerShade = PixelColors.BlushShade,
            borderDp = 2.5.dp,
            shadowDp = 2.dp,
            showCornerBlossoms = true,
            contentPadding = PaddingValues(10.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = page.title.ifBlank { "Gallery photo" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (page.imageFile != null) {
                    BasicText("LOADING...", style = pixelTextStyle(PixelColors.SoftInk, 11.sp, bold = true))
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PixelIconArt(PixelIcon.CAMERA, color = PixelColors.RoseGloss, accent = PixelColors.Gold, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(8.dp))
                        BasicText("NO PHOTO YET", style = pixelTextStyle(PixelColors.SoftInk, 11.sp, bold = true))
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTextHalf(page: GalleryPage, index: Int) {
    val blank = page.title.isBlank() && page.text.isBlank() && page.imageFile == null
    val noWords = page.title.isBlank() && page.text.isBlank() && page.imageFile != null

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                // Delicate horizontal pixel notebook rules
                val step = 22.dp.toPx()
                var y = 38.dp.toPx()
                while (y < size.height - 20.dp.toPx()) {
                    drawRect(PixelColors.PaperLine.copy(alpha = 0.72f), Offset(16.dp.toPx(), y), Size(size.width - 32.dp.toPx(), 1.5.dp.toPx()))
                    y += step
                }
            }
            .padding(16.dp)
    ) {
        if (blank || noWords) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PixelIconArt(PixelIcon.HEART, color = PixelColors.RoseGloss, accent = PixelColors.White, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(8.dp))
                BasicText(
                    if (blank) "WAITING FOR A MEMORY" else "NO CAPTION YET",
                    style = pixelTextStyle(PixelColors.BerryInk, 12.sp, bold = true, lineHeight = 18.sp)
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    if (blank) "Tap this page to add\na photo or words" else "Tap to add a title\nor little story",
                    style = pixelTextStyle(PixelColors.SoftInk, 11.sp, lineHeight = 17.sp).copy(textAlign = TextAlign.Center)
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Top
            ) {
                BasicText("PAGE #${index + 1}", style = pixelTextStyle(PixelColors.Rose, 10.sp, bold = true))
                Spacer(Modifier.height(6.dp))
                if (page.title.isNotBlank()) {
                    BasicText(
                        page.title,
                        style = pixelTextStyle(PixelColors.BerryInk, 17.sp, bold = true, lineHeight = 23.sp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(36.dp).height(3.dp).background(PixelColors.Rose))
                        PixelIconArt(PixelIcon.HEART, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(10.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (page.text.isNotBlank()) {
                    BasicText(
                        page.text,
                        style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 22.sp)
                    )
                }
            }
        }
    }
}
