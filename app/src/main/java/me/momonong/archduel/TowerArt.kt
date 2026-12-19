package me.momonong.archduel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.floor

internal val TowerNight = Color(0xFF192945)
internal val Torch = Color(0xFFFFCF70)
private val palette = mapOf(
    '#' to Color(0xFF111B32), 'g' to Torch, 'y' to Color(0xFFFFF3B5),
    'r' to Color(0xFFB35A36), 'b' to Color(0xFF753A2F), 'o' to Color(0xFFE8924B),
    'v' to Color(0xFF7062AF), 'p' to Color(0xFFB8A9EB), 'c' to Color(0xFF6FD1C5),
    's' to Color(0xFF46567C), 'w' to Color(0xFFFFF9DE), 'd' to Color(0xFF303555)
)

internal val keeper = listOf(
    ".......###......", "......#ppv##....", ".....#pvvvvd#...", "....#pvvggd##...",
    "...#pvvvgvd#....", "..#ggggggggg#..g", ".#ppvvvvvvvvd#gy", "#####dgdgd####.r",
    "....#wdddww#...r", "...#pvwwwvvv#..r", "..#pvvwwvvvvd#gr", "..#vvvgwgvvvd#gr",
    ".#pvvvgvgvvvd#.r", ".#vvvvgvgvvvd#.r", "#ppvvvgvgvvvvd#r", "#######d#######r"
)
private val closedChest = listOf(
    "..##########..", ".#gyooooooyg#.", "#gyrrrrrrrryg#", "#gobbbbbbbbog#",
    "#gggggyyggggg#", "#rrrrgygrrrro#", "#gorbggggbrog#", "#gobbbrrbbbog#",
    "#gggggggggggg#", ".############."
)
private val emptyChest = listOf(
    "..##########..", ".#gobbbbbbog#.", ".#gb######bg#.", ".#gb######bg#.",
    "##############", "#g##########g#", "#gggggggggggg#", "#grbbboobbbrg#",
    "#gggggggggggg#", ".############."
)
private val key = listOf(
    ".........####.", "........#gyyg#", ".......#gy##g#", "......#gyg##g#",
    ".....#gy#gggg#", "....#gy#.####.", "..##gy#.......", ".#ggyg#.......",
    "#gy#gg#.......", "#gg###........", ".##..........."
)
internal val badge = listOf(
    "......gg......",".....gyyg.....",".....gyyg.....","gggggyyyyggggg",
    ".gyyyyyyyyyyg.","..ggyyyyyygg..","...ggyyyygg...","...goyyyyog...",
    "..ggyyggyygg..","..gygg..ggyg..","..gg......gg.."
)

internal fun DrawScope.sprite(rows: List<String>, x: Float, y: Float, unit: Float) {
    rows.forEachIndexed { row, line ->
        line.forEachIndexed { column, pixel ->
            palette[pixel]?.let { color ->
                drawRect(color, Offset(x + column * unit, y + row * unit), Size(unit, unit))
            }
        }
    }
}

@Composable
internal fun ChestArt(opened: Boolean, found: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val rows = if (found) key else if (opened) emptyChest else closedChest
        val u = floor(minOf(size.width / 14, size.height / 11)).coerceAtLeast(1f)
        sprite(rows, (size.width - 14 * u) / 2, (size.height - rows.size * u) / 2, u)
    }
}

@Composable
internal fun TowerSky(modifier: Modifier, cleared: Boolean = false) {
    Canvas(modifier) {
        val u = floor(minOf(size.height / 27, size.width / 58)).coerceAtLeast(1f)
        val ground = size.height - 3 * u
        fun block(x: Float, y: Float, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(x, y), Size(w * u, h * u))
        }
        drawRect(TowerNight)
        for (i in 0..23) {
            block(size.width * ((i * 43 + 3) % 101) / 101, (2 + i * 11 % 16) * u, 1, 1,
                if (i % 4 == 0) Torch else Color(0xFF647CA3))
        }
        val bricks = Color(0xFF46567C)
        val roof = Color(0xFF8497BB)
        val door = size.width * .68f
        for (i in -1..1) {
            val left = door + (i * 10 - 5) * u
            val height = if (i == 0) 19 else 13
            val top = ground - height * u
            block(left, top, 10, height, bricks)
            block(left, top, 2, height, Color(0xFF364361))
            block(left - u, top, 12, 2, roof)
            for (j in 0..2) block(left + (j * 4) * u, top - 2 * u, 3, 2, roof)
            block(left + 4 * u, top + 4 * u, 2, 3, Torch)
        }
        block(door - 3 * u, ground - 7 * u, 6, 7, TowerNight)
        block(door - 2 * u, ground - 8 * u, 4, 1, TowerNight)
        if (cleared) sprite(badge, door - 7 * u, ground - 17 * u, u)
        drawRect(roof, Offset(0f, ground), Size(size.width, u))
        drawRect(bricks, Offset(0f, ground + u), Size(size.width, 2 * u))
        sprite(keeper, size.width * .19f, ground - 16 * u, u)
    }
}
