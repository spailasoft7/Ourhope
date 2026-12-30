package com.spaila.ourhope.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

object PixelColors {
    // Dithered pink wallpaper bands
    val BgTop = Color(0xFFFFDCEB)
    val BgMid = Color(0xFFFFC2DC)
    val BgLow = Color(0xFFFFA8CE)
    val BgDeep = Color(0xFFF78CBC)
    val PetalLight = Color(0xFFFFE6F2)
    val PetalPink = Color(0xFFFF90C0)

    // Plum ink & hard pixel shadows
    val Ink = Color(0xFF3A2A5E)
    val DeepShadow = Color(0xFF23163E)
    val SoftInk = Color(0xFF63487E)
    val BerryInk = Color(0xFF8C2457)

    // Surfaces & paper
    val Cream = Color(0xFFFFF7EC)
    val CreamShade = Color(0xFFF2DEC8)
    val Blush = Color(0xFFFFECF5)
    val BlushShade = Color(0xFFFAD0E4)
    val PaperLine = Color(0xFFEFCFE0)
    val White = Color(0xFFFFFFFF)

    // Hardcover book & spine
    val CoverOuter = Color(0xFFD94F8C)
    val CoverInner = Color(0xFFFFB6D9)
    val CoverShade = Color(0xFFA82F68)
    val SpineCrease = Color(0xFF6B1E45)

    // Primary berry button
    val Rose = Color(0xFFE04F91)
    val RoseGloss = Color(0xFFFF8FC2)
    val RoseShadow = Color(0xFFA82E67)

    // Secondary plum-lavender button
    val Plum = Color(0xFF7B5AA6)
    val PlumGloss = Color(0xFFA98CD1)
    val PlumShadow = Color(0xFF4F3573)

    // Danger / delete button
    val Danger = Color(0xFFC93B6B)
    val DangerGloss = Color(0xFFF279A1)
    val DangerShadow = Color(0xFF851F43)

    // Mint / completed
    val Mint = Color(0xFF8AE0BB)
    val MintGloss = Color(0xFFC9F7E2)
    val MintShadow = Color(0xFF4EA682)
    val MintInk = Color(0xFF1F543D)

    // Gold / sparkles / clasps
    val Gold = Color(0xFFFFEC8B)
    val GoldDeep = Color(0xFFE8B93C)
    val GoldShadow = Color(0xFF9C7214)

    // Pastels
    val Peach = Color(0xFFFFCFAF)
    val PeachAccent = Color(0xFFD97254)
    val Sky = Color(0xFFBCE0FF)
    val SkyAccent = Color(0xFF4682BF)
    val Lavender = Color(0xFFDCCBFF)
    val LavenderAccent = Color(0xFF7350BA)
}

fun pixelTextStyle(
    color: Color = PixelColors.Ink,
    size: TextUnit = 15.sp,
    bold: Boolean = false,
    lineHeight: TextUnit = TextUnit.Unspecified
): TextStyle = TextStyle(
    color = color,
    fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
    fontFamily = FontFamily.Monospace,
    lineHeight = lineHeight
)

// Crisp stepped-corner pixel rectangle (zero rounded corners)
fun DrawScope.drawSteppedRect(
    color: Color,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    step: Float
) {
    val s = step.coerceAtMost(minOf(width, height) / 4f)
    if (s <= 0f) {
        drawRect(color, Offset(left, top), Size(width, height))
        return
    }
    val right = left + width
    val bottom = top + height
    val path = Path().apply {
        moveTo(left + s, top)
        lineTo(right - s, top)
        lineTo(right - s, top + s)
        lineTo(right, top + s)
        lineTo(right, bottom - s)
        lineTo(right - s, bottom - s)
        lineTo(right - s, bottom)
        lineTo(left + s, bottom)
        lineTo(left + s, bottom - s)
        lineTo(left, bottom - s)
        lineTo(left, top + s)
        lineTo(left + s, top + s)
        close()
    }
    drawPath(path, color)
}

// Universal animated pink pixel wallpaper: dithered bands, gingham weave, pixel hearts, stars & falling petals
@Composable
fun PixelPinkBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { tick = it }
        }
    }

    Box(modifier.fillMaxSize().background(PixelColors.BgMid)) {
        Canvas(Modifier.fillMaxSize().clipToBounds()) {
            val u = 8.dp.toPx()
            val w = size.width
            val h = size.height

            // 1. Horizontal banded pink wallpaper with Bayer-style checker dither transitions
            val bands = listOf(PixelColors.BgTop, PixelColors.BgMid, PixelColors.BgLow, PixelColors.BgDeep)
            val bandH = h / bands.size
            bands.forEachIndexed { idx, col ->
                drawRect(col, Offset(0f, idx * bandH), Size(w, bandH + 2f))
                if (idx > 0) {
                    val yBase = (idx * bandH / u).toInt() * u
                    var x = 0f
                    var i = 0
                    while (x < w) {
                        if (i % 2 == 0) drawRect(bands[idx - 1], Offset(x, yBase), Size(u, u))
                        else drawRect(col, Offset(x, yBase - u), Size(u, u))
                        if (i % 4 == 0) drawRect(bands[idx - 1], Offset(x, yBase + u), Size(u, u))
                        if (i % 4 == 2) drawRect(col, Offset(x, yBase - 2 * u), Size(u, u))
                        x += u
                        i++
                    }
                }
            }

            // 2. Subtle pixel gingham weave
            val stripeStep = u * 9
            var sx = 0f
            while (sx < w) {
                drawRect(PixelColors.White.copy(alpha = 0.08f), Offset(sx, 0f), Size(u * 2, h))
                sx += stripeStep
            }
            var sy = 0f
            while (sy < h) {
                drawRect(PixelColors.White.copy(alpha = 0.07f), Offset(0f, sy), Size(w, u * 2))
                sy += stripeStep
            }

            // 3. Repeating mini pixel hearts & twinkling pixel stars
            val tile = u * 14
            var row = 0
            var gy = u * 3
            while (gy < h) {
                var colIdx = 0
                var gx = if (row % 2 == 0) u * 3 else u * 10
                while (gx < w) {
                    if ((row + colIdx) % 2 == 0) {
                        val hs = u * 0.55f
                        val hc = PixelColors.White.copy(alpha = 0.25f)
                        drawRect(hc, Offset(gx + hs, gy), Size(hs * 2, hs))
                        drawRect(hc, Offset(gx + hs * 4, gy), Size(hs * 2, hs))
                        drawRect(hc, Offset(gx, gy + hs), Size(hs * 7, hs * 2))
                        drawRect(hc, Offset(gx + hs, gy + hs * 3), Size(hs * 5, hs))
                        drawRect(hc, Offset(gx + hs * 2, gy + hs * 4), Size(hs * 3, hs))
                        drawRect(hc, Offset(gx + hs * 3, gy + hs * 5), Size(hs, hs))
                    } else {
                        val twinkle = (sin(tick / 420.0 + row * 1.7 + colIdx * 2.3).toFloat() + 1f) * 0.5f
                        val sc = if (twinkle > 0.65f) PixelColors.Gold.copy(alpha = 0.58f)
                        else PixelColors.White.copy(alpha = 0.28f)
                        val ss = u * (0.45f + twinkle * 0.25f)
                        drawRect(sc, Offset(gx + ss, gy - ss), Size(ss, ss * 3))
                        drawRect(sc, Offset(gx, gy), Size(ss * 3, ss))
                    }
                    gx += tile
                    colIdx++
                }
                gy += tile
                row++
            }

            // 4. Gently drifting sakura pixel petals
            val pUnit = u * 0.65f
            for (i in 0..13) {
                val speed = 28f + (i % 4) * 7f
                val py = ((tick / speed + i * 97f) % (h + 60f)) - 30f
                val px = ((i * 173f) % w) + sin(tick / 900.0 + i * 1.4).toFloat() * (u * 3f)
                val pc = if (i % 2 == 0) PixelColors.PetalLight else PixelColors.White.copy(alpha = 0.72f)
                drawRect(PixelColors.BerryInk.copy(alpha = 0.14f), Offset(px + pUnit * 0.4f, py + pUnit * 0.4f), Size(pUnit * 2f, pUnit * 1.2f))
                drawRect(pc, Offset(px, py), Size(pUnit * 2f, pUnit * 1.2f))
                drawRect(PixelColors.PetalPink.copy(alpha = 0.7f), Offset(px + pUnit * 1.4f, py), Size(pUnit * 0.6f, pUnit * 0.7f))
            }

            // 5. Pixel lace border along top and bottom edges
            val trim = u * 0.55f
            var tx = 0f
            var ti = 0
            while (tx < w) {
                val tc = if (ti % 2 == 0) PixelColors.Ink.copy(alpha = 0.18f) else PixelColors.White.copy(alpha = 0.38f)
                drawRect(tc, Offset(tx, 0f), Size(trim * 2, trim))
                drawRect(tc, Offset(tx, h - trim), Size(trim * 2, trim))
                tx += trim * 2
                ti++
            }
        }
        content()
    }
}

// Multi-layer detailed pixel container with stepped corners, inner bevels, shadow, optional stitching & corner blossoms
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    fillColor: Color = PixelColors.Cream,
    borderColor: Color = PixelColors.Ink,
    innerHighlight: Color = PixelColors.White.copy(alpha = 0.85f),
    innerShade: Color = PixelColors.CreamShade,
    accentFrame: Color? = null,
    showCornerBlossoms: Boolean = false,
    stepDp: Dp = 4.dp,
    borderDp: Dp = 3.dp,
    shadowDp: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.drawBehind {
            val step = stepDp.toPx()
            val bw = borderDp.toPx()
            val sh = shadowDp.toPx()
            val w = size.width
            val h = size.height

            if (sh > 0f) {
                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.30f), sh, sh, w, h, step)
            }
            drawSteppedRect(borderColor, 0f, 0f, w, h, step)
            drawSteppedRect(fillColor, bw, bw, w - bw * 2, h - bw * 2, (step - bw * 0.4f).coerceAtLeast(2f))
            val bevel = 2.dp.toPx()
            drawRect(innerHighlight, Offset(bw + step * 0.6f, bw), Size((w - bw * 2 - step * 1.2f).coerceAtLeast(0f), bevel))
            drawRect(innerHighlight, Offset(bw, bw + step * 0.6f), Size(bevel, (h - bw * 2 - step * 1.2f).coerceAtLeast(0f)))
            drawRect(innerShade, Offset(bw + step * 0.6f, h - bw - bevel), Size((w - bw * 2 - step * 1.2f).coerceAtLeast(0f), bevel))
            drawRect(innerShade, Offset(w - bw - bevel, bw + step * 0.6f), Size(bevel, (h - bw * 2 - step * 1.2f).coerceAtLeast(0f)))

            if (accentFrame != null) {
                val inset = bw + 4.dp.toPx()
                val dash = 4.dp.toPx()
                val gap = 3.dp.toPx()
                val t = 1.5.dp.toPx()
                var x = inset + 4.dp.toPx()
                while (x < w - inset - 4.dp.toPx()) {
                    val seg = minOf(dash, w - inset - 4.dp.toPx() - x)
                    drawRect(accentFrame, Offset(x, inset), Size(seg, t))
                    drawRect(accentFrame, Offset(x, h - inset - t), Size(seg, t))
                    x += dash + gap
                }
                var y = inset + 4.dp.toPx()
                while (y < h - inset - 4.dp.toPx()) {
                    val seg = minOf(dash, h - inset - 4.dp.toPx() - y)
                    drawRect(accentFrame, Offset(inset, y), Size(t, seg))
                    drawRect(accentFrame, Offset(w - inset - t, y), Size(t, seg))
                    y += dash + gap
                }
            }

            if (showCornerBlossoms) {
                val s = 2.5.dp.toPx()
                val off = bw + 4.dp.toPx()
                val corners = listOf(
                    Offset(off, off),
                    Offset(w - off - s * 3, off),
                    Offset(off, h - off - s * 3),
                    Offset(w - off - s * 3, h - off - s * 3)
                )
                corners.forEach { c ->
                    drawRect(PixelColors.RoseGloss, Offset(c.x + s, c.y), Size(s, s))
                    drawRect(PixelColors.RoseGloss, Offset(c.x, c.y + s), Size(s, s))
                    drawRect(PixelColors.RoseGloss, Offset(c.x + s * 2, c.y + s), Size(s, s))
                    drawRect(PixelColors.RoseGloss, Offset(c.x + s, c.y + s * 2), Size(s, s))
                    drawRect(PixelColors.Gold, Offset(c.x + s, c.y + s), Size(s, s))
                }
            }
        }.padding(contentPadding),
        content = content
    )
}

enum class PixelIcon {
    HOME, BACK, PLUS, CHECK, CLOSE, EDIT, TRASH, HEART, CAMERA, LINK, LEAF, SPARKLE, BOOK, MENU, LOCK, STAR
}

@Composable
fun PixelIconArt(
    icon: PixelIcon,
    color: Color = PixelColors.White,
    accent: Color = PixelColors.Gold,
    modifier: Modifier = Modifier.size(18.dp)
) {
    val grid = remember(icon) {
        when (icon) {
            PixelIcon.HOME -> arrayOf(
                "...#...",
                "..#A#..",
                ".#####.",
                "##.#.##",
                ".#...#.",
                ".#.#.#.",
                ".#####."
            )
            PixelIcon.BACK -> arrayOf(
                "...#...",
                "..##...",
                ".#####.",
                "#######",
                ".#####.",
                "..##...",
                "...#..."
            )
            PixelIcon.PLUS -> arrayOf(
                "...#...",
                "...#...",
                "...#...",
                "#######",
                "...#...",
                "...#...",
                "...#..."
            )
            PixelIcon.CHECK -> arrayOf(
                ".......",
                "......#",
                ".....##",
                "#...##.",
                "##.##..",
                ".###...",
                "..#...."
            )
            PixelIcon.CLOSE -> arrayOf(
                "#.....#",
                "##...##",
                ".##.##.",
                "..###..",
                ".##.##.",
                "##...##",
                "#.....#"
            )
            PixelIcon.EDIT -> arrayOf(
                ".....##",
                "....#A#",
                "...###.",
                "..###..",
                ".###...",
                "#A#....",
                "##....."
            )
            PixelIcon.TRASH -> arrayOf(
                "..###..",
                ".#####.",
                "#######",
                ".#.#.#.",
                ".#.#.#.",
                ".#.#.#.",
                "..###.."
            )
            PixelIcon.HEART -> arrayOf(
                ".##.##.",
                "#A####.",
                "#######",
                "#######",
                ".#####.",
                "..###..",
                "...#..."
            )
            PixelIcon.CAMERA -> arrayOf(
                "..###..",
                "#######",
                "#..#..#",
                "#.#A#.#",
                "#..#..#",
                "#######",
                "......."
            )
            PixelIcon.LINK -> arrayOf(
                "...####",
                "..#...#",
                ".#.#..#",
                "####.##",
                "#..#.#.",
                "#...#..",
                "####..."
            )
            PixelIcon.LEAF -> arrayOf(
                "....###",
                "..##AA#",
                ".###A#.",
                ".##A##.",
                ".#A##..",
                "#A#....",
                "#......"
            )
            PixelIcon.SPARKLE -> arrayOf(
                "...#...",
                "...#...",
                "..#A#..",
                "##AAA##",
                "..#A#..",
                "...#...",
                "...#..."
            )
            PixelIcon.BOOK -> arrayOf(
                "###.###",
                "#A#.#A#",
                "#A#.#A#",
                "###.###",
                "#A#.#A#",
                "#######",
                "..###.."
            )
            PixelIcon.MENU -> arrayOf(
                ".......",
                ".#####.",
                ".......",
                ".#####.",
                ".......",
                ".#####.",
                "......."
            )
            PixelIcon.LOCK -> arrayOf(
                "..###..",
                ".#...#.",
                ".#...#.",
                "#######",
                "###A###",
                "###A###",
                "#######"
            )
            PixelIcon.STAR -> arrayOf(
                "...#...",
                "..###..",
                "###A###",
                ".#AAA#.",
                ".##A##.",
                "#.#.#.#",
                "#.....#"
            )
        }
    }

    Canvas(modifier) {
        val rows = grid.size
        val cols = grid[0].length
        val u = minOf(size.width / cols, size.height / rows)
        val ox = (size.width - u * cols) / 2f
        val oy = (size.height - u * rows) / 2f
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val ch = grid[r][c]
                if (ch != '.') {
                    val col = if (ch == 'A') accent else color
                    drawRect(col, Offset(ox + c * u, oy + r * u), Size(u + 0.5f, u + 0.5f))
                }
            }
        }
    }
}

// Detailed 3D bevelled pixel button with stepped corners, top gloss, press animation & optional pixel icon
@Composable
fun PixelButton(
    label: String,
    modifier: Modifier = Modifier,
    icon: PixelIcon? = null,
    fillColor: Color = PixelColors.Rose,
    glossColor: Color = PixelColors.RoseGloss,
    shadeColor: Color = PixelColors.RoseShadow,
    textColor: Color = PixelColors.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift = if (pressed && enabled) 2.dp else 0.dp
    val bg = if (enabled) fillColor else Color(0xFF9C8EB2)
    val gl = if (enabled) glossColor else Color(0xFFB9AEC9)
    val sd = if (enabled) shadeColor else Color(0xFF726487)

    Box(
        modifier = modifier
            .offset(y = shift)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .drawBehind {
                val step = 3.dp.toPx()
                val bw = 2.5.dp.toPx()
                val bottomLip = if (pressed && enabled) 2.dp.toPx() else 4.dp.toPx()
                val w = size.width
                val h = size.height

                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.28f), 0f, if (pressed) 1.dp.toPx() else 3.dp.toPx(), w, h, step)
                drawSteppedRect(PixelColors.Ink, 0f, 0f, w, h, step)
                drawSteppedRect(sd, bw, bw, w - bw * 2, h - bw * 2, 2f)
                drawSteppedRect(bg, bw, bw, w - bw * 2, (h - bw * 2 - bottomLip).coerceAtLeast(4f), 2f)
                drawRect(gl, Offset(bw + step, bw + 1.dp.toPx()), Size((w - bw * 2 - step * 2).coerceAtLeast(0f), 2.5.dp.toPx()))
                drawRect(PixelColors.White.copy(alpha = 0.45f), Offset(bw + step, bw + 1.dp.toPx()), Size(4.dp.toPx(), 2.5.dp.toPx()))
            }
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .padding(bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                PixelIconArt(icon = icon, color = textColor, accent = PixelColors.Gold, modifier = Modifier.size(14.dp))
            }
            BasicText(label, style = pixelTextStyle(color = if (enabled) textColor else Color(0xFFEDE8F5), size = 12.sp, bold = true))
        }
    }
}

@Composable
fun PixelIconButton(
    icon: PixelIcon,
    modifier: Modifier = Modifier,
    fillColor: Color = PixelColors.Rose,
    glossColor: Color = PixelColors.RoseGloss,
    shadeColor: Color = PixelColors.RoseShadow,
    iconColor: Color = PixelColors.White,
    accentColor: Color = PixelColors.Gold,
    size: Dp = 38.dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift = if (pressed && enabled) 2.dp else 0.dp
    val bg = if (enabled) fillColor else Color(0xFF9C8EB2)
    val gl = if (enabled) glossColor else Color(0xFFB9AEC9)
    val sd = if (enabled) shadeColor else Color(0xFF726487)

    Box(
        modifier = modifier
            .size(size)
            .offset(y = shift)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .drawBehind {
                val step = 3.dp.toPx()
                val bw = 2.5.dp.toPx()
                val bottomLip = if (pressed && enabled) 2.dp.toPx() else 4.dp.toPx()
                val w = this.size.width
                val h = this.size.height

                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.28f), 0f, if (pressed) 1.dp.toPx() else 3.dp.toPx(), w, h, step)
                drawSteppedRect(PixelColors.Ink, 0f, 0f, w, h, step)
                drawSteppedRect(sd, bw, bw, w - bw * 2, h - bw * 2, 2f)
                drawSteppedRect(bg, bw, bw, w - bw * 2, (h - bw * 2 - bottomLip).coerceAtLeast(4f), 2f)
                drawRect(gl, Offset(bw + step, bw + 1.dp.toPx()), Size((w - bw * 2 - step * 2).coerceAtLeast(0f), 2.5.dp.toPx()))
            }
            .padding(bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelIconArt(icon = icon, color = iconColor, accent = accentColor, modifier = Modifier.size(size * 0.44f))
    }
}

@Composable
fun PixelChip(
    label: String,
    selected: Boolean,
    selectedColor: Color = PixelColors.Rose,
    selectedTextColor: Color = PixelColors.White,
    onClick: () -> Unit
) {
    val bg = if (selected) selectedColor else PixelColors.Cream
    val fg = if (selected) selectedTextColor else PixelColors.Ink
    Box(
        modifier = Modifier
            .clickable(onClick = onClick)
            .drawBehind {
                val step = 2.dp.toPx()
                val bw = 2.dp.toPx()
                val w = size.width
                val h = size.height
                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.22f), 1.5.dp.toPx(), 2.dp.toPx(), w, h, step)
                drawSteppedRect(PixelColors.Ink, 0f, 0f, w, h, step)
                drawSteppedRect(bg, bw, bw, w - bw * 2, h - bw * 2, 1.5f)
                drawRect(PixelColors.White.copy(alpha = if (selected) 0.35f else 0.72f), Offset(bw + step, bw), Size((w - bw * 2 - step * 2).coerceAtLeast(0f), 2.dp.toPx()))
            }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(label, style = pixelTextStyle(color = fg, size = 11.sp, bold = selected))
    }
}

// Crisp ribbon header banner with stepped pixel ends and heart studs
@Composable
fun PixelTitleRibbon(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .drawBehind {
                val step = 3.dp.toPx()
                val bw = 2.5.dp.toPx()
                val w = size.width
                val h = size.height
                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.26f), 2.dp.toPx(), 3.dp.toPx(), w, h, step)
                drawSteppedRect(PixelColors.Ink, 0f, 0f, w, h, step)
                drawSteppedRect(PixelColors.Cream, bw, bw, w - bw * 2, h - bw * 2, 2f)
                drawRect(PixelColors.RoseGloss.copy(alpha = 0.38f), Offset(bw + step, bw), Size((w - bw * 2 - step * 2).coerceAtLeast(0f), 3.dp.toPx()))
                drawRect(PixelColors.BlushShade, Offset(bw + step, h - bw - 3.dp.toPx()), Size((w - bw * 2 - step * 2).coerceAtLeast(0f), 3.dp.toPx()))
                val s = 2.dp.toPx()
                listOf(bw + 6.dp.toPx(), w - bw - 6.dp.toPx() - s * 3).forEach { hx ->
                    val hy = (h - s * 3) / 2f
                    drawRect(PixelColors.Rose, Offset(hx, hy), Size(s, s))
                    drawRect(PixelColors.Rose, Offset(hx + s * 2, hy), Size(s, s))
                    drawRect(PixelColors.Rose, Offset(hx, hy + s), Size(s * 3, s))
                    drawRect(PixelColors.Rose, Offset(hx + s, hy + s * 2), Size(s, s))
                }
            }
            .padding(horizontal = 24.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(title, style = pixelTextStyle(color = PixelColors.BerryInk, size = 13.sp, bold = true))
            if (!subtitle.isNullOrBlank()) {
                BasicText(subtitle, style = pixelTextStyle(color = PixelColors.SoftInk, size = 10.sp, bold = true))
            }
        }
    }
}

// Pixel diamond page indicator
@Composable
fun PixelPageDots(
    count: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    if (count <= 9) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until count) {
                val active = i == currentIndex
                Box(
                    Modifier
                        .size(if (active) 10.dp else 7.dp)
                        .drawBehind {
                            val u = size.width / 3f
                            val fill = if (active) PixelColors.Rose else PixelColors.Cream
                            drawRect(PixelColors.Ink, Offset(u, 0f), Size(u, u * 3))
                            drawRect(PixelColors.Ink, Offset(0f, u), Size(u * 3, u))
                            drawRect(fill, Offset(u, u * 0.55f), Size(u, u * 1.9f))
                            drawRect(fill, Offset(u * 0.55f, u), Size(u * 1.9f, u))
                        }
                )
            }
        }
    } else {
        BasicText(
            "${currentIndex + 1} / $count",
            modifier = modifier,
            style = pixelTextStyle(color = PixelColors.Ink, size = 12.sp, bold = true)
        )
    }
}

// Extra-detailed 24x21 pixel gift box with shaded pink wrapping, ribbon bow, gold padlock, bob & twinkling stars
@Composable
fun PixelGiftBoxArt(modifier: Modifier = Modifier) {
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) { withFrameMillis { tick = it } }
    }
    val bob = sin(tick / 420.0).toFloat() * 4f

    Canvas(modifier.offset(y = bob.dp)) {
        val grid = arrayOf(
            ".........OO..OO.........",
            "........OPLOOPLO........",
            ".......OPLWPPWLPO.......",
            ".......OPPLRRPLPO.......",
            "........OORRRROO........",
            "..OOOOOOOOOOOOOOOOOOOO..",
            "..ORWWWWWWWWWWWWWWWTRO..",
            "..ORWWPPLPPRRLPPWPPSRO..",
            "..ORSSPPPPPRRPPPPSSSRO..",
            "..ORRRRRRRRRRRRRRRRRRO..",
            "..OOOOOOOOOOOOOOOOOOOO..",
            "...OBBWWWWWRRWWWWWPBO...",
            "...OBWPPPPPRRPPPPPPSO...",
            "...OBPPPPPPGGPPPPPPSO...",
            "...OBWWPPPGYYGPPPPPSO...",
            "...OBPPPPPGYOGPPPPPSO...",
            "...OBWWPPPGYYGPPPPPSO...",
            "...OBPPPPPPGGPPPPPPSO...",
            "...OBPPPPLLRRLLPPPPSO...",
            "...OBSSSSSSRRSSSSSSSO...",
            "...OOOOOOOOOOOOOOOOOO..."
        )
        val palette = mapOf(
            'O' to PixelColors.Ink,
            'R' to Color(0xFFD94F8C),
            'P' to Color(0xFFFFB6D9),
            'L' to Color(0xFFFF8EC2),
            'W' to Color(0xFFFFECF5),
            'B' to Color(0xFFFFCDE5),
            'S' to Color(0xFFE08CB5),
            'T' to Color(0xFFA82F68),
            'G' to PixelColors.GoldDeep,
            'Y' to PixelColors.Gold
        )
        val rows = grid.size
        val cols = grid[0].length
        val u = minOf(size.width / cols, size.height / (rows + 2))
        val ox = (size.width - u * cols) / 2f
        val oy = (size.height - u * rows) / 2f

        // Pixel ground shadow
        drawRect(PixelColors.DeepShadow.copy(alpha = 0.16f), Offset(ox + 3 * u, oy + (rows + 0.4f) * u), Size(18 * u, 1.3f * u))

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val ch = grid[r][c]
                val col = palette[ch] ?: continue
                drawRect(col, Offset(ox + c * u, oy + r * u), Size(u + 0.5f, u + 0.5f))
            }
        }

        // Animated twinkling pixel sparkles
        val stars = listOf(
            Triple(2f, 3f, 0.0),
            Triple(22f, 4f, 1.8),
            Triple(1.5f, 15f, 3.2),
            Triple(22.5f, 14f, 4.7)
        )
        stars.forEach { (sx, sy, phase) ->
            val pulse = (sin(tick / 260.0 + phase).toFloat() + 1f) * 0.5f
            val r = (0.5f + pulse * 0.55f) * u
            val starCol = if (pulse > 0.55f) PixelColors.Gold else PixelColors.White
            drawRect(starCol, Offset(ox + sx * u - r * 0.35f, oy + sy * u - r), Size(r * 0.7f, r * 2f))
            drawRect(starCol, Offset(ox + sx * u - r, oy + sy * u - r * 0.35f), Size(r * 2f, r * 0.7f))
        }
    }
}

// TRUE spine-hinged open-book page-flip animation!
// The book cover, spine, and opposite page STAY STILL while ONLY the turning leaf curls over
// the center spine, following the user's finger in real time.
@Composable
fun PixelSpineFlipBook(
    pageCount: Int,
    currentIndex: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onTapPage: (() -> Unit)? = null,
    onLongPressPage: (() -> Unit)? = null,
    leftHalf: @Composable BoxScope.(index: Int) -> Unit,
    rightHalf: @Composable BoxScope.(index: Int) -> Unit
) {
    val safeIndex = currentIndex.coerceIn(0, maxOf(pageCount - 1, 0))
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    val progress = remember { Animatable(0f) }
    var dragDir by remember { mutableStateOf(0) } // +1 forward (swipe left), -1 backward (swipe right)
    var isAnimating by remember { mutableStateOf(false) }
    var bookWidthPx by remember { mutableStateOf(800f) }

    val canForward = safeIndex < pageCount - 1
    val canBackward = safeIndex > 0

    fun animateTurn(dir: Int, complete: Boolean) {
        if (isAnimating) return
        val allowed = if (dir > 0) canForward else canBackward
        isAnimating = true
        dragDir = dir
        scope.launch {
            if (complete && allowed) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = ((1f - progress.value) * 420f).roundToInt().coerceIn(140, 420),
                        easing = FastOutSlowInEasing
                    )
                )
                val target = if (dir > 0) safeIndex + 1 else safeIndex - 1
                onPageChange(target.coerceIn(0, maxOf(pageCount - 1, 0)))
            } else {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = (progress.value * 260f).roundToInt().coerceIn(110, 260),
                        easing = FastOutSlowInEasing
                    )
                )
            }
            progress.snapTo(0f)
            dragDir = 0
            isAnimating = false
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { bookWidthPx = it.width.toFloat().coerceAtLeast(300f) }
            .pointerInput(safeIndex, pageCount, isAnimating) {
                detectTapGestures(
                    onTap = { if (!isAnimating) onTapPage?.invoke() },
                    onLongPress = { if (!isAnimating) onLongPressPage?.invoke() }
                )
            }
            .pointerInput(safeIndex, pageCount, isAnimating) {
                var totalDrag = 0f
                var lastDelta = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (isAnimating) return@detectHorizontalDragGestures
                        totalDrag = 0f
                        lastDelta = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (isAnimating) return@detectHorizontalDragGestures
                        totalDrag += dragAmount
                        lastDelta = dragAmount
                        val dir = if (totalDrag < 0f) 1 else if (totalDrag > 0f) -1 else 0
                        if (dir == 0) return@detectHorizontalDragGestures
                        dragDir = dir
                        val allowed = if (dir > 0) canForward else canBackward
                        val raw = abs(totalDrag) / (bookWidthPx * 0.46f)
                        val clamped = if (allowed) raw.coerceIn(0f, 1f) else (raw * 0.22f).coerceIn(0f, 0.10f)
                        scope.launch { progress.snapTo(clamped) }
                    },
                    onDragEnd = {
                        if (isAnimating || dragDir == 0) return@detectHorizontalDragGestures
                        val dir = dragDir
                        val allowed = if (dir > 0) canForward else canBackward
                        val flicked = if (dir > 0) lastDelta < -16f else lastDelta > 16f
                        val complete = allowed && (progress.value >= 0.20f || (flicked && progress.value >= 0.05f))
                        animateTurn(dir, complete)
                    },
                    onDragCancel = {
                        if (!isAnimating && dragDir != 0) {
                            animateTurn(dragDir, complete = false)
                        }
                    }
                )
            }
            .drawBehind {
                val step = 5.dp.toPx()
                val w = size.width
                val h = size.height
                drawSteppedRect(PixelColors.DeepShadow.copy(alpha = 0.34f), 5.dp.toPx(), 6.dp.toPx(), w, h, step)
                drawSteppedRect(PixelColors.Ink, 0f, 0f, w, h, step)
                val bw = 3.dp.toPx()
                drawSteppedRect(PixelColors.CoverShade, bw, bw, w - bw * 2, h - bw * 2, 3f)
                drawSteppedRect(PixelColors.CoverOuter, bw, bw, w - bw * 2, h - bw * 2 - 4.dp.toPx(), 3f)
                drawRect(PixelColors.CoverInner.copy(alpha = 0.65f), Offset(bw + 6.dp.toPx(), bw + 2.dp.toPx()), Size((w - bw * 2 - 12.dp.toPx()).coerceAtLeast(0f), 2.5.dp.toPx()))
                // Gold pixel corner clasps
                val cs = 3.dp.toPx()
                val corners = listOf(
                    Offset(bw + 2.dp.toPx(), bw + 2.dp.toPx()),
                    Offset(w - bw - 2.dp.toPx() - cs * 3, bw + 2.dp.toPx()),
                    Offset(bw + 2.dp.toPx(), h - bw - 6.dp.toPx() - cs * 3),
                    Offset(w - bw - 2.dp.toPx() - cs * 3, h - bw - 6.dp.toPx() - cs * 3)
                )
                corners.forEach { c ->
                    drawRect(PixelColors.GoldShadow, Offset(c.x, c.y), Size(cs * 3, cs * 3))
                    drawRect(PixelColors.Gold, Offset(c.x, c.y), Size(cs * 2.2f, cs * 2.2f))
                }
            }
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 12.dp)
    ) {
        val p = progress.value
        val activeDir = dragDir
        val forwardAllowed = activeDir > 0 && canForward
        val backwardAllowed = activeDir < 0 && canBackward
        val targetIndex = when {
            forwardAllowed -> safeIndex + 1
            backwardAllowed -> safeIndex - 1
            else -> safeIndex
        }

        // Paper block stack with visible cream thickness edges
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    drawRect(PixelColors.Ink, Offset(0f, 0f), Size(w, h))
                    drawRect(PixelColors.CreamShade, Offset(2.dp.toPx(), 2.dp.toPx()), Size(w - 4.dp.toPx(), h - 4.dp.toPx()))
                    drawRect(PixelColors.PaperLine, Offset(2.dp.toPx(), h - 5.dp.toPx()), Size(w - 4.dp.toPx(), 2.dp.toPx()))
                }
                .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 5.dp)
        ) {
            // LAYER 1: Stationary open spread underneath
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(PixelColors.Cream)
                        .clipToBounds()
                ) {
                    val shownLeft = if (backwardAllowed) targetIndex else safeIndex
                    leftHalf(shownLeft)
                    if (backwardAllowed && p < 0.5f) {
                        Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = (1f - p * 2f) * 0.30f)))
                    }
                    Box(Modifier.fillMaxHeight().width(12.dp).align(Alignment.CenterEnd).background(PixelColors.Ink.copy(alpha = 0.08f)))
                    Box(Modifier.fillMaxHeight().width(4.dp).align(Alignment.CenterEnd).background(PixelColors.Ink.copy(alpha = 0.14f)))
                }

                // Center spine crease
                Box(Modifier.fillMaxHeight().width(4.dp).background(PixelColors.SpineCrease))

                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(PixelColors.Cream)
                        .clipToBounds()
                ) {
                    val shownRight = if (forwardAllowed) targetIndex else safeIndex
                    rightHalf(shownRight)
                    if (forwardAllowed && p < 0.5f) {
                        Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = (1f - p * 2f) * 0.30f)))
                    }
                    Box(Modifier.fillMaxHeight().width(12.dp).align(Alignment.CenterStart).background(PixelColors.Ink.copy(alpha = 0.08f)))
                    Box(Modifier.fillMaxHeight().width(4.dp).align(Alignment.CenterStart).background(PixelColors.Ink.copy(alpha = 0.14f)))
                }
            }

            // LAYER 2: Turning leaf hinged strictly at the CENTER SPINE
            if (activeDir != 0 && p > 0.001f) {
                Row(Modifier.fillMaxSize()) {
                    if (activeDir > 0) {
                        if (p <= 0.5f) {
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.width(4.dp))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                        rotationY = -(p * 180f)
                                        cameraDistance = 16f * density
                                    }
                                    .background(PixelColors.Cream)
                                    .clipToBounds()
                            ) {
                                rightHalf(safeIndex)
                                Box(Modifier.fillMaxHeight().width(3.dp).align(Alignment.CenterEnd).background(PixelColors.CreamShade))
                                Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = (p * 2f) * 0.30f)))
                            }
                        } else if (forwardAllowed) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(1f, 0.5f)
                                        rotationY = (1f - p) * 180f
                                        cameraDistance = 16f * density
                                    }
                                    .background(PixelColors.Cream)
                                    .clipToBounds()
                            ) {
                                leftHalf(targetIndex)
                                Box(Modifier.fillMaxHeight().width(3.dp).align(Alignment.CenterStart).background(PixelColors.CreamShade))
                                Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = ((1f - p) * 2f) * 0.30f)))
                            }
                            Spacer(Modifier.width(4.dp))
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        if (p <= 0.5f) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(1f, 0.5f)
                                        rotationY = p * 180f
                                        cameraDistance = 16f * density
                                    }
                                    .background(PixelColors.Cream)
                                    .clipToBounds()
                            ) {
                                leftHalf(safeIndex)
                                Box(Modifier.fillMaxHeight().width(3.dp).align(Alignment.CenterStart).background(PixelColors.CreamShade))
                                Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = (p * 2f) * 0.30f)))
                            }
                            Spacer(Modifier.width(4.dp))
                            Spacer(Modifier.weight(1f))
                        } else if (backwardAllowed) {
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.width(4.dp))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                        rotationY = -((1f - p) * 180f)
                                        cameraDistance = 16f * density
                                    }
                                    .background(PixelColors.Cream)
                                    .clipToBounds()
                            ) {
                                rightHalf(targetIndex)
                                Box(Modifier.fillMaxHeight().width(3.dp).align(Alignment.CenterEnd).background(PixelColors.CreamShade))
                                Box(Modifier.fillMaxSize().background(PixelColors.DeepShadow.copy(alpha = ((1f - p) * 2f) * 0.30f)))
                            }
                        }
                    }
                }
            }

            // Swallowtail pixel ribbon bookmark peeking from top of spine
            Box(
                Modifier
                    .width(12.dp)
                    .height(22.dp)
                    .align(Alignment.TopCenter)
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        drawRect(PixelColors.Ink, Offset(0f, 0f), Size(w, h))
                        drawRect(PixelColors.Rose, Offset(2.dp.toPx(), 0f), Size(w - 4.dp.toPx(), h - 3.dp.toPx()))
                        drawRect(PixelColors.RoseGloss, Offset(2.dp.toPx(), 0f), Size(2.dp.toPx(), h - 6.dp.toPx()))
                        drawRect(PixelColors.Cream, Offset(w / 2f - 2.dp.toPx(), h - 5.dp.toPx()), Size(4.dp.toPx(), 5.dp.toPx()))
                    }
            )
        }
    }
}
