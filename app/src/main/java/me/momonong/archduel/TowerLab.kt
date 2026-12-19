package me.momonong.archduel

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.momonong.archduel.engine.Counterexample
import me.momonong.archduel.engine.TowerProblem
import me.momonong.archduel.engine.TowerPlan
import me.momonong.archduel.engine.TowerMachine
import me.momonong.archduel.engine.TowerLog
import kotlin.random.Random

@Composable
internal fun TowerLab(split: PaneSplit?, p: TowerProblem, log: TowerLog, book: CaseBook, back: () -> Unit,
                      move: (String) -> Unit, save: (TowerLog) -> Unit) {
    val input = remember(p, log.seed()) { p.roll(log.seed()) }
    val feedback = rememberFeedback()
    val plan = remember(p) { TowerPlan.forRoom(p) }
    var chosen by rememberSaveable(log.seed()) { mutableStateOf(listOf<Int>()) }
    var guess by rememberSaveable(log.seed()) { mutableStateOf("") }
    var wrong by rememberSaveable(log.seed()) { mutableStateOf(false) }
    var help by rememberSaveable(log.seed()) { mutableStateOf(false) }
    var tracing by rememberSaveable(log.seed()) { mutableStateOf(false) }
    var demo by rememberSaveable(log.seed()) { mutableStateOf(false) }
    var lab by rememberSaveable(log.seed()) { mutableStateOf(false) }
    var slot by rememberSaveable(log.seed()) { mutableIntStateOf(0) }
    val result = remember(p, log) {
        if (log.submitted()) TowerMachine.judge(p, input, log.left(), log.right()) else null
    }
    if (lab) {
        BackHandler { lab = false }
        CounterLab(split, p, book) { lab = false }
        return
    }
    if (demo) {
        BackHandler { demo = false }
        StrategyTrace(split, p, 0, 0, listOf(p.checks().first()), 0, null, true) { demo = false }
        return
    }
    if (tracing && result != null) {
        BackHandler { tracing = false }
        StrategyTrace(split, p, log.left(), log.right(), listOf(input) + p.checks(),
            if (result.ok()) 0 else result.passed(), if (result.ok()) null else result.expected(), false) { tracing = false }
        return
    }
    val stage = when {
        log.cleared() -> "通關"
        log.predicted() -> "策略"
        else -> "預測"
    }
    val left = log.left()
    val right = log.right()
    val active = if (slot == 0) left else right
    val need = if (p.boss()) 2 else if (p == TowerProblem.TOP) input.target() else 1
    val blocked = if (log.predicted()) left < 0 || right < 0 else guess.isBlank() || p.list() && chosen.size != need
    val press: () -> Unit = {
        if (!log.predicted()) {
            val update = if (p == TowerProblem.REMOVE) log.markRemoved(chosen) else log.answer(p, guess)
            wrong = !update.predicted()
            feedback(!wrong)
            save(update)
        } else {
            val update = log.submit(p)
            feedback(update.cleared())
            save(update)
        }
    }
    key(stage, log.seed(), log.submitted()) {
        QuestLayout(split, "${p.id}　${p.title}", back, "塔圖", scene = {
            if (!log.predicted() || log.cleared() || split != null) {
                QuestVista(if (p.floor() == 1) Vista.MINES else Vista.STACKS, log.cleared(),
                    Modifier.fillMaxWidth().height(if (split == null) 98.dp else 138.dp), p.boss(),
                    if (wrong || result?.ok() == false) log.misses() else 0)
            }
            Text(p.topic + if (log.seed() > 0) "　變化題 #${log.seed()}" else "",
                style = MaterialTheme.typography.titleSmall, color = Mint, fontWeight = FontWeight.Bold)
            if (!log.cleared()) Text(p.prompt)
            if (!log.predicted()) {
                Text(when (p) {
                    TowerProblem.REMOVE -> "點掉要移走的礦石，確認剩下幾顆。"
                    TowerProblem.TRADE -> "依序點買入和賣出日，或選擇不交易。"
                    TowerProblem.TOP -> "點 $need 個不同書號。再點可取消。"
                    TowerProblem.PAIRS, TowerProblem.HASH -> "點兩顆不同石頭。再點可取消。"
                    TowerProblem.PEAK -> "點選最高的山。"
                    TowerProblem.FIND, TowerProblem.BOOK -> "點選座位，找不到就選「沒有」。"
                    else -> "看完資料再選答案。"
                }, style = MaterialTheme.typography.labelLarge, color = Mint)
                ArrayStrip(p, input, selected = chosen, pick = if (p.bool()) null else { i ->
                    val a = input.values()
                    chosen = when {
                        i in chosen -> chosen - i
                        p == TowerProblem.REMOVE -> chosen + i
                        p == TowerProblem.TOP && chosen.any { a[it] == a[i] } -> chosen.filter { a[it] != a[i] }
                        chosen.size >= need && p != TowerProblem.TRADE -> listOf(i)
                        p == TowerProblem.TRADE && (chosen.size == 2 || i < (chosen.firstOrNull() ?: 0)) -> listOf(i)
                        else -> chosen + i
                    }
                    guess = when (p) {
                        TowerProblem.REMOVE -> (a.size - chosen.size).toString()
                        TowerProblem.TRADE -> if (chosen.size == 2) (a[chosen.last()] - a[chosen.first()]).toString() else ""
                        TowerProblem.TOP, TowerProblem.PEAK -> chosen.joinToString(",") { a[it].toString() }
                        else -> chosen.joinToString(",")
                    }
                    wrong = false
                    feedback(false)
                })
            } else if (!log.cleared() && result == null) {
                Text("✓ 預測正確　現在教守衛處理任何輸入。", color = Mint)
                Text(input.summary(p), style = MaterialTheme.typography.bodyMedium)
            }
            if (!log.cleared() && result == null) {
                if (help) Lesson("守衛的示範", p.example + if (log.predicted()) "\n" + p.insight else "")
                if (help || !log.predicted() && log.seed() == 0) {
                    OutlinedButton({ save(log.hint()); demo = true }, Modifier.fillMaxWidth()) {
                        Text("看守衛示範一次")
                    }
                }
            }
        }, play = {
            when {
                !log.predicted() -> {
                    if (p.bool()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (v in listOf("True", "False")) {
                                FilterChip(guess == v, { guess = v; wrong = false }, { Text(p.verdictText(v)) },
                                    Modifier.weight(1f).heightIn(min = 48.dp))
                            }
                        }
                    } else {
                        val answer = when {
                            p == TowerProblem.REMOVE -> "移除 ${chosen.size} 顆，留下 ${input.values().size - chosen.size} 顆"
                            p == TowerProblem.TRADE && chosen.size == 1 -> "已選第 ${chosen.first() + 1} 天，點後面的賣出日"
                            p == TowerProblem.TRADE && chosen.size == 2 -> "第 ${chosen[0]+1} 天買 → 第 ${chosen[1]+1} 天賣　價差 $guess"
                            p == TowerProblem.TRADE && guess == "0" -> "不交易，價差 0"
                            guess.isBlank() -> "尚未選擇"
                            p.boss() -> "座位 $guess　合計 ${chosen.sumOf { input.values()[it] }}"
                            else -> "我的答案　$guess"
                        }
                        Text(answer, fontWeight = FontWeight.Bold, color = if (wrong) Coral else Mint)
                        Row {
                            if (p == TowerProblem.TRADE || p == TowerProblem.FIND || p == TowerProblem.BOOK)
                                OutlinedButton({ chosen = emptyList(); guess = if (p == TowerProblem.TRADE) "0" else "-1"; wrong = false }) {
                                    Text(if (p == TowerProblem.TRADE) "不交易" else "沒有・交 −1")
                                }
                            if (chosen.isNotEmpty() || guess.isNotEmpty())
                                TextButton({ chosen = emptyList(); guess = ""; wrong = false }) { Text("重選") }
                        }
                    }
                    if (wrong) Lesson("再檢查一次・${p.skill}", if (p == TowerProblem.REMOVE) "只移走數字等於目標的格子，一顆也不能漏。" else p.example)
                    if (!help && !wrong && log.seed() == 0) {
                        Text("先解眼前這題，再設計能適用於其他情況的策略。", color = Muted)
                    }
                }
                log.cleared() && result != null -> {
                    Lesson("最佳 " + "★".repeat(log.stars()) + "　${result.total()} 組通過", p.insight + "\n" + p.cost)
                    Lesson("用在哪裡", TowerPlan.application(p))
                    OutlinedButton({ lab = true }, Modifier.fillMaxWidth()) {
                        Text(if (book["tower.break.${p.id}"].isEmpty()) "進階挑戰・自己造反例" else "已找到反例・挑戰更短輸入")
                    }
                    if (p.boss()) BudgetGate(p, log, save)
                    Interview(p)
                    OutlinedButton({ save(log.reroll()); guess = ""; help = false; wrong = false; slot = 0 },
                        Modifier.fillMaxWidth()) { Text("換題重練・挑戰無提示") }
                }
                else -> {
                    if (result != null) {
                        Surface(color = Color(0xFFFFE1D5), shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                                Text(if (result.passed() == 0) "範例失敗" else "隱藏測資 ${result.passed()} 失敗",
                                    color = Coral, fontWeight = FontWeight.Bold)
                                Text(result.input().summary(p))
                                Text("預期 ${p.verdictText(result.expected())}\n實得 ${p.verdictText(result.run().display())}", color = Paper)
                                Text("回查・${p.skill}\n${p.insight}", color = Amber)
                            }
                        }
                    }
                    if (result == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(2) { i ->
                                val value = if (i == 0) left else right
                                FilterChip(slot == i, { slot = i }, { Text("第 ${i + 1} 步" + if (value >= 0) "　✓" else "　待選") },
                                    Modifier.weight(1f).heightIn(min = 48.dp))
                            }
                        }
                        val choice = plan.choice(slot)
                        Text(choice.question, fontWeight = FontWeight.Bold)
                        val order = remember(p, log.seed(), slot) { (0..2).shuffled(Random(p.ordinal * 101 + log.seed() * 19 + slot)) }
                        order.forEach { idx ->
                            CaseChoice(choice.at(idx), idx == active) {
                                save(log.choose(slot, idx))
                                feedback(false)
                                if (slot == 0 && right < 0) slot = 1
                                else if (slot == 1 && left < 0) slot = 0
                            }
                        }
                    }
                    RulePath(p, left, right)
                }
            }
        }, footer = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (result != null) {
                    OutlinedButton({ tracing = true }, Modifier.weight(1f).heightIn(min = 50.dp)) {
                        Text(if (log.cleared()) "逐步執行" else "追蹤錯例")
                    }
                } else TextButton({
                    help = !help
                    if (help) save(log.hint())
                }) { Text(if (help) "收起提示" else "看提示") }
                if (log.cleared()) {
                    val next = p.next()
                    Button({ if (next != null) move(next.id) else back() }, Modifier.weight(1f).heightIn(min = 50.dp)) {
                        Text(if (next != null) "前往 ${next.id}" else "回塔圖")
                    }
                } else if (result != null) {
                    Button({
                        slot = TowerPlan.retrySlot(p, log)
                        save(log.choose(slot, if (slot == 0) left else right))
                    }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text("修改策略") }
                } else Button(press, Modifier.weight(1f).heightIn(min = 50.dp), enabled = !blocked) {
                    Text(when {
                        blocked && log.predicted() -> if (left < 0) "先選第 1 步" else "再選第 2 步"
                        log.predicted() -> "讓守衛驗證策略"
                        blocked && p.list() -> "還要選 ${need - chosen.size} 格"
                        blocked -> if (p == TowerProblem.REMOVE) "先點要移走的礦石" else "先選答案"
                        else -> "確認我的答案"
                    })
                }
            }
        })
    }
}

@Composable
private fun ArrayStrip(p: TowerProblem, input: TowerProblem.Input, i: Int = -1, j: Int = -1,
                       selected: List<Int> = emptyList(), pick: ((Int) -> Unit)? = null) {
    if (p == TowerProblem.ANAGRAM) {
        Text(input.summary(p), fontWeight = FontWeight.Bold)
        return
    }
    val a = input.values()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        a.forEachIndexed { index, value ->
            val bg by animateColorAsState(when { index == i -> Mint; index == j -> Amber; index in selected -> if (p == TowerProblem.REMOVE) Coral else Mint; else -> Panel }, label = "讀寫指標")
            val fg = if (index == i || index == j || index in selected) Panel else Paper
            Surface(onClick = { pick?.invoke(index) }, enabled = pick != null, modifier = Modifier.weight(1f)
                .semantics { contentDescription = "索引 $index，值 $value" },
                color = bg, border = BorderStroke(1.dp, Line), shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(when (index) {
                        i -> if (i != j) "讀" else "同格"
                        j -> if (p == TowerProblem.REMOVE) "寫" else "配"
                        else -> if (p == TowerProblem.TRADE) "第${index+1}天" else "#$index"
                    }, color = fg, style = MaterialTheme.typography.labelSmall)
                    Text("$value", color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
    if (a.isEmpty()) Text("空陣列 []")
    if (p.params.contains("target") || p == TowerProblem.TOP) {
        Text((if (p == TowerProblem.TOP) "要選的書號數" else "目標") + " = ${input.target()}",
            fontWeight = FontWeight.Bold, color = Amber)
    }
    if (pick != null && (p == TowerProblem.FIND || p == TowerProblem.BOOK || p.boss()))
        Text("上排 # 是索引，下排是值。", color = Muted, style = MaterialTheme.typography.bodySmall)
}

private fun TowerProblem.verdictText(text: String): String {
    val duplicate = this == TowerProblem.DUPLICATE
    return text.replace("True", if (duplicate) "有重複" else "可以重排")
        .replace("False", if (duplicate) "沒有重複" else "無法重排")
}

private fun TowerProblem.Input.summary(p: TowerProblem): String = when {
    p == TowerProblem.ANAGRAM -> "第一段　${word()}　第二段　${other()}"
    p == TowerProblem.TOP -> "${values().contentToString()}　選 ${target()} 本"
    p.params.contains("target") -> "${values().contentToString()}　目標 ${target()}"
    else -> values().contentToString()
}

@Composable
private fun RulePath(p: TowerProblem, left: Int, right: Int) {
    val plan = remember(p) { TowerPlan.forRoom(p) }
    Surface(Modifier.fillMaxWidth(), color = TowerNight, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (slot in 0..1) {
                val index = if (slot == 0) left else right
                Text("${slot + 1}　" + if (index < 0) "等待你的指令" else plan.choice(slot).at(index),
                    color = if (index < 0) Torch else Panel, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StrategyTrace(split: PaneSplit?, p: TowerProblem, left: Int, right: Int, cases: List<TowerProblem.Input>,
                        initial: Int, expected: String?, demo: Boolean, close: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(initial) }
    val input = cases[selected]
    val frames = remember(selected) { TowerMachine.run(p, input, left, right).frames() }
    var pos by rememberSaveable(selected) { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(playing, pos) {
        if (playing) {
            if (pos < frames.lastIndex) { delay(850); pos++ } else playing = false
        }
    }
    val current = frames[pos]
    QuestLayout(split, "策略回放", close, "返回", scene = {
        Text(if (demo) "守衛示範・${p.topic}" else if (selected == 0) "範例" else "測資 $selected", color = Mint, fontWeight = FontWeight.Bold)
        ArrayStrip(p, input, current.i(), current.j())
        RulePath(p, left, right)
    }, play = {
        Text("第 ${pos + 1} / ${frames.size} 步　·　已檢查 ${current.work()} 次",
            color = Mint, style = MaterialTheme.typography.labelLarge)
        Lesson(p.verdictText(current.state()), current.note())
        if (pos == frames.lastIndex && expected != null) Text("預期 ${p.verdictText(expected)}", color = Coral)
        if (demo) {
            Lesson("換一筆也適用的原因", p.insight)
            TextButton(close) { Text("換我試一次") }
        }
        if (cases.size > 1 && expected == null) {
            Text("換一筆輸入重播", color = Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cases.indices.forEach { n ->
                    FilterChip(selected == n, { playing = false; selected = n },
                        { Text(if (n == 0) "範例" else "#$n") })
                }
            }
        }
        Text("按下一步觀察每次決策。上方只計掃描、配對或分桶的次數。", style = MaterialTheme.typography.bodySmall)
    }, footer = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ playing = false; pos-- }, Modifier.weight(1f), enabled = pos > 0,
                contentPadding = PaddingValues(8.dp)) { Text("上一步") }
            Button({ if (pos == frames.lastIndex) pos = 0; playing = !playing }, Modifier.weight(1f),
                contentPadding = PaddingValues(8.dp)) { Text(if (playing) "暫停" else if (pos == frames.lastIndex) "重播" else "自動") }
            OutlinedButton({ playing = false; pos++ }, Modifier.weight(1f), enabled = pos < frames.lastIndex,
                contentPadding = PaddingValues(8.dp)) { Text("下一步") }
        }
    })
}

@Composable
private fun BudgetGate(p: TowerProblem, log: TowerLog, save: (TowerLog) -> Unit) {
    val first = p == TowerProblem.PAIRS
    var attempt by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val feedback = rememberFeedback()
    Text(if (log.bonus()) "◆ 秘印已取得" else "隱藏挑戰・石像的契約", color = Amber, fontWeight = FontWeight.Bold)
    Text(if (first) "一萬顆石頭，最多十萬次配對檢查或補數查詢。可多用一萬格字典。"
        else "只有 100 顆，最多 5,000 次檢查，無法配置字典。哪種方法能守約？")
    Text("用最壞檢查次數比較。字典每輪先查缺少的能量，再記錄座位。", color = Muted,
        style = MaterialTheme.typography.bodySmall)
    if (!log.bonus()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (hash in listOf(false, true)) OutlinedButton({
            val next = log.seal(p, hash)
            attempt = hash
            feedback(next.bonus())
            save(next)
        }, Modifier.weight(1f)) { Text(if (hash) "查字典" else "逐對比") }
    }
    if (attempt != null || log.bonus()) {
        val hash = if (log.bonus()) first else attempt == true
        val m = if (first) TowerLog.measure(hash, 10000, 100000, 10000) else TowerLog.measure(hash, 100, 5000, 0)
        Lesson(if (m.success()) "守約成功" else "超出限制", "最多 ${m.checks()} 次，額外字典最多 ${m.slots()} 格。\n" +
            if (first) "逐對最壞要 49,995,000 次。查字典最多 10,000 次，每次查詢平均 O(1)。" else
                "逐對最多 4,950 次，仍在預算內。字典最多要存 99 個不同的舊值。")
    }
}

@Composable
private fun Interview(p: TowerProblem) {
    var seconds by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(seconds) { if (seconds > 0) { delay(1000); seconds-- } }
    when {
        seconds < 0 -> OutlinedButton({ seconds = 45 }, Modifier.fillMaxWidth()) { Text("英文面試・45 秒練習") }
        else -> {
            Text(p.interview, fontWeight = FontWeight.Bold)
            if (seconds > 0) {
                Text("剩下 $seconds 秒。說明做法和代價，自己對照。")
                TextButton({ seconds = 0 }) { Text("說完了，看示範") }
            } else Lesson("參考回答", p.response)
        }
    }
}

@Composable
private fun CounterLab(split: PaneSplit?, p: TowerProblem, book: CaseBook, back: () -> Unit) {
    val puzzle = remember(p) { Counterexample.of(p) }
    val bestKey = "tower.break.${p.id}"
    val best = book[bestKey]
    var draft by rememberSaveable { mutableStateOf("") }
    var checked by rememberSaveable { mutableStateOf(false) }
    var trace by rememberSaveable { mutableStateOf(false) }
    var hint by rememberSaveable { mutableStateOf(false) }
    val result = remember(p, draft, checked) { if (checked) puzzle.test(draft) else null }
    val feedback = rememberFeedback()
    if (trace && result?.valid() == true) {
        BackHandler { trace = false }
        StrategyTrace(split, p, puzzle.left(), puzzle.right(), listOf(result.input()), 0,
            result.expected(), false) { trace = false }
        return
    }
    fun edit(value: String) {
        draft = value
        checked = false
        feedback(false)
    }
    QuestLayout(split, "反例挑戰・${p.id}", back, "結算", scene = {
        Text("守衛選錯了一條規則。找一組能證明他錯了的資料。", fontWeight = FontWeight.Bold)
        Text(puzzle.constraint(), color = Mint)
        RulePath(p, puzzle.left(), puzzle.right())
        if (best.isNotBlank()) Text("最短紀錄　${best.length} 格", color = Amber)
    }, play = {
        Text("你的輸入　" + puzzle.display(draft), style = MaterialTheme.typography.titleLarge)
        Text("點選填入，可重複，最多 6 格。", color = Muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            puzzle.tiles().forEachIndexed { i, value ->
                OutlinedButton({ edit(draft + i) }, Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp),
                    enabled = draft.length < 6, contentPadding = PaddingValues(8.dp)) { Text(value) }
            }
        }
        Row {
            TextButton({ edit(draft.dropLast(1)) }, enabled = draft.isNotEmpty()) { Text("退一格") }
            TextButton({ edit("") }, enabled = draft.isNotEmpty()) { Text("重填") }
            TextButton({ hint = !hint }) { Text(if (hint) "收起提示" else "給我線索") }
        }
        if (hint) Lesson("換個角度", puzzle.clue())
        if (result != null) {
            if (result.valid()) Lesson(result.tip(), "正確答案　${p.verdictText(result.expected())}\n守衛交出　${p.verdictText(result.result().display())}")
            else Text(result.tip(), color = Coral)
        }
    }, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (result?.valid() == true) {
                OutlinedButton({ trace = true }, Modifier.weight(1f)) { Text("逐步追蹤") }
            }
            Button({
                if (checked && result?.broke() == true) back()
                else {
                    val attempt = puzzle.test(draft)
                    if (attempt.broke() && (best.isEmpty() || draft.length < best.length)) book.put(bestKey, draft)
                    checked = true
                    feedback(attempt.broke())
                }
            }, Modifier.weight(1f).heightIn(min = 50.dp), enabled = draft.isNotEmpty()) {
                Text(if (result?.broke() == true) "完成挑戰" else "測試輸入")
            }
        }
    })
}
