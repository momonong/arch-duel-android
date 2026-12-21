package me.momonong.archduel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.RuneVault
import me.momonong.archduel.engine.RuneVault.Stage

private val violet = WorldRegion.RUINS.tint

@Composable
internal fun RuneWorld(split: PaneSplit?, book: CaseBook, open: (ChapterScreen) -> Unit) {
    val world = ChapterScreen.VAULT
    val saved = book.worldSave(world)
    val run = remember(saved) { RuneVault.restore(saved) }
    val stage = run.stage()
    val clear = stage == Stage.CLEAR
    val asking = stage == Stage.SLATE || stage == Stage.CARGO
    val openGate = stage == Stage.RACE || stage == Stage.OPEN || clear
    val feedback = worldFeedback(book)
    fun change(next: RuneVault) {
        feedback(when {
            next.lastMiss() > 0 || next.stage() == Stage.DARK || next.stage() == Stage.PAIR && next.second() >= 0 -> Cue.MISS
            next.stage() == Stage.CLEAR || next.stage() == Stage.OPEN -> Cue.WIN
            stage == Stage.PAIR && next.stage() == Stage.PAIR -> Cue.TAP
            else -> Cue.HIT
        })
        book.saveWorld(world, next.encode(), next.stage() == Stage.CLEAR, next.independent())
    }
    val room = when (stage) {
        Stage.PAIR, Stage.RACE -> "石門"
        Stage.CARGO, Stage.PICKUP, Stage.CLEAR -> when {
            !run.challenge() -> "貨梯練習"
            run.assisted() -> "貨梯提示練習"
            run.mistakes() > 0 -> "貨梯補練"
            else -> "獨立挑戰"
        }
        else -> "百石廳"
    }
    key(stage) {
        QuestLayout(split, "雙石地城  ·  $room", { open(ChapterScreen.LOBBY) }, "大廳", scene = {
            WorldScene(WorldRegion.RUINS, Modifier.fillMaxWidth().height(if (asking) 104.dp else 137.dp),
                trophy = openGate, action = run, motion = feedback.motion)
            when (stage) {
                Stage.PAIR -> Text("點兩顆石頭，能量剛好湊到 ${run.target()} 就能開門。",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Stage.RACE -> Dispatch("石門開了　${run.equation()}", "下一間有 100 顆石頭。守衛每試一對就燒掉 1 格火，只能試 150 對。", violet)
                Stage.DARK, Stage.READY, Stage.OPEN -> Chamber(run)
                Stage.SLATE -> {
                    Text("教守衛查石板　${run.cursor() + 1} / ${RuneVault.PRACTICE}", color = violet, fontWeight = FontWeight.Bold)
                    Text("目標 ${run.target()}　手上 ${run.current()}　還缺幾點？",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                }
                Stage.CARGO, Stage.PICKUP -> {
                    Text("貨梯只能載剛好 ${run.target()} 公斤的兩箱貨。", color = violet, fontWeight = FontWeight.Bold)
                    Text("第 ${run.cursor()+1} 箱　${run.current()} 公斤", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black)
                }
                Stage.CLEAR -> Dispatch("★ 地城引路人　${run.equation()} 公斤",
                    "先查石板，才記手上的箱子。這次你找到了第 ${run.first()+1} 和第 ${run.second()+1} 箱，同一箱不會被算兩次。", violet)
            }
        }, play = {
            when (stage) {
                Stage.PAIR -> PairBoard(run) { change(run.pick(it)) }
                Stage.RACE -> {
                    Text("守衛的老方法", color = violet, fontWeight = FontWeight.Bold)
                    Text("先拿第 1 顆跟後面每顆試一次，再拿第 2 顆跟剩下的試。試試火把能撐多久。")
                    Text("火把　150 / 150", color = Amber)
                    LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth().height(9.dp), color = Amber)
                }
                Stage.DARK -> Dispatch("火熄了，才輪到第 2 顆找搭檔",
                    "第 1 顆就試了 99 次，第 2 顆只來得及試 51 次。守衛撿到一塊石板，能記住看過的數字和位置。這次查一格只花 1 格火。", Coral)
                Stage.SLATE, Stage.CARGO -> Tablet(run) { change(run.ask(it)) }
                Stage.PICKUP -> CargoLift(run) { change(run.load(it)) }
                Stage.READY -> Dispatch("守衛記住你的走法",
                    "先查還差多少，再記下當前位置。就算兩顆能量相同，也得遇到第二顆才能配對。讓守衛跑完剩下的石頭。", violet)
                Stage.OPEN -> Dispatch("百石門開了　${run.equation()}",
                    "第 ${run.first()+1} 和第 ${run.second()+1} 顆一起開了門。用數字直接找位置，這塊石板就像雜湊表（Hash Map）。現在換你操作貨梯。", violet)
                Stage.CLEAR -> {
                    Text(when {
                        run.independent() -> "✓ 獨立通過　每次都查對，也搬對了箱子"
                        run.assisted() -> "✓ 提示練習完成。換一組貨物，試著自己查表和搬運。"
                        !run.challenge() -> "練習完成。挑戰新貨梯，查表和搬運一次全對就能獨立通過。"
                        else -> "這次修正了 ${run.mistakes()} 次。可以直接換一組貨物再挑戰。"
                    }, color = violet, fontWeight = FontWeight.Bold)
                    Text("這就是 Two Sum。逐對比較，100 筆最多試 4,950 對。用表格記位置，每筆查一次，平均時間 O(n)，額外空間 O(n)。")
                    if (run.independent()) Text("下一站推薦試煉塔 2F，用查表的思路解新題。")
                    TextButton({ change(run.replay()) }) { Text("換一組石頭再闖・從石門開始") }
                    TextButton({ open(ChapterScreen.TOWER) }) { Text("前往演算法試煉塔") }
                }
            }
        }, footer = {
            NextMove(run.guide(), violet, run.challenge() && !run.assisted() && run.mistakes() == 0) {
                book.saveWorld(world, run.help().encode(), false)
            }
            when (stage) {
                Stage.PAIR -> {
                    Text("兩顆要來自不同位置。點同一顆可取消。", color = Muted,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(6.dp))
                    if (book.won(world)) TextButton({ change(run.newLift()) }) { Text("直接挑戰新貨梯") }
                }
                Stage.PICKUP -> Text("點一個箱號，把搭檔搬上貨梯。", color = Muted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(6.dp))
                Stage.SLATE, Stage.CARGO -> Text(if (run.challenge())
                    (if (run.mistakes() > 0 || run.assisted()) "繼續練完這趟，再換新題挑戰。" else "每步都查對，再搬對箱號，就能獨立通過。")
                    else "每格上方是要查的數字，下方是之前出現的位置。", color = Muted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(6.dp))
                else -> WorldButton(when (stage) {
                    Stage.RACE -> "點火・讓守衛逐對試"
                    Stage.DARK -> "撿起記憶石板"
                    Stage.READY -> "交給守衛・繼續查表"
                    Stage.OPEN -> if (run.advance().challenge()) "前往貨梯・獨立挑戰" else "前往貨梯・練習搬貨"
                    else -> "新貨梯・獨立挑戰"
                }, violet) { change(if (clear) run.newLift() else run.advance()) }
            }
        })
    }
}

private fun RuneVault.equation(): String {
    val items = values()
    return "${items[first()]} ＋ ${items[second()]} ＝ ${sum()}"
}

@Composable
private fun CargoLift(run: RuneVault, load: (Int) -> Unit) {
    val hand = run.cursor() + 1
    val miss = run.lastMiss()
    val weights = run.values()
    val reason = when (miss) {
        0 -> if (run.challenge() && !run.assisted()) "第 $hand 箱已在貨梯上。請選另一箱。"
            else "第 $hand 箱已在貨梯上。石板有你要的重量，照著上面的箱號搬另一箱。"
        hand -> "第 $hand 箱已經在貨梯上。同一箱不能搬兩次，找另一個位置。"
        else -> "第 $miss 箱重 ${weights[miss-1]} 公斤，加上手上的 ${run.current()} 公斤，合計 ${weights[miss-1]+run.current()} 公斤，目標 ${run.target()} 公斤。再找一次。"
    }
    Dispatch("找到重量了，搭檔在第幾箱？", reason, if (miss > 0) Coral else violet)
    Text("石板紀錄　重量 → 箱號", color = violet, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth().background(TowerNight, MaterialTheme.shapes.small).padding(10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly) {
        for (value in 1..9) {
            val prior = run.noted(value)
            if (prior >= 0) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$value kg", color = Panel)
                Text("#${prior+1}", color = Torch, fontWeight = FontWeight.Bold)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (n in 1..hand) {
            KeyPad("#$n", Modifier.weight(1f).semantics { contentDescription = "搬第 $n 箱" },
                n == hand || n == miss, if (n == miss) Coral else violet, if (n == hand) "梯內" else "搬入") { load(n - 1) }
        }
    }
}

@Composable
private fun PairBoard(run: RuneVault, pick: (Int) -> Unit) {
    val stones = run.values()
    Row(Modifier.fillMaxWidth().background(TowerNight, MaterialTheme.shapes.medium).padding(16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        val symbols = listOf(stones.getOrNull(run.first())?.toString() ?: "？", "＋",
            stones.getOrNull(run.second())?.toString() ?: "？", if (run.second() >= 0) "≠" else "＝", run.target().toString())
        symbols.forEachIndexed { index, symbol ->
            Text(symbol, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
                color = when {
                    index == 4 -> Torch
                    run.second() >= 0 && index == 3 -> Color(0xFFFF9488)
                    else -> Panel
                })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        stones.forEachIndexed { i, v ->
            val active = i == run.first() || i == run.second()
            KeyPad("◆ $v", Modifier.weight(1f).semantics { contentDescription = "能量石 ${i+1}" },
                active, violet, "#${i+1}") { pick(i) }
        }
    }
    when {
        run.second() >= 0 -> Dispatch(run.equation(), "石門要 ${run.target()} 點。再點一顆，重新配一對。", Coral)
        run.first() >= 0 -> Dispatch("手上有 ${run.values()[run.first()]} 點", "再點一顆，把缺的能量補上。", violet)
        else -> Dispatch("小銅的火把還亮著", "找找看，有哪兩個數字加起來是 ${run.target()}？", violet)
    }
}

@Composable
private fun Tablet(run: RuneVault, ask: (Int) -> Unit) {
    val unit = if (run.cargo()) "公斤" else "點"
    val lookup = run.lastMiss()
    val text = when {
        lookup > 0 -> "${run.current()} ＋ $lookup ＝ ${run.current()+lookup}，要湊到 ${run.target()}。石板還沒寫入，再查一次。"
        run.challenge() -> "查石板。你要找的另一箱有多重？"
        run.cursor() == 0 -> if (run.cargo()) "查一個能一起上貨梯的重量。" else "先查需要的能量。沒找到，小銅就記下手上的石頭，拿下一顆。"
        else -> {
            val previous = run.values()[run.cursor()-1]
            "已記下 $previous $unit 在 #${run.cursor()}。這次要查哪一格？"
        }
    }
    Text(text, color = if (lookup > 0) Coral else Paper, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Column(Modifier.background(TowerNight, MaterialTheme.shapes.medium).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 1..3) {
                    val value = row * 3 + col
                    val index = run.noted(value)
                    KeyPad(value.toString(), Modifier.weight(1f).semantics { contentDescription = "石板 $value" },
                        index >= 0 || value == lookup, if (value == lookup) Coral else violet, if (index < 0) "—" else "#${index + 1}") { ask(value) }
                }
            }
        }
    }
}

@Composable
private fun Chamber(run: RuneVault) {
    val open = run.stage() == Stage.OPEN
    val dark = run.stage() == Stage.DARK
    val burned = run.burned()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(run) {
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) progress.animateTo(1f, tween(1050))
        else progress.snapTo(1f)
    }
    Text(if (dark) "逐對檢查　火把耗盡" else "單趟掃描　已查 $burned 顆", fontWeight = FontWeight.Bold)
    Canvas(Modifier.fillMaxWidth().height(87.dp).background(TowerNight, MaterialTheme.shapes.medium)) {
        val dx = size.width / 21
        val dy = size.height / 6
        val n = (progress.value * burned).toInt()
        repeat(RuneVault.STONES) { i ->
            val tone = when {
                open && i < n && (i == run.first() || i == run.second()) -> Torch
                dark && n > 0 && (i == 0 || i == 1 && n > 99) -> Color(0xFFFA8172)
                dark && i in 1..n.coerceAtMost(99) -> Color(0xFFAE9DD7)
                !dark && i < n -> Color(0xFF6FD5BC)
                else -> Color(0xFF455374)
            }
            drawRect(tone, Offset((i % 20 + .65f) * dx, (i / 20 + .65f) * dy), Size(dx * .72f, dy * .72f))
        }
    }
    LinearProgressIndicator(progress = { 1f - progress.value * burned / RuneVault.LIMIT },
        modifier = Modifier.fillMaxWidth().height(9.dp), color = Amber)
    Text("火把剩 ${RuneVault.LIMIT - burned} / ${RuneVault.LIMIT}　·　花了 $burned 格", color = if (dark) Coral else violet)
}
