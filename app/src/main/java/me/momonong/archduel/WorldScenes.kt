package me.momonong.archduel

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.FlowerMill
import me.momonong.archduel.engine.RuneVault
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// One small action animation per input. No clock runs while the player reads.
@Composable
internal fun WorldScene(region: WorldRegion, modifier: Modifier, trophy: Boolean = false,
                        action: Any = region, item: FlowerMill.Item? = null,
                        honey: Boolean = false, crates: Int = 0, storm: Boolean = false,
                        motion: WorldMotion? = null) {
    val lift = (action as? RuneVault)?.stage() == RuneVault.Stage.CLEAR
    val enabled = ValueAnimator.areAnimatorsEnabled()
    val animation = remember(motion, action) {
        Animatable(if (enabled && (motion != null || !lift)) 0f else 1f)
    }
    LaunchedEffect(animation) {
        if (animation.value < 1f) {
            if (lift) animation.animateTo(1f, tween(1300, easing = LinearEasing))
            else animation.animateTo(1f, tween(if (motion == null) 460 else 690, easing = LinearOutSlowInEasing))
        }
    }
    Canvas(modifier.clip(CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))) {
        val t = animation.value
        scale(size.width / 160f, size.height / 64f, Offset.Zero) {
            val scene = PixelStage(this, t, motion)
            when (region) {
                WorldRegion.CAMP -> scene.greenhouse(item, honey)
                WorldRegion.MARKET -> scene.harbor(crates, storm)
                WorldRegion.RUINS -> scene.cellar(trophy, action as? RuneVault)
            }
            if (trophy && (!lift || t >= .58f)) scene.reward()
            if (motion?.cue == Cue.MISS) scene.reject()
        }
    }
}

private val millBot = listOf(
    ".......gg.......", ".......oo.......", "....########....", "...#yyyyyyyg#...",
    "..#ywwwwwwwyg#..", ".#g##########g#.", ".#g#cc####cc#g#.", ".#g#cc####cc#g#.",
    ".#g##########g#.", "..#gyyyyyyyyg#..", "...##########...", "..#ygggwwgggy#..",
    ".#g#yygwwgyy#g#.", ".#d#gggggggg#d#.", "..############..", "....ss....ss...."
)
private val crystal = listOf("...gggg...","..gywwyg..",".gyywwyyg.","goyyyyyyog",
    ".rogyygor.","..roggor..","...roor...","....rr....")

private class PixelStage(private val canvas: DrawScope, private val t: Float, private val motion: WorldMotion?) {
    private fun phase(from: Float, to: Float): Float {
        val f = ((t-from)/(to-from)).coerceIn(0f, 1f)
        return f*f*(3-2*f)
    }
    private val shake = if (motion?.cue == Cue.MISS) (sin(t*PI*6) * (1-t) * 8).roundToInt() else 0
    fun reject() {
        if (t >= .98f) return
        val x = 140 + shake
        val y = 14 - jump
        sun(x,y,9,night)
        sun(x,y,7,0xB33343)
        for (i in -3..3) {
            tile(x+i-1,y+i,3,2,ivory)
            tile(x+i-1,y-i,3,2,ivory)
        }
    }

    private val jump = (sin(t * PI) * 5).roundToInt()
    private val slide = ((1 - t) * 24).roundToInt()
    private val night = 0x17273B
    private val ivory = 0xFFF0BD
    private val gold = 0xFFBD56
    private fun tile(x: Int, y: Int, width: Int, height: Int, rgb: Int) {
        canvas.drawRect(Color(rgb or 0xFF000000.toInt()), Offset(x.toFloat(), y.toFloat()),
            Size(width + .05f, height + .05f))
    }
    private fun sky(top: Long, bottom: Long) {
        canvas.drawRect(Brush.verticalGradient(listOf(Color(top), Color(bottom)), endY = 60f), size = Size(160f, 64f))
    }
    private fun sun(cx: Int, cy: Int, r: Int, c: Int) {
        for (i in -r..r) {
            val width = kotlin.math.sqrt((r * r - i * i).toFloat()).roundToInt()
            tile(cx - width, cy + i, width * 2 + 1, 1, c)
        }
    }
    private fun sparkle(x: Int, y: Int) {
        tile(x - 1, y, 3, 1, ivory)
        tile(x, y - 2, 1, 5, ivory)
    }
    fun reward() {
        for (i in 0..11) sparkle(9 + i * 13, 6 + i * 19 % 36 - jump)
        canvas.sprite(crystal, 133f, 9f - jump, 1.65f)
    }

    private fun plant(x: Int, y: Int, long: Boolean, pink: Boolean) {
        tile(x - 1, y + 1, 2, 11, 0x224C42)
        tile(x - 6, y + 6, 5, 2, 0x349866); tile(x - 4, y + 8, 4, 2, 0x24664D)
        tile(x + 1, y + 7, 5, 2, 0x24664D); tile(x + 3, y + 5, 5, 2, 0x84C953)
        val rim = if (pink) 0xA03B64 else 0xBB642A
        val fill = if (pink) 0xFF89A1 else 0xFFCB50
        val r = if (long) 10 else 6
        tile(x-r, y-2, 2*r, 5, rim); tile(x-3, y-r, 6, 2*r, rim)
        tile(x-r+1, y-2, 2*r-2, 4, fill); tile(x-2, y-r+1, 4, 2*r-2, fill)
        for (i in listOf(-1,1)) for (j in listOf(-1,1)) {
            val d = if (long) 5 else 3
            tile(x+i*d-2, y+j*d-2, 5, 5, rim)
            tile(x+i*d-2, y+j*d-2, 4, 4, fill)
        }
        tile(x-2,y-2,5,5,0x8C4136); tile(x-1,y-1,3,3,ivory)
    }
    fun greenhouse(item: FlowerMill.Item?, honey: Boolean) {
        sky(0xFF52B5C6, 0xFFFFEDAE)
        sun(119,15,10,ivory)
        for (i in 0..4) {
            val x = 36*i - slide/3
            val y = 9 + i*11%13
            tile(x,y,20,3,0xE6FBDB); tile(x+4,y-3,10,3,0xE6FBDB)
        }
        for (x in 0..159 step 2) {
            val hill = (5 * sin(x * .08) + 3 * sin(x * .19)).roundToInt()
            tile(x, 25 + hill, 2, 22, 0x70ACA0); tile(x, 33-hill, 2, 18, 0x437973)
        }
        for (x in 0..160 step 32) {
            tile(x,0,2,41,0x275862); tile(x+2,0,1,41,0x88C5AD)
            for (i in 0..14) tile(x + 3+i, 15-i, 2, 1, 0xCCE9CA)
        }
        tile(0,1,160,4,0x1D4750); tile(0,5,160,1,0xEEB953)
        tile(0,34,160,10,0x284A44); tile(0,43,160,21,0x19343A)
        for (x in 0..150 step 14) {
            tile(x,36,10,4,0x648842); tile(x+2,34,4,3,0x94B952)
        }
        tile(0,48,160,9,night); tile(0,49,160,2,0xFFE39A)
        for (x in -8..160 step 8) {
            tile(x-slide%8,52,6,4,0x527583); tile(x-slide%8+1,52,3,1,0xAFCEBD)
        }
        // Inspection arch, scanning arm and the parcel currently on the conveyor.
        for (x in listOf(53,103)) {
            tile(x,14,6,34,night); tile(x+2,15,3,31,0x659594)
            tile(x-1,36,8,12,0xD48836); tile(x,37,6,3,gold)
        }
        tile(51,11,60,7,night); tile(53,12,56,3,0x58A59A)
        tile(71,15,20,4,night); tile(74,16,14,2,0x81FFE0)
        // The previous stem moves to its basket before the next one enters.
        val outgoing = motion?.takeIf { it.cue == Cue.HIT }?.flower
        val sorting = outgoing != null
        if (outgoing != null && t < .85f) {
            val f = phase(0f, .85f)
            val petal = outgoing.length() == 1
            val tx = 81 + (f * (if (petal) 53 else -49)).roundToInt()
            plant(tx, 31 - (11 * sin(f*PI)).roundToInt(), petal, true)
            if (f > .83f) sparkle(tx, 17)
        }
        val x = when {
            motion?.cue == Cue.MISS -> 81 + shake
            sorting -> 81 - ((1-phase(.42f,1f))*38).roundToInt()
            else -> 81 - slide
        }
        if (honey) {
            val tall = item?.length() == 1
            val top = if (tall) 21 else 28
            tile(x-7,top+3,15,44-top,0xC6F2D4)
            tile(x-5,top,11,4,0xAB552D); tile(x-6,top,13,2,gold)
            val level = if (item?.weight() == 1) 13 else 6
            tile(x-6,46-level,13,level,0xD47622)
            tile(x-5,46-level,11,3,0xFFC74B); tile(x-4,top+5,2,6,0xFFFFD5)
        } else {
            if (!sorting || t > .42f) {
                plant(x,31,item?.length() != 0,true)
                tile(x-7,42,14,6,0x622F2F); tile(x-6,42,12,5,0xC1653B)
            }
        }
        if (!sorting || t > .42f) {
            tile(x-11,44,22,5,night)
            tile(x-10,45,20,3,if (item?.box() == 1) 0x72B8FF else gold)
        }
        canvas.sprite(millBot, 16f, 21f - jump, 1.7f)
        plant(135,31,false,false); plant(147,29,true,true)
        tile(124,41,36,7,0x8C4738); tile(124,41,36,2,0xE79355)
        for (i in 0..6) tile(5+i*24,60,12,1,0x36616A)
    }

    fun harbor(crates: Int, storm: Boolean) {
        if (storm) sky(0xFF303A68,0xFFBC8D9D) else sky(0xFF675894, 0xFFFFAD62)
        sun(112,21,12,if (storm) 0xEDC1A4 else 0xFFF2A0)
        for (i in 0..8) {
            val x = 22*i - slide/4
            val y = 6+i*11%21
            tile(x-4,y,21,2,if (storm) 0x525478 else 0xFFB289)
            tile(x,y-2,9,2,if (storm) 0x525478 else 0xFFB289)
        }
        for (i in 0..33) {
            val h = 5+i*17%14
            val x = if (i<16) i*4 else 123+(i-16)*4
            tile(x,39-h,5,h,0x584677)
            tile(x+1,41-h,1,2,gold)
            tile(x+2,45-h,1,1,ivory)
        }
        tile(0,37,160,27,0x285376)
        for (y in 0..12) {
            tile(98+7*y%19,y*2+37,4+y,1,0xFDB269)
            for (i in 0..5) tile(31*i+8*y%17-slide/6,38+y*2,4+i,1,0x5589A1)
        }
        // Lighthouse and jetty.
        tile(0,45,39,5,night)
        for (i in 0..4) tile(i*8,49,3,11,night)
        for (i in 0..4) tile(12+i,41-6*i,15-i*2,6,if (i%2 == 0) ivory else 0xC75946)
        tile(13,13,13,3,night); tile(15,7,9,6,night); tile(17,8,5,4,gold)
        tile(14,5,11,2,0xEE6951); tile(17,3,5,2,0xEE6951)
        // Hull moves in as the order is adjusted. Cargo count is the actual position.
        val sailing = motion?.cue == Cue.HIT || motion?.cue == Cue.WIN
        val x = if (sailing) 55 + (phase(.05f,1f)*32).roundToInt() else 55 - slide/2 + shake
        val y = 48 - jump/2
        tile(x+3,y-16,16,15,night); tile(x+5,y-14,12,12,ivory)
        tile(x+2,y-17,18,3,0xBD5543); tile(x+7,y-12,3,3,0x307388); tile(x+12,y-12,3,3,0x307388)
        tile(x+10,y-29,1,12,night); tile(x+11,y-29,10,5,0xFF7759); tile(x+20,y-28,3,3,gold)
        for (i in 0 until crates) {
            val loaded = if (motion?.cue == Cue.TAP) phase(i*.07f, .6f+i*.07f) else 1f
            val a = (30 + loaded * (x+22+i%3*10-30)).roundToInt()
            val b = y-9-i/3*9 - (sin(PI*loaded)*21).roundToInt()
            tile(a,b,10,9,night); tile(a+1,b+1,8,7,if(i%2==0) 0xD87439 else 0x33AA94)
            tile(a+2,b+1,2,7,ivory); tile(a+1,b+1,7,1,gold)
        }
        tile(x,y-1,60,4,night); tile(x+1,y-1,57,1,gold)
        for (j in 0..4) tile(x+2+j,y+3+j,55-2*j,1,0xA04842)
        tile(x-3,y+8,55,1,0xA7E2DA)
        for (i in 0..5) tile(x+7+i*8,y+2,2,2,ivory)
        if (storm) for (i in 1..45) {
            val px = i*23%160
            val py = (i*7+55-slide)%56
            tile(px,py,1,2,0xBDD0DB); tile(px-1,py+2,1,2,0xBDD0DB)
        }
    }

    fun cellar(open: Boolean, room: RuneVault?) {
        val dark = room?.stage() == RuneVault.Stage.DARK
        sky(0xFF111D38, 0xFF65438D)
        for (i in 0..54) tile(i*37%159,i*19%44,1,1,0xB7B2F8)
        for (side in listOf(0,118)) for (r in 0..6) for (j in 0..3) {
            tile(side+j*14-r%2*7,r*7,13,6,if ((r+j)%3 == 0) 0x303866 else 0x222B4E)
        }
        val gate = 97
        for (r in 0..5) tile(gate-12-r*2,5+r*2,24+r*4,2,0x8270AB)
        tile(gate-23,17,46,34,0x8378B3); tile(gate-18,17,36,34,night)
        tile(gate-14,13,28,38,if (open) 0xFFCD76 else 0x2B2048)
        if (room?.cargo() == true) {
            // Slide a second physical box in, latch the scale, then raise the loaded lift.
            val loading = if (open) phase(0f, .42f) else 0f
            val y = if (open) 50 - (phase(.55f,1f)*23).roundToInt() else 50
            for (x in listOf(gate-14, gate+13)) tile(x, 9, 2, y-8, gold)
            tile(gate-16,y-2,33,3,0x976037); tile(gate-16,y-3,33,2,gold)
            val latched = open && t >= .42f
            tile(gate-13,6,27,5,night)
            for (i in 0..5) {
                val color = when {
                    latched -> 0x52F4A8
                    motion?.cue == Cue.MISS -> 0xFF726A
                    i < 3 -> gold
                    else -> 0x515877
                }
                tile(gate-11+4*i,7,3,3,color)
            }
            if (latched && t < .65f) { sparkle(gate-18,8); sparkle(gate+18,8) }
            fun box(x: Int, top: Int, paint: Int) {
                tile(x,top,12,11,night); tile(x+1,top+1,10,10,paint)
                tile(x+5,top+1,2,10,ivory); tile(x+1,top+1,10,2,gold)
            }
            box(gate+1+shake, y-14, 0xB46030)
            if (open) box(gate-12-((1-loading)*30).roundToInt(),
                y-14-(sin(loading*PI)*9).roundToInt(), 0x2B968D)
        } else if (!open) {
            for (j in -3..3) tile(gate+4*j,14,1,37,0x745280)
            tile(gate-14,29,28,4,night); tile(gate-4,27,9,9,0xAD552F)
            tile(gate-3,27,7,7,gold); tile(gate,29,2,4,night)
        } else {
            tile(gate-9,16,18,34,ivory); sparkle(gate,22)
        }
        for (x in listOf(11,65,127,148)) {
            tile(x-2,0,5,52,0x444576); tile(x-3,8,7,2,0x7962A3)
            tile(x-1,28,3,8,0xA05F50)
            if (dark) continue
            tile(x-3,22,7,7,0xE57035); tile(x-1,19-jump/2,3,9,gold); tile(x,24,2,5,ivory)
        }
        tile(0,50,160,14,night)
        for (i in 0..11) {
            tile(i*14,50,13,2,0x9B87C0); tile(i*14,52,13,4,0x4F588A)
            tile(i*14-7,57,13,4,0x36456E)
        }
        canvas.sprite(keeper, 28f + (24 - slide)*.35f, 19f-jump, 2f)
        if (dark) canvas.drawRect(Color(0x80081730), size = Size(160f, 64f))
        else canvas.sprite(crystal, 51f, 30f-jump, 1.35f)
    }
}
