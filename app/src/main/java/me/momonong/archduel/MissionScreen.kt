package me.momonong.archduel

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.HarborReplay
import me.momonong.archduel.engine.Mission
import me.momonong.archduel.engine.MoeCase
import me.momonong.archduel.engine.VisionReplay

@Composable
internal fun MissionScreen(split: PaneSplit?, book: CaseBook, m: Mission, open: (ChapterScreen) -> Unit) {
    val id = m.id
    val citation = m.evidence.indices.indexOfFirst { m.sourceId(it) == book["$id.citation"] }
    val prediction = book["$id.think"].toIntOrNull()?.takeIf { it in m.hypotheses.indices } ?: -1
    val action = book["$id.choice"].toIntOrNull()?.takeIf { it in m.actions.indices } ?: -1
    val ready = citation >= 0 && prediction >= 0
    val page = when {
        !ready -> 0
        book["$id.step"] == "report" && action >= 0 -> 2
        book["$id.step"] == "plan" -> 1
        else -> 0
    }
    val thinking = page == 0 && citation >= 0 && book["$id.step"] == "think"
    fun previousPage() = book.put("$id.step", if (page == 1) "think" else "inspect")
    val pass = page == 2 && m.passed(citation, prediction, action)
    val feedback = rememberFeedback()
    val leave = { open(ChapterScreen.LOBBY) }
    BackHandler(enabled = page == 1 || thinking, onBack = ::previousPage)
    val market = m.market()
    val previous = book["$id.previous"].toIntOrNull()?.takeIf { it in m.actions.indices }
    val next = when (m) {
        Mission.DETECTION -> ChapterScreen.MOE
        Mission.NEWS -> ChapterScreen.FRICTION
        Mission.DRAWDOWN -> ChapterScreen.LOBBY
        else -> requireNotNull(ChapterScreen.fromId(Mission.entries[m.ordinal + 1].id))
    }
    fun pick(key: String, value: String) {
        book.put("$id.$key", value)
        feedback(false)
    }
    fun retry() {
        val step = when {
            pass || !m.sourceOk(citation) -> "inspect"
            !m.diagnosisOk(prediction) -> "think"
            else -> "plan"
        }
        book.putAll("$id.previous" to action.toString(), "$id.step" to step)
    }
    key(m, page, thinking) {
        QuestLayout(split, "${m.code}　${m.title}", leave, if (market) "投資" else "AI", scene = {
            if (page != 1 && !thinking || split != null) QuestVista(if (market) Vista.PORT else Vista.LENS,
                pass, Modifier.fillMaxWidth().height(if (split == null) 95.dp else 136.dp), pulse = if (page == 2) 1 else 0)
            Journey(page)
            when (page) {
                0 -> {
                    Text(m.objective, fontWeight = FontWeight.Bold)
                    Lesson(if (market) "虛構行情・${m.topic}" else "檢測手冊・${m.topic}", m.briefing)
                    if (thinking) Lesson("你選的證據", m.evidence[citation])
                    if (market && thinking) LoadoutCheck(m, book)
                }
                1 -> {
                    Text(m.objective, fontWeight = FontWeight.Bold)
                    if (!market) ProbeBoard(m, action.coerceAtLeast(0))
                    else {
                        Text(HarborReplay.terms(m), color = Muted, style = MaterialTheme.typography.bodyMedium)
                        Text("合成回放，鎖單後才揭露後市。", color = Amber)
                    }
                    if (split != null) Lesson("已選紀錄", m.evidence[citation])
                }
                else -> {
                    Text(if (pass) "取得徽章・${m.reward}" else "尚未過關・保留本次紀錄",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontWeight = FontWeight.Bold,
                        color = if (pass) Mint else Coral, style = MaterialTheme.typography.titleLarge)
                    Text(m.actions[action], fontWeight = FontWeight.Bold)
                    if (market) {
                        val outcome = HarborReplay.play(m, action)
                        Text(when {
                            outcome.compliant() && outcome.net() < 0 -> "這筆雖然虧損，仍照事前規則執行。"
                            !outcome.compliant() && outcome.net() > 0 -> "賺錢了，但違反事先訂好的規則。"
                            else -> "先檢查決策過程，再看淨額與回撤。"
                        }, color = if (outcome.compliant()) Mint else Coral)
                        LedgerCard(outcome)
                    }
                    else {
                        val result = VisionReplay.play(m, action)
                        Lesson(result.metric(), result.report())
                        Text(result.advice(), color = if (result.pass()) Mint else Coral)
                        ProbeBoard(m, action)
                    }
                }
            }
        }, play = {
            when (page) {
                0 -> {
                    if (thinking) {
                        Text(m.question, fontWeight = FontWeight.Bold)
                        m.hypotheses.forEachIndexed { i, idea ->
                            CaseChoice(idea, prediction == i) { pick("think", i.toString()) }
                        }
                    } else {
                        Text("點選一份最能回答這個問題的紀錄", color = Mint)
                        Text(m.question, fontWeight = FontWeight.Bold)
                        m.evidence.forEachIndexed { i, clue ->
                            CaseChoice(clue, citation == i) { pick("citation", m.sourceId(i)) }
                        }
                    }
                    MentorTip(m)
                }
                1 -> {
                    Text("你的判讀　${m.hypotheses[prediction]}", color = Mint, fontWeight = FontWeight.Bold)
                    Text(if (market) "選擇交易指令" else "切換配置，看看探針怎麼變")
                    m.actions.forEachIndexed { i, name ->
                        CaseChoice(name + if (i == previous) "　上次" else "", action == i) { pick("choice", i.toString()) }
                    }
                }
                else -> {
                    val rule = if (market) HarborReplay.play(m, action).compliant() else VisionReplay.play(m, action).pass()
                    listOf(m.sourceOk(citation) to "證據　${m.evidence[citation].substringBefore('｜')}",
                        m.diagnosisOk(prediction) to "判讀　${m.hypotheses[prediction]}",
                        rule to if (market) "遵守下單規則與風控" else "符合命中與預算要求"
                    ).forEach { (ok, name) ->
                        Text((if (ok) "✓ " else "× ") + name, color = if (ok) Mint else Coral,
                            fontWeight = FontWeight.Bold)
                    }
                    Lesson(when {
                        pass -> "下次遇到類似情況"
                        !m.sourceOk(citation) -> "先換一份證據"
                        !m.diagnosisOk(prediction) -> "回去修正判讀"
                        else -> "保留判讀，換個行動"
                    }, m.lesson)
                    if (previous != null) {
                        val summary = if (market) HarborReplay.play(m, previous).summary() else VisionReplay.play(m, previous).metric()
                        Text("前次配置　${m.actions[previous]}\n$summary", color = Amber)
                    }
                    if (market) {
                        var compare by rememberSaveable { mutableIntStateOf(-1) }
                        Text("如果當時這樣做？點一筆比較，不會改寫原單。", fontWeight = FontWeight.Bold)
                        m.actions.forEachIndexed { i, label ->
                            if (i != action) {
                                CaseChoice(label, compare == i) { compare = if (compare == i) -1 else i }
                                if (compare == i) {
                                    val other = HarborReplay.play(m, i)
                                    Lesson(if (other.compliant()) "符合原規則" else "偏離原規則",
                                        "原單　" + HarborReplay.play(m, action).summary() + "\n改單　" + other.summary())
                                    LedgerCard(other)
                                }
                            }
                        }
                    }
                    CaseNote(m.id, book, "下一次決策，我會先檢查什麼？")
                    if (pass) TextButton({ retry() }) { Text("用原始條件再試一次") }
                }
            }
        }, footer = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (page == 1 || thinking) TextButton(::previousPage) { Text(if (thinking) "換證據" else "回判讀") }
                val enabled = when (page) { 0 -> if (thinking) ready else citation >= 0; 1 -> action >= 0; else -> true }
                Button(onClick = {
                    when (page) {
                        0 -> book.put("$id.step", if (thinking) "plan" else "think")
                        1 -> {
                            val success = m.passed(citation, prediction, action)
                            book.putAll("$id.step" to "report", "$id.cleared" to if (success) "yes" else book["$id.cleared"])
                            feedback(success)
                        }
                        else -> if (pass) open(next) else retry()
                    }
                }, Modifier.weight(1f).heightIn(min = 50.dp), enabled = enabled) {
                    Text(when (page) {
                        0 -> when {
                            !thinking -> if (citation < 0) "先點一份紀錄" else "用這份紀錄判讀"
                            !ready -> "先選一種判讀"
                            else -> "帶著判讀做決策"
                        }
                        1 -> if (action < 0) (if (market) "先選交易指令" else "先點選一組配置") else if (market) "鎖單・揭曉後市" else "鎖定配置・執行"
                        else -> if (!pass) "依提示修正" else if (next == ChapterScreen.LOBBY) "回章節大廳" else "下一站・${next.title}"
                    })
                }
            }
        })
    }
}

@Composable
private fun MentorTip(m: Mission) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton({ expanded = !expanded }) { Text(if (expanded) "收起提示" else "看不懂？帶我算第一步") }
    if (expanded) Lesson("先看一件事", when (m) {
        Mission.SPATIAL -> "把步長想成腳步。從 0 每次走兩格，只會踩到 0 和 2。試著找出沒踩到的刮痕。"
        Mission.KERNEL -> "把 10001 和 01110 上下對齊，兩邊同時有 1 的位置才有貢獻。再試一張近距離試片。"
        Mission.SKIP -> "梯度是訓練時往回傳的訊號。先找讓訊號傳回去的路，再找把細小輪廓送到輸出的路。"
        Mission.DETECTION -> "把兩個中心的座標各除以 16，再捨去小數。若得到同一格，第二名在門檻檢查前已經出局。"
        Mission.OSCILLATION -> "先看 108 到 106，跌幅算 2。再看 106 到 107，漲幅算 1。兩盤都算完後再比前兩次低點。"
        Mission.INSTITUTION -> "把買進當正、賣出當負。外資是 2,400 減 1,700。還要加上投信與自營商兩種交易。"
        Mission.VALUATION -> "先算毛利 120 減 84，再除以 120。比本益比時，兩邊都用近四季每股獲利。"
        Mission.NEWS -> "先比較公告與昨天的預期。原本預計衰退 20%，只衰退 15%，就比預期好 5 個百分點。"
        Mission.BACKTEST -> "畫一條時間線。在 16:20 才知道的消息，能回到 13:30 成交嗎？當下能知道三天後誰會退出嗎？"
        Mission.DRAWDOWN -> "先算漲到 54 時的總資產。現金 5,000 加上 100 股的價值，這才是之後計算回撤的分母。"
    })
}

@Composable
private fun ProbeBoard(m: Mission, action: Int) {
    var selected by rememberSaveable(m) { mutableIntStateOf(if (m == Mission.SPATIAL) 5 else 0) }
    val width = VisionReplay.width(m)
    val feedback = rememberFeedback()
    val info = VisionReplay.probe(m, action, selected)
    Surface(color = TowerNight, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(when (m) {
                Mission.SPATIAL -> "點格查座標・綠底為讀到的位置"
                Mission.KERNEL -> "試片 A 到 D・綠底為有權重的路徑"
                Mission.SKIP -> "細邊／眩光・綠底為輸出輪廓"
                else -> "中心投影・綠底為同格競爭後保留"
            }, color = Panel, style = MaterialTheme.typography.bodySmall)
            repeat(VisionReplay.rows(m)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(width) { column ->
                        val idx = row * width + column
                        val point = VisionReplay.probe(m, action, idx)
                        val bg by androidx.compose.animation.animateColorAsState(
                            if (point.lit()) Mint else Color(0xFF354865), label = "探針")
                        Surface({ selected = idx; feedback(false) }, Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "探針 ${idx + 1}，${point.detail()}" },
                            color = bg, border = if (selected == idx) BorderStroke(2.dp, Torch) else null,
                            shape = MaterialTheme.shapes.small) {
                            Box(contentAlignment = Alignment.Center) { Text(point.label(), color = Panel) }
                        }
                    }
                }
            }
            Text(info.detail(), color = Torch, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LoadoutCheck(m: Mission, book: CaseBook) {
    val profile = if (book["moe.unlocked"] == "yes")
        MoeCase.Configuration.decode(book["moe.profileConfig"])?.profile()?.name ?: book["moe.profile"] else ""
    val guard = book["baseline.cleared"] == "yes"
    if (!guard && profile.isBlank()) return
    var show by rememberSaveable { mutableStateOf(false) }
    TextButton({ show = !show }) { Text(if (show) "收起裝備檢查" else "使用主線裝備查核") }
    if (show) {
        if (guard) Lesson("特徵護欄", when (m) {
            Mission.VALUATION -> "季度 EPS 和四季 EPS 的期間不同，先對齊分母。"
            Mission.BACKTEST -> "時間警告：D+3 的資料不能拿回 D0 決策。"
            Mission.DRAWDOWN -> "原帳到 D2 為止。用現金 5,000 和 100 股逐日重建淨值。"
            else -> "以收盤前後的時間、單位和原始列核對摘要。"
        })
        if (profile.isNotBlank()) Lesson("MoE　$profile", when (profile) {
            "FAST_LOCAL" -> "先核對本案最新一筆原始數值，和新聞摘要分開。"
            "BALANCED" -> if (m == Mission.DRAWDOWN) "D1 的 54 高於 D2 的 48。峰值要包含 D1。" else "對齊前後兩期的數值與發布時間。"
            else -> "找一個反例再下單。單看標題或起始漲跌幅，會漏掉哪個條件？"
        })
    }
}

@Composable
private fun LedgerCard(result: HarborReplay) {
    val values = result.path()
    val animation = remember(result) { Animatable(0f) }
    LaunchedEffect(result) { animation.animateTo(1f, tween(950)) }
    Surface(color = TowerNight, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(result.summary(), color = Torch, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(result.fills(), color = Panel)
            Canvas(Modifier.fillMaxWidth().height(79.dp)) {
                val bottom = values.min()
                val span = (values.max() - bottom).coerceAtLeast(1)
                val count = (values.size - 1).coerceAtLeast(1)
                fun point(i: Int) = Offset(size.width * i / count, size.height * (.9f - .8f * (values[i] - bottom) / span))
                drawLine(Color.Gray, point(0), Offset(size.width, point(0).y), 1.dp.toPx())
                values.indices.forEach { i ->
                    if (i > 0) {
                        val portion = (animation.value * count - i + 1).coerceIn(0f, 1f)
                        drawLine(Color(0xFF77E3C0), point(i - 1), androidx.compose.ui.geometry.lerp(point(i - 1), point(i), portion), 2.dp.toPx())
                    }
                    if (animation.value * count >= i)
                        drawCircle(if (i == result.trough()) Torch else Panel, 4.dp.toPx(), point(i))
                }
            }
            Text("淨值　" + values.joinToString(" → ") { HarborReplay.points(it) }, color = Panel)
            Text("毛利 ${HarborReplay.points(result.gross())}　手續費 ${HarborReplay.points(result.fee())}　滑價 ${HarborReplay.points(result.slip())}", color = Panel)
            Text("期末現金 ${HarborReplay.points(result.cash())}　持有 ${result.shares()} 股", color = Panel)
            if (result.drawdownBp() > 0) Text("金點標示最大回撤發生處", color = Torch, style = MaterialTheme.typography.labelSmall)
        }
    }
}
