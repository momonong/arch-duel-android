package me.momonong.archduel

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*

internal enum class Vista { MINES, STACKS, LENS, PORT }

private val watcher = listOf(
    "..##........##..","..#sg######gs#..","..#sggggggggs#..",".#ssccwwcccsss#.",
    ".#sccwwcccssss#.",".#dddgccggdddd#.","##d##########d##","#sd#yyyyyyyy#ds#",
    "#sd#roogwgor#ds#","#sd##########ds#",".##ddggggggdd##.",
    "##sssddggddsss##","#cssssddddssssg#","#cs#s##cc##s#sg#","#dd##sggggs##dd#",
    ".##.##ssss##.##.","...#cs#..#sc#...","...####..####..."
)
private val gem = listOf(
    "...####...", "..#wccs#..",".#wwcccs#.","#wwccccss#","#cccccsss#",
    ".#pcccss#.","..#pvvs#..","...#vv#...","....##...."
)

@Composable
internal fun QuestVista(vista: Vista, success: Boolean, modifier: Modifier, boss: Boolean = false,
                        pulse: Int = 0) {
    // One short pixel-art sequence on entry. Idle boards do not request any more frames.
    var frame by remember(vista) { mutableIntStateOf(0) }
    LaunchedEffect(vista) {
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            repeat(32) {
                kotlinx.coroutines.delay(80)
                frame = (it + 1) % 32
            }
        }
    }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(success, pulse) {
        if (success || pulse > 0) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(750, easing = LinearEasing))
        }
    }
    Canvas(modifier.clip(MaterialTheme.shapes.medium)) {
        val u = min(size.height / 44f, size.width / 82f)
        val width = (size.width / u).roundToInt()
        val base = (size.height / u).roundToInt() - 5
        val time = frame / 32f
        val phase = 2 * PI * time
        val tick = (time * 40).toInt()
        val ink = Color(0xFF101C35)
        val blue = Color(0xFF324A75)
        val lilac = Color(0xFF7463AC)
        val sea = Color(0xFF67E3CE)
        val rust = Color(0xFFA94E45)
        val gold = Color(0xFFF7AE55)
        val white = Color(0xFFFFF2C5)
        fun rect(x: Int, y: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(x * u, y * u), Size(w * u, h * u))
        }
        fun light(x: Int, y: Int, c: Color, radius: Int) {
            val at = Offset(u * x, u * y)
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .48f), Color.Transparent), at, radius * u), radius * u, at)
        }
        val sunset = vista == Vista.PORT
        drawRect(Brush.verticalGradient(if (sunset) listOf(lilac, Color(0xFFFF9970), Torch) else
            listOf(ink, if (vista == Vista.STACKS) Color(0xFF6E477A) else blue, Color(0xFF557999))))
        for (i in 1..32) {
            val x = i * 57 % width
            val y = 2 + i * 13 % (base - 7)
            rect(x, y, 1, 1, if ((i + tick) % 6 == 0) white else white.copy(alpha = .35f))
        }
        when (vista) {
            Vista.MINES -> {
                val moon = width / 2
                light(moon, 10, sea, 16)
                for (y in -5..5) {
                    val half = sqrt((30 - y * y).toFloat()).toInt()
                    rect(moon - half, 10 + y, 2 * half, 1, white)
                }
                repeat(3) { layer ->
                    for (x in 0..width step 2) {
                        val h = (base * .28 + 4 * sin((x + layer * 10) * .19) +
                            4 * cos((x + layer * 30) * .09)).roundToInt() + (2 - layer) * 4
                        rect(x, base - h, 2, h, listOf(lilac, blue, ink)[layer])
                    }
                }
                for (side in 0..1) for (i in 0..4) {
                    val x = if (side == 0) i * 4 else width - i * 4
                    val h = 24 - i * 3 + (i % 2) * 6
                    rect(x - 2, base - h, 5, h, blue)
                    rect(x - 1, base - h - 2, 2, h, if (i % 2 == 0) sea else lilac)
                    rect(x - 1, base - h - 3, 1, 5, white)
                }
            }
            Vista.STACKS -> {
                for (x in -2..width step 24) {
                    rect(x, 0, 22, base, ink)
                    for (row in 0..3) {
                        val shelf = base - 2 - row * 9
                        for (k in 1..6) {
                            val h = 4 + (k * 7 + row * 8 + x) % 4
                            val spine = listOf(lilac, rust, blue, Color(0xFF318783))[(k + row * 3) % 4]
                            rect(x + 3 * k, shelf - h, 2, h, spine)
                            rect(x + 3 * k, shelf - 2, 2, 1, gold)
                        }
                        rect(x, shelf, 22, 1, Color(0xFF86516A))
                    }
                    rect(x + 21, 0, 2, base, lilac)
                    rect(x + 21, 0, 1, 11, gold)
                    light(x + 21, 12, gold, 11)
                    rect(x + 20, 10, 3, 5, gold)
                    rect(x + 21, 11, 1, 3, white)
                }
            }
            Vista.LENS -> {
                for (x in 0..width step 13) {
                    rect(x, 2, 12, base, TowerNight)
                    rect(x + 1, 4, 10, 9, blue)
                    rect(x + 2, 5, 8, 1, sea)
                    rect(x + 3, 10, 1, 2, gold)
                }
                val scan = (width * time).roundToInt()
                rect(scan, 4, 1, base - 4, sea)
                light(scan, base - 8, sea, 9)
                for (x in -24..width step 24) {
                    val at = x + (time * 24).toInt()
                    rect(at, base - 11, 13, 11, rust)
                    rect(at + 1, base - 10, 11, 9, gold)
                    rect(at + 5, base - 10, 3, 9, white)
                    rect(at + 8, base - 5, 2, 2, ink)
                }
            }
            Vista.PORT -> {
                val sun = width / 3
                light(sun, 18, gold, 16)
                for (y in -7..7) {
                    val half = sqrt((55 - y * y).toFloat()).toInt()
                    rect(sun - half, 18 + y, half * 2, 1, white)
                }
                for (x in 0..width step 7) {
                    val h = 3 + (7 * x + 9) % 11
                    rect(x, base - 11 - h, 6, h, lilac)
                    rect(x + 2, base - 10 - h, 1, 2, gold)
                }
                rect(0, base - 11, width + 1, 11, blue)
                for (i in 1..30) rect((i * 17 + (time * width).toInt()) % width,
                    base - 1 - i % 10, 2 + i % 8, 1, if (i % 4 == 0) gold else sea.copy(alpha = .5f))
                val x = width / 2
                val y = base - 8 + sin(phase * 2).roundToInt()
                rect(x - 11, y, 23, 2, ink)
                rect(x - 9, y + 2, 18, 2, rust)
                rect(x, y - 20, 1, 20, ink)
                for (row in 1..7) rect(x - row, y - 17 + row * 2, row, 2, white)
                rect(x, y - 20, 6, 3, rust)
            }
        }
        rect(0, base, width + 1, 6, ink)
        for (x in -2..width step 8) {
            rect(x, base, 7, 1, if (sunset) gold else sea)
            rect(x, base + 1, 7, 2, blue)
            rect(x + 4, base + 3, 7, 1, blue)
        }
        val hero = width / 5
        val foe = width * 3 / 4
        val f = burst.value
        val recoil = if (!success && f < .3f) (3 * sin(f * 39)).roundToInt() else 0
        val lift = (sin(phase * 3) * 1.5f).roundToInt()
        sprite(keeper, (hero - 8 + recoil) * u, (base - 16 + min(0, lift)) * u, u)
        light(hero + 7, base - 10 + min(0, lift), Torch, 6)
        if (success) {
            light(foe, base - 13, gold, 19)
            sprite(badge, (foe - 8) * u, (base - 22 + lift) * u, 1.3f * u)
        } else if (boss || vista == Vista.LENS) {
            val scale = if (boss) 1.52f else 1.08f
            sprite(watcher, (foe - 8 * scale) * u, (base - 18 * scale + min(lift, 0)) * u, scale * u)
        } else {
            light(foe, base - 13, sea, 12)
            sprite(gem, (foe - 7) * u, (base - 20 + lift) * u, u * 1.5f)
        }
        if (f < 1) {
            val dest = if (success) foe else hero
            val from = if (success) hero else foe
            val x = (from + (dest - from) * min(1f, f * 2)).roundToInt()
            val y = base - 10 - (sin(min(1f, f * 2) * PI) * 10).roundToInt()
            val fire = if (success) Torch else Color(0xFFFF7777)
            light(x, y, fire, 10)
            rect(x - 1, y - 1, 3, 3, white)
            if (f > .5f) for (i in 0..15) {
                val angle = i * PI / 8
                val dist = (f - .5f) * 38
                rect(dest + (cos(angle) * dist).roundToInt(), y + (sin(angle) * dist).roundToInt(),
                    2, 2, if (i % 2 == 0) fire else white)
            }
        }
    }
}

@Composable
internal fun rememberFeedback(): (Boolean) -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { pass -> haptic.performHapticFeedback(if (pass) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
    }
}

/** Dual pane controls never straddle the hinge. The primary action stays within thumb reach. */
@Composable
internal fun QuestLayout(split: PaneSplit?, heading: String, back: () -> Unit, backLabel: String,
                         scene: @Composable ColumnScope.() -> Unit, play: @Composable ColumnScope.() -> Unit,
                         footer: @Composable ColumnScope.() -> Unit = {}) {
    val left = rememberScrollState()
    val right = rememberScrollState()
    val gap = Arrangement.spacedBy(10.dp)
    val top: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(back) { Text("‹ $backLabel") }
            Text(heading, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
    }
    Row(Modifier.fillMaxSize()) {
        if (split != null) {
            Column(Modifier.width(split.left.dp).fillMaxHeight().verticalScroll(left).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = gap) { top(); scene() }
            Spacer(Modifier.width(split.gap.dp))
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(right).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = gap) {
                if (split == null) { top(); scene() }
                play()
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), content = footer)
        }
    }
}

@Composable
internal fun Journey(current: Int, phases: List<String> = listOf("調查", "決策", "回放")) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        phases.forEachIndexed { index, label ->
            Text((if (index < current) "✓" else (index+1).toString()) + "　" + label,
                Modifier.weight(1f).background(if (index == current) Mint else PanelRaised,
                    MaterialTheme.shapes.small).padding(7.dp), color = if (index == current) Panel else Muted,
                style = MaterialTheme.typography.labelLarge, fontWeight = if (index == current) FontWeight.Bold else null)
        }
    }
}
