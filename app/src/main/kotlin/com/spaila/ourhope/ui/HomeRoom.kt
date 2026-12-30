package com.spaila.ourhope.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.drawText
import com.spaila.ourhope.audio.Music
import com.spaila.ourhope.model.speechFor
import com.spaila.ourhope.R
import com.spaila.ourhope.model.Screen
import com.spaila.ourhope.model.TimeOfDay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val W = 2048f
private const val H = 1152f

// Where the girl sits or stands, and where the cat is, in each picture
private class Spot(val girlX: Float, val girlY: Float, val cat: IntArray)

private fun spot(t: TimeOfDay) = when (t) {
    TimeOfDay.MORNING -> Spot(1200f, 775f, intArrayOf(845, 605, 1015, 780))
    TimeOfDay.AFTERNOON -> Spot(1055f, 795f, intArrayOf(1310, 595, 1415, 730))
    TimeOfDay.EVENING -> Spot(1055f, 800f, intArrayOf(175, 595, 320, 700))
    TimeOfDay.NIGHT -> Spot(1055f, 795f, intArrayOf(1605, 685, 1760, 815))
}

// Cover the whole screen without stretching; extra height is cut mostly from the bottom
private fun scaleFor(w: Float, h: Float) = maxOf(w / W, h / H)

@Composable
fun HomeRoom(onOpen: (Screen) -> Unit, onPickSong: () -> Unit) {
    val player = ImageBitmap.imageResource(R.drawable.record_player)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    var lineIndex by rememberSaveable { mutableStateOf((0..5).random()) }
    var sayUntil by remember { mutableStateOf(0L) }
    val rooms = listOf(R.drawable.room_morning, R.drawable.room_afternoon, R.drawable.room_evening, R.drawable.room_night)
        .map { ImageBitmap.imageResource(it) }
    val girls = listOf(R.drawable.girl_wave, R.drawable.girl_read, R.drawable.girl_tea, R.drawable.girl_hug)
        .map { ImageBitmap.imageResource(it) }

    val blinks = listOf(R.drawable.girl_wave_blink, R.drawable.girl_read_blink, R.drawable.girl_tea_blink, R.drawable.girl_hug_blink)
        .map { ImageBitmap.imageResource(it) }
    // Which extra effect is playing, and until when
    val fx = remember { mutableStateMapOf<String, Long>() }

    var clock by remember { mutableStateOf(TimeOfDay.now()) }
    var preview by rememberSaveable { mutableStateOf<TimeOfDay?>(null) }
    var previous by remember { mutableStateOf<TimeOfDay?>(null) }
    var fadeStart by remember { mutableStateOf(0L) }
    var frame by remember { mutableStateOf(0L) }
    var catUntil by remember { mutableStateOf(0L) }
    var girlUntil by remember { mutableStateOf(0L) }
    var chimeUntil by remember { mutableStateOf(0L) }
    var lampToggled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { while (true) { clock = TimeOfDay.now(); delay(30_000) } }
    LaunchedEffect(Unit) { while (true) { withFrameMillis { frame = it } } }

    val time = preview ?: clock
    var shown by remember { mutableStateOf(time) }
    LaunchedEffect(time) {
        if (time != shown) {
            previous = shown
            shown = time
            withFrameMillis { fadeStart = it }
        }
    }

    // She says something when the app opens and when the time of day changes
    LaunchedEffect(shown) { withFrameMillis { sayUntil = it + 5000 } }

    Canvas(
        Modifier.fillMaxSize().clipToBounds().pointerInput(Unit) {
            detectTapGestures(onLongPress = { p ->
                // Hold the record to go back to the music box
                val c = scaleFor(size.width.toFloat(), size.height.toFloat())
                val x = (p.x - (size.width - W * c) / 2) / c
                val y = (p.y - (size.height - H * c) * 0.35f) / c
                if (x in 640f..910f && y in 815f..1010f) Music.useMusicBox()
            }) { tap ->
                val c = scaleFor(size.width.toFloat(), size.height.toFloat())
                val x = (tap.x - (size.width - W * c) / 2) / c
                val y = (tap.y - (size.height - H * c) * 0.35f) / c
                fun hit(l: Int, t: Int, r: Int, b: Int) = x >= l && x <= r && y >= t && y <= b
                val s = spot(shown)
                val girlX = s.girlX.toInt()
                when {
                    hit(535, 525, 710, 650) -> onOpen(Screen.JOURNAL)
                    hit(485, 435, 620, 600) -> onOpen(Screen.LOOK_FORWARD)
                    hit(1145, 745, 1560, 1010) -> onOpen(Screen.GALLERY)
                    hit(s.cat[0], s.cat[1], s.cat[2], s.cat[3]) -> catUntil = frame + 2000
                    hit(1695, 550, 1915, 795) -> onOpen(Screen.SURPRISES)
                    hit(360, 435, 465, 600) -> lampToggled = !lampToggled
                    hit(640, 815, 910, 1010) -> Music.toggle()
                    hit(920, 875, 1000, 965) -> onPickSong()
                    hit(1470, 90, 1590, 345) -> { chimeUntil = frame + 2000; Music.chime() }
                    hit(girlX - 155, 440, girlX + 155, 800) -> {
                        girlUntil = frame + 1500
                        lineIndex = (lineIndex + 1) % speechFor(shown).size
                        sayUntil = frame + 4500
                    }
                    hit(1180, 90, 1340, 225) -> fx["sky"] = frame + 2500
                    hit(780, 360, 1450, 440) -> fx["city"] = frame + 3000
                    hit(1505, 545, 1645, 745) -> fx["flowers"] = frame + 3000
                    hit(140, 225, 235, 310) -> fx["shelfCat"] = frame + 1500
                    hit(1955, 550, 2048, 640) -> fx["smallCat"] = frame + 1500
                    hit(335, 205, 480, 410) -> fx["poster"] = frame + 2000
                    hit(1895, 190, 2040, 345) -> fx["frame"] = frame + 2000
                    hit(0, 690, 560, 900) -> fx["bed"] = frame + 2500
                    // Testing only: tap the left part of the sky to see the next time of day
                    hit(700, 90, 1150, 330) -> preview = shown.next()
                }
            }
        }
    ) {
        val c = scaleFor(size.width, size.height)
        val ox = (size.width - W * c) / 2
        val oy = (size.height - H * c) * 0.35f
        fun at(x: Float, y: Float) = Offset(ox + x * c, oy + y * c)
        fun image(img: ImageBitmap, x: Float, y: Float, w: Float, h: Float, alpha: Float) = drawImage(
            img,
            dstOffset = IntOffset((ox + x * c).toInt(), (oy + y * c).toInt()),
            dstSize = IntSize((w * c).toInt() + 1, (h * c).toInt() + 1),
            alpha = alpha,
            filterQuality = FilterQuality.Medium
        )
        fun glow(x: Float, y: Float, radius: Float) {
            for (i in 1..4) drawCircle(Color(0x10FFC766), radius * c * i / 4, at(x, y))
        }
        fun heart(x: Float, y: Float) {
            val s = 8f * c
            val p = at(x, y)
            val pink = Color(0xFFFF6FAE)
            drawRect(pink, p, Size(2 * s, 2 * s))
            drawRect(pink, Offset(p.x + 3 * s, p.y), Size(2 * s, 2 * s))
            drawRect(pink, Offset(p.x, p.y + s), Size(5 * s, 2 * s))
            drawRect(pink, Offset(p.x + s, p.y + 3 * s), Size(3 * s, s))
            drawRect(pink, Offset(p.x + 2 * s, p.y + 4 * s), Size(s, s))
        }
        fun girl(t: TimeOfDay, alpha: Float) {
            // Eyes closed for a moment every few seconds, and happily when tapped
            val closed = girlUntil > frame || frame % 3800 < 170
            val img = if (closed) blinks[t.ordinal] else girls[t.ordinal]
            val s = spot(t)
            val breath = sin(frame / 550.0).toFloat()
            // Hop when tapped
            val left = girlUntil - frame
            // Only the standing poses hop; sitting and kneeling ones just blink
            val standing = t == TimeOfDay.MORNING || t == TimeOfDay.EVENING
            val hop = if (standing && left > 0) abs(sin((1500 - left) / 1500.0 * PI * 3)).toFloat() * 45f else 0f
            val h = img.height * 0.524f * (1f + breath * 0.018f)
            val w = img.width * 0.524f * (1f - breath * 0.008f)
            // Sway around her feet; a bit more while she waves in the morning
            val sway = sin(frame / 900.0).toFloat() * if (t == TimeOfDay.MORNING) 3f else 1.2f
            withTransform({ rotate(sway, at(s.girlX, s.girlY)) }) {
                image(img, s.girlX - w / 2, s.girlY - h - hop, w, h, alpha)
            }
        }

        val old = previous
        val fade = if (old == null) 1f else ((frame - fadeStart) / 900f).coerceIn(0f, 1f)
        if (old != null && fade < 1f) {
            image(rooms[old.ordinal], 0f, 0f, W, H, 1f)
            girl(old, 1f - fade)
        }
        image(rooms[shown.ordinal], 0f, 0f, W, H, fade)
        girl(shown, fade)

        // Lanterns are already lit in the evening and night pictures
        val dark = shown == TimeOfDay.EVENING || shown == TimeOfDay.NIGHT
        val flicker = 1f + sin(frame / 250.0).toFloat() * 0.05f
        if (dark != lampToggled) glow(412f, 505f, 170f * flicker)
        else if (dark) drawRect(Color(0x77140A2A), at(374f, 468f), Size(78f * c, 100f * c))
        if (dark) glow(1245f, 632f, 90f * flicker)

        // Cat: floating z's when asleep, hearts when tapped
        val cat = spot(shown).cat
        val catX = (cat[0] + cat[2]) / 2f
        if (frame < catUntil) {
            val rise = (2000 - (catUntil - frame)) / 25f
            heart(catX - 20f, cat[1] - 30f - rise)
            heart(catX + 40f, cat[1] - rise * 1.5f)
        } else if (shown == TimeOfDay.EVENING) {
            for (i in 0..2) {
                val step = ((frame / 25 + i * 40) % 120).toFloat()
                val p = at(catX + 40f + step / 3, cat[1] - step)
                val zs = (8f + step / 12) * c
                val white = Color.White.copy(alpha = 1f - step / 120f)
                drawLine(white, p, Offset(p.x + zs, p.y), 3f * c)
                drawLine(white, Offset(p.x + zs, p.y), Offset(p.x, p.y + zs), 3f * c)
                drawLine(white, Offset(p.x, p.y + zs), Offset(p.x + zs, p.y + zs), 3f * c)
            }
        }

        val girlX = spot(shown).girlX
        if (frame < girlUntil) heart(girlX + 90f, 440f - (1500 - (girlUntil - frame)) / 25f)
        if (frame < chimeUntil) {
            val spread = 50f + (2000 - (chimeUntil - frame)) % 500 / 6f
            drawCircle(Color(0x99FFFFFF), spread * c, at(1532f, 210f), style = Stroke(4f * c))
        }

        // Extra tap effects
        fun left(key: String) = ((fx[key] ?: 0L) - frame).coerceAtLeast(0L)
        fun star(x: Float, y: Float, r: Float, color: Color) {
            drawRect(color, at(x - 3f, y - r), Size(6f * c, 2 * r * c))
            drawRect(color, at(x - r, y - 3f), Size(2 * r * c, 6f * c))
        }
        val gold = Color(0xFFFFF2A8)

        // The sun or moon does something different in each scene
        val sky = left("sky")
        if (sky > 0) {
            val t = (2500 - sky) / 2500f
            when (shown) {
                TimeOfDay.NIGHT -> for (i in 0..9) // shooting star
                    star(720f + t * 700f - i * 22f, 110f + t * 220f - i * 7f, 14f - i, gold)
                TimeOfDay.AFTERNOON -> for (i in 0..4) { // birds
                    val bx = 600f + t * 900f - i * 55f
                    val by = 180f + i % 2 * 45f
                    val flap = sin(frame / 90.0 + i).toFloat() * 14f
                    drawLine(Color(0xFF3A2A5E), at(bx - 20f, by - flap), at(bx, by), 6f * c)
                    drawLine(Color(0xFF3A2A5E), at(bx, by), at(bx + 20f, by - flap), 6f * c)
                }
                else -> for (i in 0..7) { // sunburst
                    val angle = i * PI / 4 + t
                    val d = 60f + t * 80f
                    star(1258f + (kotlin.math.cos(angle) * d).toFloat(), 150f + (sin(angle) * d).toFloat(), 16f * (1f - t), gold)
                }
            }
        }
        // City windows twinkle
        if (left("city") > 0) for (i in 0..13) {
            if ((frame / 180 + i) % 3 != 0L) star(640f + i * 67f % 850, 430f + i * 29 % 90, 9f, gold)
        }
        // Butterflies leave the flowers
        val bloom = left("flowers")
        if (bloom > 0) for (i in 0..2) {
            val t = (3000 - bloom) / 3000f
            val bx = 1575f + sin(t * 9f + i * 2f) * 70f - i * 30f * t
            val by = 590f - t * (220f + i * 40f)
            val wing = 6f + abs(sin(frame / 70.0 + i)).toFloat() * 14f
            drawRect(Color(0xFFFFD54A), at(bx - wing, by), Size(wing * c, 14f * c))
            drawRect(Color(0xFFFF8CC6), at(bx + 4f, by), Size(wing * c, 14f * c))
        }
        // Plush cats say hello with a heart
        if (left("shelfCat") > 0) heart(175f, 190f - (1500 - left("shelfCat")) / 40f)
        if (left("smallCat") > 0) heart(1965f, 520f - (1500 - left("smallCat")) / 40f)
        // Stars pop out of the pictures
        if (left("poster") > 0) for (i in 0..5)
            star(355f + i * 47f % 120, 230f + i * 71f % 160, (sin(frame / 110.0 + i).toFloat() + 1f) * 10f, gold)
        if (left("frame") > 0) for (i in 0..4)
            star(1915f + i * 41f % 110, 215f + i * 53f % 110, (sin(frame / 110.0 + i).toFloat() + 1f) * 9f, Color.White)
        // The bed puffs out feathers
        val puff = left("bed")
        if (puff > 0) for (i in 0..11) {
            val t = (2500 - puff) / 2500f
            val fxp = 230f + (i - 6) * 32f * (0.3f + t)
            val fyp = 700f - sin(t * PI).toFloat() * (90f + i % 4 * 30f) + t * 60f
            drawRect(Color.White.copy(alpha = 1f - t), at(fxp, fyp), Size(18f * c, 9f * c))
        }

        // Record player, with light going round the vinyl while it plays
        image(player, 640f, 815f, 270f, 191f, 1f)
        val spin = if (Music.playing) frame / 300.0 else 0.6
        for (i in 0..1) {
            val angle = spin + i * PI
            drawCircle(
                Color(0x99FFFFFF), 4f * c,
                at(762f + kotlin.math.cos(angle).toFloat() * 46f, 875f + sin(angle).toFloat() * 26f)
            )
        }
        // The + button picks her own song
        drawRect(Color(0xFF5B4A8A), at(925f, 885f), Size(70f * c, 70f * c))
        drawRect(Color.White, at(955f, 900f), Size(10f * c, 40f * c))
        drawRect(Color.White, at(940f, 915f), Size(40f * c, 10f * c))
        if (Music.playing) for (i in 0..2) { // floating notes
            val step = ((frame / 20 + i * 45) % 135).toFloat()
            val nx = 720f + i * 40f + sin(step / 20f) * 12f
            val ink = Color.White.copy(alpha = 1f - step / 135f)
            drawCircle(ink, 9f * c, at(nx, 850f - step))
            drawLine(ink, at(nx + 8f, 850f - step), at(nx + 8f, 818f - step), 4f * c)
        }

        // Speech bubble above her head
        if (frame < sayUntil) {
            val words = speechFor(shown)
            val text = measurer.measure(
                words[lineIndex % words.size],
                androidx.compose.ui.text.TextStyle(color = Color(0xFF3A2A5E), fontSize = (34f * c).toSp()),
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = (460f * c).toInt())
            )
            val pad = 20f * c
            val bw = text.size.width + pad * 2
            val bh = text.size.height + pad * 2
            val tip = at(spot(shown).girlX, 430f)
            val corner = Offset(tip.x - bw / 2, tip.y - bh - 14f * c)
            val round = androidx.compose.ui.geometry.CornerRadius(18f * c)
            drawRoundRect(Color(0xFF3A2A5E), Offset(corner.x - 5f * c, corner.y - 5f * c), Size(bw + 10f * c, bh + 10f * c), round)
            drawRoundRect(Color(0xFFFFEAF6), corner, Size(bw, bh), round)
            drawRect(Color(0xFFFFEAF6), Offset(tip.x - 10f * c, corner.y + bh), Size(20f * c, 16f * c))
            drawText(text, topLeft = Offset(corner.x + pad, corner.y + pad))
        }

        // Falling petals
        for (i in 0..17) {
            val y = 90f + (frame / (22f + i % 5 * 4) + i * 137) % 620f
            val x = 590f + i * 67 % 1100 + sin(frame / 700.0 + i).toFloat() * 25f
            drawRect(Color(0xFFFFB6E0), at(x, y), Size(12f * c, 8f * c))
        }

        // Twinkles show which objects open something
        listOf(690f to 535f, 555f to 460f, 1500f to 750f, 1890f to 555f).forEachIndexed { i, (x, y) ->
            val s = (sin(frame / 300.0 + i * 2).toFloat() + 1f) * 10f
            val color = Color(0xFFFFF2A8)
            drawRect(color, at(x - 3f, y - s), Size(6f * c, 2 * s * c))
            drawRect(color, at(x - s, y - 3f), Size(2 * s * c, 6f * c))
        }
    }
}
