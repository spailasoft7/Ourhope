package com.spaila.ourhope.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spaila.ourhope.data.LookForwardItem
import com.spaila.ourhope.data.LookForwardStore
import com.spaila.ourhope.data.WishCategory
import com.spaila.ourhope.data.WishStatus
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun categoryBadgeColor(category: WishCategory): Color = when (category) {
    WishCategory.PLACE -> PixelColors.Peach
    WishCategory.ACTIVITY -> PixelColors.Sky
    WishCategory.EVENT -> PixelColors.Lavender
    WishCategory.GOAL -> PixelColors.Gold
}

@Composable
fun LookForwardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(LookForwardStore.load(context)) }
    var filterCategoryKey by rememberSaveable { mutableStateOf("all") }
    var filterStatusKey by rememberSaveable { mutableStateOf("all") }
    var swipedDeleteId by remember { mutableStateOf<Long?>(null) }

    var editing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf(0L) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftCategoryKey by rememberSaveable { mutableStateOf(WishCategory.PLACE.key) }
    var draftStatusKey by rememberSaveable { mutableStateOf(WishStatus.PLANNED.key) }
    var draftNotes by rememberSaveable { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editing) {
        (context as Activity).requestedOrientation =
            if (editing) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    fun saveAll(newList: List<LookForwardItem>) {
        items = newList
        LookForwardStore.save(context, newList)
    }

    fun startAdd() {
        editingId = System.currentTimeMillis()
        draftTitle = ""
        draftCategoryKey = if (filterCategoryKey == "all") WishCategory.PLACE.key else filterCategoryKey
        draftStatusKey = WishStatus.PLANNED.key
        draftNotes = ""
        formError = null
        swipedDeleteId = null
        editing = true
    }

    fun startEdit(item: LookForwardItem) {
        editingId = item.id
        draftTitle = item.title
        draftCategoryKey = item.category.key
        draftStatusKey = item.status.key
        draftNotes = item.notes
        formError = null
        swipedDeleteId = null
        editing = true
    }

    fun cancelEdit() {
        formError = null
        editing = false
    }

    fun commitEdit() {
        val cleanTitle = draftTitle.trim()
        if (cleanTitle.isEmpty()) {
            formError = "Please add a short title first."
            return
        }
        val cleanItem = LookForwardItem(
            id = editingId,
            title = cleanTitle,
            category = WishCategory.fromKey(draftCategoryKey),
            status = WishStatus.fromKey(draftStatusKey),
            notes = draftNotes.trim()
        )
        val updated = if (items.any { it.id == editingId }) {
            items.map { if (it.id == editingId) cleanItem else it }
        } else {
            items + cleanItem
        }
        saveAll(updated)
        formError = null
        editing = false
    }

    BackHandler(enabled = editing) { cancelEdit() }

    PixelPinkBackdrop {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .imePadding()
        ) {
            if (editing) {
                val isExisting = items.any { it.id == editingId }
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
                    PixelTitleRibbon(if (isExisting) "EDIT PLAN" else "NEW PLAN")
                    PixelIconButton(icon = PixelIcon.CHECK, onClick = { commitEdit() })
                }
                Spacer(Modifier.height(12.dp))

                PixelPanel(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    fillColor = PixelColors.Cream,
                    accentFrame = PixelColors.BlushShade,
                    showCornerBlossoms = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BasicText("TITLE", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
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
                                onValueChange = {
                                    if (it.length <= 120) {
                                        draftTitle = it
                                        formError = null
                                    }
                                },
                                singleLine = true,
                                textStyle = titleStyle,
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { field ->
                                    if (draftTitle.isEmpty()) {
                                        BasicText("e.g. Watch sunset by the sea", style = titleStyle.copy(color = Color(0xFF9C8EB2)))
                                    }
                                    field()
                                }
                            )
                        }

                        formError?.let { msg ->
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

                        BasicText("CATEGORY", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WishCategory.values().forEach { cat ->
                                PixelChip(
                                    label = cat.label.uppercase(),
                                    selected = draftCategoryKey == cat.key,
                                    selectedColor = categoryBadgeColor(cat),
                                    selectedTextColor = PixelColors.Ink
                                ) { draftCategoryKey = cat.key }
                            }
                        }

                        BasicText("STATUS", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WishStatus.values().forEach { st ->
                                PixelChip(
                                    label = st.label.uppercase(),
                                    selected = draftStatusKey == st.key,
                                    selectedColor = if (st == WishStatus.COMPLETED) PixelColors.Mint else PixelColors.RoseGloss,
                                    selectedTextColor = PixelColors.Ink
                                ) { draftStatusKey = st.key }
                            }
                        }

                        BasicText("NOTES (OPTIONAL)", style = pixelTextStyle(PixelColors.BerryInk, 11.sp, bold = true))
                        val notesStyle = pixelTextStyle(PixelColors.Ink, 14.sp, lineHeight = 22.sp)
                        PixelPanel(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                            fillColor = PixelColors.White,
                            borderDp = 2.dp,
                            shadowDp = 2.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            BasicTextField(
                                value = draftNotes,
                                onValueChange = { if (it.length <= 1000) draftNotes = it },
                                textStyle = notesStyle,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 116.dp),
                                decorationBox = { field ->
                                    if (draftNotes.isEmpty()) {
                                        BasicText("When, where, or why this excites you...", style = notesStyle.copy(color = Color(0xFF9C8EB2)))
                                    }
                                    field()
                                }
                            )
                        }
                    }
                }
            } else {
                val plannedCount = items.count { it.status == WishStatus.PLANNED }
                val completedCount = items.count { it.status == WishStatus.COMPLETED }
                val filtered = items.filter { item ->
                    (filterCategoryKey == "all" || item.category.key == filterCategoryKey) &&
                        (filterStatusKey == "all" || item.status.key == filterStatusKey)
                }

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
                        "LOOK FORWARD TO",
                        "$plannedCount planned · $completedCount done"
                    )
                    PixelIconButton(icon = PixelIcon.PLUS, onClick = { startAdd() })
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelChip("ALL", filterCategoryKey == "all") { filterCategoryKey = "all"; swipedDeleteId = null }
                    WishCategory.values().forEach { cat ->
                        PixelChip(
                            cat.label.uppercase(),
                            filterCategoryKey == cat.key,
                            selectedColor = categoryBadgeColor(cat),
                            selectedTextColor = PixelColors.Ink
                        ) { filterCategoryKey = cat.key; swipedDeleteId = null }
                    }
                    Box(Modifier.width(2.dp).height(18.dp).background(PixelColors.Ink.copy(alpha = 0.4f)))
                    PixelChip("ANY", filterStatusKey == "all") { filterStatusKey = "all"; swipedDeleteId = null }
                    PixelChip("PLANNED", filterStatusKey == WishStatus.PLANNED.key, PixelColors.RoseGloss, PixelColors.Ink) {
                        filterStatusKey = WishStatus.PLANNED.key; swipedDeleteId = null
                    }
                    PixelChip("DONE", filterStatusKey == WishStatus.COMPLETED.key, PixelColors.Mint, PixelColors.MintInk) {
                        filterStatusKey = WishStatus.COMPLETED.key; swipedDeleteId = null
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    PixelPanel(
                        modifier = Modifier.fillMaxWidth().weight(1f).clickable { startAdd() },
                        fillColor = PixelColors.Cream,
                        accentFrame = PixelColors.BlushShade,
                        showCornerBlossoms = true,
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PixelIconArt(PixelIcon.LEAF, color = PixelColors.MintShadow, accent = PixelColors.Mint, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(10.dp))
                            BasicText(
                                if (items.isEmpty()) "No plans planted yet.\nTap here or + to add places,\nactivities, events, or goals!"
                                else "Nothing matches this filter.",
                                style = pixelTextStyle(PixelColors.Ink, 13.sp, bold = true, lineHeight = 21.sp)
                                    .copy(textAlign = TextAlign.Center)
                            )
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        filtered.forEach { item ->
                            key(item.id) {
                                SwipeableWishCard(
                                    item = item,
                                    deleteRevealed = swipedDeleteId == item.id,
                                    onRevealDelete = { show ->
                                        swipedDeleteId = if (show) item.id else null
                                    },
                                    onToggleStatus = {
                                        val next = if (item.status == WishStatus.COMPLETED) WishStatus.PLANNED else WishStatus.COMPLETED
                                        saveAll(items.map { if (it.id == item.id) it.copy(status = next) else it })
                                        swipedDeleteId = null
                                    },
                                    onEdit = { startEdit(item) },
                                    onDelete = {
                                        saveAll(items.filter { it.id != item.id })
                                        swipedDeleteId = null
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BasicText(
                        "TAP TO EDIT · SWIPE → TO TOGGLE · SWIPE ← TO DELETE",
                        style = pixelTextStyle(PixelColors.Ink.copy(alpha = 0.78f), 10.sp, bold = true)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeableWishCard(
    item: LookForwardItem,
    deleteRevealed: Boolean,
    onRevealDelete: (Boolean) -> Unit,
    onToggleStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val revealWidthPx = with(density) { 86.dp.toPx() }
    val toggleThresholdPx = with(density) { 78.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val isCompleted = item.status == WishStatus.COMPLETED

    LaunchedEffect(deleteRevealed) {
        if (!deleteRevealed && offsetX.value < 0f) {
            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    Box(Modifier.fillMaxWidth()) {
        // Revealed background layer (right swipe = toggle status, left swipe = delete button)
        if (offsetX.value > 2f) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val bg = if (isCompleted) PixelColors.RoseGloss else PixelColors.Mint
                        drawSteppedRect(PixelColors.Ink, 0f, 0f, size.width, size.height, 4.dp.toPx())
                        drawSteppedRect(bg, 3.dp.toPx(), 3.dp.toPx(), size.width - 6.dp.toPx(), size.height - 6.dp.toPx(), 2f)
                    }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIconArt(
                        if (isCompleted) PixelIcon.HEART else PixelIcon.CHECK,
                        color = if (isCompleted) PixelColors.Ink else PixelColors.MintInk,
                        accent = PixelColors.Gold,
                        modifier = Modifier.size(16.dp)
                    )
                    BasicText(
                        if (isCompleted) "MARK PLANNED" else "MARK DONE!",
                        style = pixelTextStyle(if (isCompleted) PixelColors.Ink else PixelColors.MintInk, 12.sp, bold = true)
                    )
                }
            }
        } else if (offsetX.value < -2f || deleteRevealed) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawSteppedRect(PixelColors.Ink, 0f, 0f, size.width, size.height, 4.dp.toPx())
                        drawSteppedRect(PixelColors.Danger, 3.dp.toPx(), 3.dp.toPx(), size.width - 6.dp.toPx(), size.height - 6.dp.toPx(), 2f)
                    }
                    .clickable { onDelete() }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelIconArt(PixelIcon.TRASH, color = PixelColors.White, accent = PixelColors.Gold, modifier = Modifier.size(18.dp))
                    BasicText("DELETE", style = pixelTextStyle(PixelColors.White, 10.sp, bold = true))
                }
            }
        }

        // Foreground pixel card
        Box(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(item.id, isCompleted) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (offsetX.value + dragAmount).coerceIn(-revealWidthPx - 20f, toggleThresholdPx + 24f)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val current = offsetX.value
                            scope.launch {
                                when {
                                    current >= toggleThresholdPx -> {
                                        onToggleStatus()
                                        offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                    current <= -revealWidthPx * 0.45f -> {
                                        onRevealDelete(true)
                                        offsetX.animateTo(-revealWidthPx, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                    else -> {
                                        onRevealDelete(false)
                                        offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                onRevealDelete(false)
                                offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    )
                }
                .clickable {
                    if (deleteRevealed) {
                        onRevealDelete(false)
                        scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                    } else {
                        onEdit()
                    }
                }
        ) {
            PixelPanel(
                modifier = Modifier.fillMaxWidth(),
                fillColor = if (isCompleted) Color(0xFFF1FBF6) else PixelColors.Cream,
                innerShade = if (isCompleted) Color(0xFFCDEEE0) else PixelColors.CreamShade,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .drawBehind {
                                    drawSteppedRect(PixelColors.Ink, 0f, 0f, size.width, size.height, 2.dp.toPx())
                                    drawSteppedRect(categoryBadgeColor(item.category), 1.5.dp.toPx(), 1.5.dp.toPx(), size.width - 3.dp.toPx(), size.height - 3.dp.toPx(), 1f)
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            BasicText(item.category.label.uppercase(), style = pixelTextStyle(PixelColors.Ink, 10.sp, bold = true))
                        }

                        Box(
                            Modifier
                                .clickable { onToggleStatus() }
                                .drawBehind {
                                    val border = if (isCompleted) PixelColors.MintInk else PixelColors.Rose
                                    val bg = if (isCompleted) PixelColors.Mint else PixelColors.Blush
                                    drawSteppedRect(border, 0f, 0f, size.width, size.height, 2.dp.toPx())
                                    drawSteppedRect(bg, 1.5.dp.toPx(), 1.5.dp.toPx(), size.width - 3.dp.toPx(), size.height - 3.dp.toPx(), 1f)
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            BasicText(
                                if (isCompleted) "✓ DONE" else "PLANNED",
                                style = pixelTextStyle(if (isCompleted) PixelColors.MintInk else PixelColors.BerryInk, 10.sp, bold = true)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    BasicText(item.title, style = pixelTextStyle(PixelColors.Ink, 15.sp, bold = true))
                    if (item.notes.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        BasicText(item.notes, style = pixelTextStyle(PixelColors.SoftInk, 12.sp, lineHeight = 18.sp))
                    }
                }
            }
        }
    }
}
