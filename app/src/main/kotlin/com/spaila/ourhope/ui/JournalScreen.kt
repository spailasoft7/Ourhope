package com.spaila.ourhope.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spaila.ourhope.data.JournalEntry
import com.spaila.ourhope.data.JournalStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JournalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(JournalStore.load(context)) }
    var page by rememberSaveable { mutableStateOf(Int.MAX_VALUE) }
    var writing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf(0L) }
    var draft by rememberSaveable { mutableStateOf("") }
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val current = page.coerceIn(0, maxOf(entries.size - 1, 0))

    // Portrait for writing, landscape for viewing
    LaunchedEffect(writing) {
        (context as Activity).requestedOrientation =
            if (writing) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    fun update(list: List<JournalEntry>) {
        entries = list
        JournalStore.save(context, list)
    }

    fun finishWriting() {
        if (draft.isNotBlank()) {
            if (entries.any { it.id == editingId }) {
                update(entries.map { if (it.id == editingId) it.copy(text = draft) else it })
            } else {
                update(entries + JournalEntry(editingId, draft))
                page = entries.size - 1
            }
        }
        writing = false
    }

    fun startWriting(id: Long, text: String) {
        showActions = false
        confirmDelete = false
        editingId = id
        draft = text
        writing = true
    }

    BackHandler(enabled = writing || showActions) {
        if (writing) finishWriting() else { showActions = false; confirmDelete = false }
    }

    PixelPinkBackdrop {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .imePadding()
        ) {
            if (writing) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelTitleRibbon(
                        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(editingId))
                    )
                    PixelButton("SAVE", icon = PixelIcon.CHECK) { finishWriting() }
                }
                Spacer(Modifier.height(12.dp))

                val writingStyle = pixelTextStyle(color = PixelColors.Ink, size = 15.sp, lineHeight = 26.sp)
                PixelPanel(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    fillColor = PixelColors.Cream,
                    accentFrame = PixelColors.BlushShade,
                    showCornerBlossoms = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val step = 26.dp.toPx()
                                var y = 26.dp.toPx()
                                while (y < size.height) {
                                    drawRect(PixelColors.PaperLine, Offset(0f, y), Size(size.width, 1.5.dp.toPx()))
                                    y += step
                                }
                            }
                    ) {
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.fillMaxSize(),
                            textStyle = writingStyle,
                            decorationBox = { field ->
                                if (draft.isEmpty()) {
                                    BasicText("Dear journal...", style = writingStyle.copy(color = Color(0xFF9C8EB2)))
                                }
                                field()
                            }
                        )
                    }
                }
            } else {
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
                    PixelTitleRibbon(
                        "MY JOURNAL",
                        if (entries.isEmpty()) "EMPTY" else "${current + 1} / ${entries.size}"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelIconButton(
                            icon = PixelIcon.PLUS,
                            onClick = { startWriting(System.currentTimeMillis(), "") }
                        )
                        if (entries.isNotEmpty()) {
                            PixelIconButton(
                                icon = PixelIcon.MENU,
                                fillColor = PixelColors.Plum,
                                glossColor = PixelColors.PlumGloss,
                                shadeColor = PixelColors.PlumShadow,
                                onClick = { showActions = !showActions; confirmDelete = false }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (entries.isEmpty()) {
                        PixelSpineFlipBook(
                            pageCount = 1,
                            currentIndex = 0,
                            onPageChange = {},
                            onTapPage = { startWriting(System.currentTimeMillis(), "") },
                            modifier = Modifier.fillMaxSize(),
                            leftHalf = {
                                Column(
                                    Modifier.fillMaxSize().padding(18.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    PixelIconArt(PixelIcon.BOOK, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(44.dp))
                                    Spacer(Modifier.height(10.dp))
                                    BasicText("YOUR DIARY", style = pixelTextStyle(PixelColors.BerryInk, 16.sp, bold = true))
                                }
                            },
                            rightHalf = {
                                Column(
                                    Modifier.fillMaxSize().padding(18.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    PixelIconArt(PixelIcon.HEART, color = PixelColors.RoseGloss, accent = PixelColors.White, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.height(8.dp))
                                    BasicText(
                                        "Your journal is empty.\nTap to write your first page!",
                                        style = pixelTextStyle(PixelColors.Ink, 13.sp, lineHeight = 21.sp).copy(textAlign = TextAlign.Center)
                                    )
                                }
                            }
                        )
                    } else {
                        PixelSpineFlipBook(
                            pageCount = entries.size,
                            currentIndex = current,
                            onPageChange = {
                                page = it
                                showActions = false
                                confirmDelete = false
                            },
                            onTapPage = {
                                if (showActions) {
                                    showActions = false
                                    confirmDelete = false
                                } else {
                                    val entry = entries[current]
                                    startWriting(entry.id, entry.text)
                                }
                            },
                            onLongPressPage = {
                                confirmDelete = false
                                showActions = true
                            },
                            modifier = Modifier.fillMaxSize(),
                            leftHalf = { idx ->
                                val entry = entries[idx.coerceIn(0, entries.lastIndex)]
                                if (idx % 2 == 0) JournalDateHalf(entry, idx)
                                else JournalTextHalf(entry)
                            },
                            rightHalf = { idx ->
                                val entry = entries[idx.coerceIn(0, entries.lastIndex)]
                                if (idx % 2 == 0) JournalTextHalf(entry)
                                else JournalDateHalf(entry, idx)
                            }
                        )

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
                                            val entry = entries[current]
                                            startWriting(entry.id, entry.text)
                                        }
                                        PixelButton(
                                            if (confirmDelete) "SURE?" else "DELETE",
                                            icon = PixelIcon.TRASH,
                                            fillColor = if (confirmDelete) PixelColors.Danger else PixelColors.Plum,
                                            glossColor = if (confirmDelete) PixelColors.DangerGloss else PixelColors.PlumGloss,
                                            shadeColor = if (confirmDelete) PixelColors.DangerShadow else PixelColors.PlumShadow
                                        ) {
                                            if (confirmDelete) {
                                                val target = entries[current]
                                                update(entries.filter { it.id != target.id })
                                                page = current.coerceIn(0, maxOf(entries.size - 1, 0))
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
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (entries.isNotEmpty()) {
                        PixelPageDots(count = entries.size, currentIndex = current)
                    } else {
                        Spacer(Modifier.width(10.dp))
                    }
                    BasicText(
                        "SWIPE TO FLIP · TAP TO WRITE · HOLD FOR OPTIONS",
                        style = pixelTextStyle(color = PixelColors.Ink.copy(alpha = 0.78f), size = 10.sp, bold = true)
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalDateHalf(entry: JournalEntry, index: Int) {
    val date = remember(entry.id) { Date(entry.id) }
    val weekday = remember(entry.id) { SimpleDateFormat("EEEE", Locale.getDefault()).format(date).uppercase(Locale.getDefault()) }
    val dayNum = remember(entry.id) { SimpleDateFormat("d", Locale.getDefault()).format(date) }
    val monthYear = remember(entry.id) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date).uppercase(Locale.getDefault()) }

    Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
        PixelPanel(
            modifier = Modifier.fillMaxSize(),
            fillColor = PixelColors.Blush,
            innerShade = PixelColors.BlushShade,
            accentFrame = PixelColors.RoseGloss,
            showCornerBlossoms = true,
            borderDp = 2.5.dp,
            shadowDp = 2.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicText("ENTRY #${index + 1}", style = pixelTextStyle(PixelColors.Rose, 11.sp, bold = true))
                Spacer(Modifier.height(8.dp))
                PixelIconArt(PixelIcon.HEART, color = PixelColors.Rose, accent = PixelColors.Gold, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(8.dp))
                BasicText(dayNum, style = pixelTextStyle(PixelColors.BerryInk, 34.sp, bold = true))
                BasicText(weekday, style = pixelTextStyle(PixelColors.Ink, 12.sp, bold = true))
                Spacer(Modifier.height(4.dp))
                BasicText(monthYear, style = pixelTextStyle(PixelColors.SoftInk, 11.sp, bold = true))
            }
        }
    }
}

@Composable
private fun JournalTextHalf(entry: JournalEntry) {
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val step = 24.dp.toPx()
                var y = 32.dp.toPx()
                while (y < size.height - 16.dp.toPx()) {
                    drawRect(PixelColors.PaperLine, Offset(14.dp.toPx(), y), Size(size.width - 28.dp.toPx(), 1.5.dp.toPx()))
                    y += step
                }
            }
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            BasicText(
                entry.text,
                style = pixelTextStyle(color = PixelColors.Ink, size = 14.sp, lineHeight = 24.sp)
            )
        }
    }
}
