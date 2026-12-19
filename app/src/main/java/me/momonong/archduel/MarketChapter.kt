package me.momonong.archduel

import me.momonong.archduel.engine.MissionBrief

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.CaseLibrary.Clue
import me.momonong.archduel.engine.MarketCase
import me.momonong.archduel.engine.MarketCase.Decision
import me.momonong.archduel.engine.MarketCase.Judgment
import me.momonong.archduel.engine.MarketCase.Result
import me.momonong.archduel.engine.MarketCase.TeamProfile
import me.momonong.archduel.engine.MarketCase.Trade
import me.momonong.archduel.engine.MoeCase

private const val MARKET = "market"

@Composable
internal fun MarketChapter(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val brief = MissionBrief.CANDLES
    BriefedMission(brief, split, book) { MarketChapterPlay(split, book, advance, exit) }
}

@Composable
private fun MarketChapterPlay(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val citation = book["market.citation"]
    val judgment = Judgment.entries.firstOrNull { it.name == book["market.judgment"] }
    val trade = Trade.entries.firstOrNull { it.name == book["market.trade"] }
    val rawDecision = book["market.decision"]
    val decision = remember(rawDecision) { MarketCase.restore(rawDecision) }
    val result = remember(decision) { decision?.let(MarketCase::replay) }
    val focusDate = book["market.scout"]
    val tape = remember(decision, focusDate) { MarketCase.tape(decision, focusDate) }
    val selected = remember(citation) { MarketCase.clues().find { it.id() == citation } }

    val publishedConfig = book["moe.profileConfig"]
    val configuration = remember(publishedConfig) { MoeCase.Configuration.decode(publishedConfig) }
    val profileName = configuration?.profile()?.name ?: book["moe.profile"]
    val published = TeamProfile.entries.firstOrNull {
        it != TeamProfile.NONE && it.name == profileName && book["moe.unlocked"] == "yes"
    }
    val equipped = published?.takeIf { book["market.useMoe"] == "yes" }
    fun scout(date: String) = book.put("market.scout", date)
    fun cite(id: String) = book.put("market.citation", id)
    fun reset() {
        book.putAll("market.decision" to "", "market.judgment" to "", "market.trade" to "",
            "market.citation" to "", "market.followUp" to "", "market.teamTrace" to "",
            "market.teamConfig" to "", "market.scout" to "", "market.phase" to "inspect")
    }
    fun settle() {
        if (decision != null || selected == null || judgment == null || trade == null) return
        val receipt = Decision(selected.id(), judgment, trade, equipped ?: TeamProfile.NONE).encode()
        val config = if (equipped == null) "" else publishedConfig
        val trace = if (equipped == null) "" else publishedTrace(book)
        book.putAll("market.teamTrace" to trace, "market.teamConfig" to config, "market.decision" to receipt,
            "market.scout" to "")
    }

    val localColors = MaterialTheme.colorScheme.copy(
        primary = MarketAmber, onPrimary = MarketGround, secondary = MarketAmber,
        surface = MarketPanel, onSurface = MarketPaper, surfaceContainer = MarketRaised,
        onSurfaceVariant = MarketMuted, outline = MarketLine,
    )
    MaterialTheme(colorScheme = localColors) {
        Box(Modifier.fillMaxSize().background(MarketGround)) {
            val outcome = decision != null && result != null
            val ordering = !outcome && selected != null && book["market.phase"] == "order"
            val needsCitation = !ordering && tape.canCite() && citation != tape.focus().clueId()
            val date = tape.focus().date().substring(5)
            val phase = if (outcome) 2 else if (ordering) 1 else 0
            val feedback = rememberFeedback()
            BackHandler(enabled = ordering) { book.put("market.phase", "inspect") }
            key(phase) {
                QuestLayout(split, "M1.1　K 線賣壓", exit, "投資", scene = {
                    Journey(phase)
                    when {
                        outcome -> {
                            val supported = MarketCase.supports(decision.citation(), decision.judgment())
                            Text(if (supported) "這份證據支持你的判讀" else "這份證據還不夠",
                                color = if (supported) Mint else Coral, fontWeight = FontWeight.Bold)
                            Text(if (supported) "獲利和判讀分開檢查。把這次操作與保持原部位比較。"
                                else "一根日 K 無法證明已經反轉。若要判斷賣壓，檢查收低與主動賣出是否同時超過條件。")
                            MarketOutcome(decision, result, book)
                        }
                        ordering -> {
                            Lesson("下單前・歷史模擬", selected.excerpt())
                            MarketPosition()
                        }
                        else -> {
                            Text("8 月 4 日收盤。你手上有 BTC，隔日開盤要不要減倉？", fontWeight = FontWeight.Bold)
                            Text("點日期看一根日 K，或直接引用目前這天。收低且主動賣出超過一半，才支持賣壓仍在。")
                            if (split != null) MarketTape(tape, ::scout)
                        }
                    }
                }, play = {
                    when {
                        outcome -> {
                            Text("同一段行情・換個部位", color = MarketAmber, fontWeight = FontWeight.Bold)
                            for (option in Trade.entries) {
                                val other = MarketCase.replay(Decision(decision.citation(), decision.judgment(), option, decision.profile()))
                                MarketLabel(option.label + (if (option == decision.trade()) "　你的決策" else ""),
                                    "淨額 ${marketUsdt(other.pnlCents())} USDT　回撤 ${marketPercent(other.drawdownBp())}")
                            }
                            MarketTape(tape, ::scout)
                        }
                        ordering -> {
                            MarketOrders(selected, judgment, trade,
                                chooseJudgment = { book.put("market.judgment", it.name) },
                                chooseTrade = { book.put("market.trade", it.name) })
                            MarketEquipment(configuration, published, equipped, selected.id(), publishedTrace(book)) { mount ->
                                book.put("market.useMoe", if (mount) "yes" else "")
                            }
                        }
                        else -> {
                            if (split == null) MarketTape(tape, ::scout)
                            if (selected != null && !needsCitation) Lesson("已選紀錄", selected.paragraph())
                            MarketEvidenceDetails(tape)
                            CaseSources(MARKET, book)
                        }
                    }
                }, footer = {
                    if (!outcome && !ordering) {
                        val candle = tape.focus()
                        val direction = if (candle.closeCents() < candle.openCents()) "收低" else "未收低"
                        Text("$date　$direction　主動賣出 ${marketPercent(candle.sellShareBp())}", color = MarketAmber,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ordering) TextButton({ book.put("market.phase", "inspect") }) { Text("換證據") }
                        if (outcome) TextButton({ reset() }) { Text("重跑這局") }
                        Button({
                            when {
                                outcome -> advance()
                                ordering -> { settle(); feedback(true) }
                                needsCitation -> { cite(tape.focus().clueId()); feedback(false) }
                                else -> book.put("market.phase", "order")
                            }
                        }, Modifier.weight(1f).heightIn(min = 50.dp),
                            enabled = outcome || needsCitation || selected != null && (!ordering || judgment != null && trade != null)) {
                            Text(when {
                                outcome -> "下一站・兩張超賣單"
                                needsCitation -> "引用 $date 的收盤紀錄"
                                !ordering -> "帶著證據下單・$date"
                                judgment == null -> "先選你怎麼看這天"
                                trade == null -> "再選加倉、觀望或減倉"
                                else -> "鎖定操作，揭曉盤面"
                            })
                        }
                    }
                })
            }
        }
    }
}

@Composable
private fun MarketPosition() {
    Surface(color = MarketPanel, shape = CutCornerShape(topEnd = 16.dp), modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MarketLine)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelBadge("raid", Modifier.size(29.dp))
                Text("收盤待命", color = MarketAmber, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarketFigure("持倉 BTC", marketUsdt(MarketCase.START_UNITS), Modifier.weight(1f))
                MarketFigure("現金 USDT", marketUsdt(MarketCase.START_CASH_CENTS), Modifier.weight(1f))
            }
            HorizontalDivider(color = MarketLine)
            Text("起始淨值 ${marketUsdt(MarketCase.startEquityCents())} USDT", color = MarketMuted,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MarketOrders(
    clue: Clue, judgment: Judgment?, trade: Trade?, chooseJudgment: (Judgment) -> Unit,
    chooseTrade: (Trade) -> Unit,
) {
    MarketLabel("鎖定引據", "${clue.source()} · ${clue.paragraph()}")
    Text("依證據判斷", color = MarketAmber, style = MaterialTheme.typography.titleSmall)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in Judgment.entries) {
            val active = judgment == option
            Surface(shape = MaterialTheme.shapes.medium,
                color = if (active) MarketRaised else MarketPanel,
                border = BorderStroke(1.dp, if (active) MarketAmber else MarketLine),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(active, role = Role.RadioButton, onClick = { chooseJudgment(option) })) {
                Text(option.label, color = if (active) MarketAmber else MarketPaper,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
            }
        }
    }
    if (judgment == null) return
    Text("下一個開盤的操作", color = MarketAmber, style = MaterialTheme.typography.titleSmall)
    val commands = remember { BringIntoViewRequester() }
    LaunchedEffect(commands) {
        // The trade row appears only after the player chooses a judgment.
        withFrameNanos { }
        commands.bringIntoView()
    }
    Row(Modifier.fillMaxWidth().selectableGroup().bringIntoViewRequester(commands),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in Trade.entries) {
            val active = trade == option
            val command = when (option) {
                Trade.SELL -> "減倉"
                Trade.WATCH -> "觀望"
                Trade.BUY -> "加倉"
            }
            val quantity = when (option) {
                Trade.SELL -> "−0.01 BTC"
                Trade.WATCH -> "保留部位"
                Trade.BUY -> "+0.01 BTC"
            }
            val stripe = when (option) {
                Trade.SELL -> MarketDown
                Trade.WATCH -> MarketAmber
                Trade.BUY -> MarketUp
            }
            Surface(shape = CutCornerShape(topEnd = 8.dp), color = if (active) MarketRaised else MarketPanel,
                border = BorderStroke(1.dp, if (active) MarketAmber else MarketLine),
                modifier = Modifier.weight(1f).heightIn(min = 70.dp)
                    .selectable(active, role = Role.RadioButton, onClick = { chooseTrade(option) })) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MarketAwning(stripe)
                    Column(Modifier.padding(horizontal = 5.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(command, color = if (active) MarketAmber else MarketPaper,
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(quantity, color = MarketMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    Text("模擬成交 · 不利滑價 ${MarketCase.SLIPPAGE_BP} bp · 手續費 ${MarketCase.FEE_BP} bp",
        color = MarketMuted, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun MarketAwning(color: Color) {
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val stripe = size.width / 7
        for (i in 0..6) {
            drawRect(if (i % 2 == 0) color else MarketRaised, Offset(i * stripe, 0f), Size(stripe, size.height))
        }
        drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx())
    }
}

@Composable
private fun MarketEquipment(
    config: MoeCase.Configuration?, published: TeamProfile?, equipped: TeamProfile?,
    citation: String, trace: String, change: (Boolean) -> Unit,
) {
    var opened by rememberSaveable { mutableStateOf(false) }
    Surface(onClick = { opened = !opened }, shape = MaterialTheme.shapes.medium, color = MarketPanel,
        border = BorderStroke(1.dp, if (equipped != null) MarketAmber else MarketLine),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            PixelBadge(if (equipped == null) "quest" else "module", Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text("主線裝備插槽", color = MarketPaper, style = MaterialTheme.typography.titleSmall)
                Text(equipped?.label ?: if (published == null) "尚無已發布裝備" else "可掛載 · ${published.label}",
                    color = if (equipped != null) MarketAmber else MarketMuted,
                    style = MaterialTheme.typography.labelMedium)
            }
            Text(if (opened) "收合" else "查看", color = MarketAmber, style = MaterialTheme.typography.labelLarge)
        }
    }
    if (!opened) return
    if (published == null) {
        Text("完成 MoE 主線並發布組隊後可掛載。你現在可以自行偵察和下單。", color = MarketMuted,
            style = MaterialTheme.typography.bodyMedium)
        return
    }
    MarketTrace(config, trace)
    OutlinedButton(onClick = { change(equipped == null) }, modifier = Modifier.fillMaxWidth()) {
        Text(if (equipped == null) "掛載 MoE 組隊" else "拆下 MoE 組隊")
    }
    if (equipped != null) MarketChecks(equipped, citation)
}

private fun publishedTrace(book: CaseBook): String =
    listOf("moe.profileLatencyUs", "moe.profileTransferBytes", "moe.profileQualityHits")
        .joinToString("|") { book[it] }

@Composable
private fun MarketTrace(config: MoeCase.Configuration?, trace: String) {
    if (config != null) Text(config.summary(), color = MarketPaper, style = MaterialTheme.typography.bodyMedium)
    val metrics = trace.split('|').map { it.toLongOrNull() }
    if (metrics.size == 3 && metrics.all { it != null }) {
        Text("MoE 教學追蹤 · ${metrics[0]} µs · ${metrics[1]} B · 命中 ${metrics[2]}/12",
            color = MarketMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MarketChecks(profile: TeamProfile, citation: String) {
    val report = remember(profile, citation) { MarketCase.verify(profile, citation) }
    if (report.isEmpty()) {
        Text("引用 K 線之後，組隊可協助核對資料。", color = MarketMuted,
            style = MaterialTheme.typography.bodyMedium)
    }
    for (check in report) {
        MarketLabel((if (check.verified()) "核對 · " else "待補 · ") + check.label(), check.detail())
    }
}

@Composable
private fun MarketOutcome(decision: Decision, result: Result, book: CaseBook) {
    MarketRisk(result, Modifier)
    val clue = remember(decision.citation()) { MarketCase.clues().first { it.id() == decision.citation() } }
    val supported = MarketCase.supports(decision.citation(), decision.judgment())
    MarketLabel("本次出手 · ${decision.trade().label}",
        "${clue.source()} · ${clue.paragraph()}\n判斷 ${decision.judgment().label} · ${if (supported) "有引據支持" else "引據不足"}")

    MarketDisclosure("交易帳本") {
        val fill = if (decision.trade() == Trade.WATCH) "未成交，滑價及手續費皆為 0。"
            else "次日開盤 ${marketUsdt(result.referenceCents())}，模擬成交 ${marketUsdt(result.fillPriceCents())} USDT/BTC。\n" +
                "滑價 ${marketUsdt(result.slippageCents())}、手續費 ${marketUsdt(result.feeCents())} USDT。"
        MarketLabel(decision.trade().label, fill +
            "\n結餘 ${marketUsdt(result.cashCents())} USDT，持倉 ${marketUsdt(result.units())} BTC。")
        for (mark in result.marks()) {
            Text("${mark.candle().date().substring(5)}　淨值 ${marketUsdt(mark.equityCents())} USDT　回撤 ${marketPercent(mark.drawdownBp())}",
                color = MarketMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (decision.profile() != TeamProfile.NONE) {
        MarketDisclosure("本局裝備紀錄") {
            val saved = book["market.teamConfig"]
            val configuration = remember(saved) { MoeCase.Configuration.decode(saved) }
            MarketLabel(decision.profile().label, "按下鎖定時使用的組隊快照。")
            MarketTrace(configuration, book["market.teamTrace"])
            MarketChecks(decision.profile(), decision.citation())
        }
    }
    MarketDisclosure("追問與改進筆記") { MarketFollowUp(decision, result, book) }
}

@Composable
private fun MarketDisclosure(title: String, content: @Composable () -> Unit) {
    var opened by rememberSaveable(title) { mutableStateOf(false) }
    OutlinedButton(onClick = { opened = !opened }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (opened) "收合$title" else title)
    }
    if (opened) content()
}

@Composable
private fun MarketRisk(result: Result, modifier: Modifier = Modifier) {
    val values = listOf(result.startEquityCents()) + result.marks().map { it.equityCents() }
    val lowest = values.min()
    val highest = values.max()
    val largest = result.marks().indices.maxByOrNull { result.marks()[it].drawdownBp() } ?: 0
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MarketPanel,
        border = BorderStroke(1.dp, MarketLine)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("盤面已揭曉", color = MarketAmber, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarketFigure("損益 USDT", signedUsdt(result.pnlCents()), Modifier.weight(1f))
                MarketFigure("最大回撤", marketPercent(result.drawdownBp()), Modifier.weight(1f))
            }
            Canvas(Modifier.fillMaxWidth().height(52.dp)) {
                val top = 4.dp.toPx()
                val bottom = size.height - top
                val span = (highest - lowest).coerceAtLeast(1)
                val points = values.mapIndexed { index, value ->
                    Offset(top + index.toFloat() / values.lastIndex * (size.width - top * 2),
                        bottom - (value - lowest).toFloat() / span * (bottom - top))
                }
                val trace = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (point in points.drop(1)) lineTo(point.x, point.y)
                }
                drawLine(MarketLine, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
                drawPath(trace, MarketAmber, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                if (result.drawdownBp() > 0) drawCircle(MarketDown, 3.dp.toPx(), points[largest + 1])
            }
            Text("逐日收盤淨值 · 圓點標出最大回撤當日", color = MarketMuted,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MarketFigure(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = MarketMuted, style = MaterialTheme.typography.labelMedium)
        Text(value, color = MarketPaper, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace)
    }
}

private enum class MarketQuestion(val label: String) {
    DIRECTION("為什麼收高當天還有賣壓？"),
    RISK("為什麼日線回撤與盤中低點不同？"),
    EXECUTION("同一個判斷，可以選擇不同操作嗎？")
}

@Composable
private fun MarketFollowUp(decision: Decision, result: Result, book: CaseBook) {
    val question = MarketQuestion.entries.firstOrNull { it.name == book["market.followUp"] }
    for (option in MarketQuestion.entries) {
        CaseChoice(option.label, question == option) { book.put("market.followUp", option.name) }
    }
    if (question != null) {
        val answer = when (question) {
            MarketQuestion.DIRECTION -> "08-01 開盤 64,628.01、收盤 65,354.02 USDT，主動賣出仍占 52.49%。收盤相對開盤與成交發起方是兩種指標。"
            MarketQuestion.RISK -> "08-05 日內見 49,000.00 USDT，收盤回到 54,018.81 USDT。本局的 ${marketPercent(result.drawdownBp())} 只看每日收盤淨值。"
            MarketQuestion.EXECUTION -> {
                val watch = remember(decision) {
                    MarketCase.replay(Decision(decision.citation(), decision.judgment(), Trade.WATCH, TeamProfile.NONE))
                }
                "觀望仍持 0.02 BTC，損益 ${signedUsdt(watch.pnlCents())} USDT、收盤回撤 ${marketPercent(watch.drawdownBp())}。"
            }
        }
        MarketLabel(question.label, answer)
    }
    CaseNote(MARKET, book, "下次要查哪項能反駁自己判斷的資料？把條件寫進筆記。")
}

private fun signedUsdt(cents: Int) = (if (cents > 0) "+" else "") + marketUsdt(cents)
