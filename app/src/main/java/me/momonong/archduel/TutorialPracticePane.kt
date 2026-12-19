package me.momonong.archduel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.MarketCase
import me.momonong.archduel.engine.MoeCase
import me.momonong.archduel.engine.TutorialPractice
import java.util.Locale

@Composable
private fun PracticeCard(
    title: String, modifier: Modifier = Modifier, badge: String? = null, accent: Color = Mint, shaded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = CutCornerShape(topEnd = 13.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = .52f)), color = if (shaded) PanelRaised else Panel) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (badge != null) PixelBadge(badge, Modifier.size(26.dp))
                Text(title, color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun Modifier.practiceReveal(key: Any): Modifier {
    val target = remember { BringIntoViewRequester() }
    LaunchedEffect(key) {
        withFrameNanos { }
        target.bringIntoView()
    }
    return this.bringIntoViewRequester(target)
}

@Composable
private fun PracticeChoice(label: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().heightIn(min = 48.dp)
        .selectable(selected, role = Role.RadioButton, onClick = onSelect),
        shape = MaterialTheme.shapes.small, color = if (selected) PanelRaised else Panel,
        border = BorderStroke(1.dp, if (selected) Mint else Line)) {
        Text(label, modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            color = if (selected) Mint else Paper, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PracticeCopy(text: String) {
    Text(text, color = Muted, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun PracticeSubmit(text: String, allowed: Boolean, submit: () -> Unit) {
    Button(onClick = submit, enabled = allowed, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(text)
    }
}

@Composable
internal fun TutorialPracticePane(step: Int, answers: Map<String, String>, briefingComplete: Boolean, act: (String, String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (step) {
            2 -> TutorialMoe(answers, act)
            3 -> TutorialTeam(answers, act)
            4 -> TutorialMarket(answers, briefingComplete, act)
        }
    }
}

@Composable
internal fun TutorialBriefing(step: Int, frames: List<TutorialPractice.Frame>, current: Int, turnPage: (Int) -> Unit) {
    val frame = frames[current]
    PracticeCard(frame.title(), badge = when (step) {
        2 -> "monster"
        3 -> "module"
        else -> "raid"
    }, shaded = true) {
        PracticeCopy(frame.body())
        if (frames.size > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("分鏡 ${current + 1} / ${frames.size}", Modifier.weight(1f),
                    color = Muted, style = MaterialTheme.typography.labelMedium)
                if (current > 0) OutlinedButton(onClick = { turnPage(current - 1) }) { Text("上一幕") }
                if (current < frames.lastIndex) OutlinedButton(onClick = { turnPage(current + 1) }) { Text("下一幕") }
            }
        }
    }
}

@Composable
private fun TutorialMoe(answers: Map<String, String>, act: (String, String) -> Unit) {
    val citation = answers[TutorialPractice.MOE_CITATION]
    PracticeEvidence(2, citation) { act(TutorialPractice.MOE_CITATION, it) }
    if (citation.isNullOrBlank()) return
    PracticeOptions("推斷 · 合併在等什麼？",
        MoeCase.Hypothesis.entries.map { it.name to it.label }, answers[TutorialPractice.MOE_HYPOTHESIS]) {
        act(TutorialPractice.MOE_HYPOTHESIS, it)
    }
    if (answers[TutorialPractice.MOE_HYPOTHESIS].isNullOrBlank()) return
    val verdict = TutorialPractice.moeVerdict(answers)
    val actions = if (verdict == null) Modifier.practiceReveal(TutorialPractice.MOE_HYPOTHESIS) else Modifier
    Column(actions, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PracticeOptions("行動 · 先改哪個變因？",
            MoeCase.Intervention.entries.map { it.name to it.label }, answers[TutorialPractice.MOE_ACTION]) {
            act(TutorialPractice.MOE_ACTION, it)
        }
        PracticeSubmit("判定推斷與行動", TutorialPractice.canSubmit(2, answers)) {
            act(TutorialPractice.MOE_SUBMIT, "yes")
        }
    }
    if (verdict != null) {
        PracticeCard(if (verdict.unlocked()) "證據支持這次推斷" else "回到原始追蹤",
            accent = if (verdict.unlocked()) Mint else Amber, modifier = Modifier.practiceReveal(verdict)) {
            PracticeCopy(verdict.explanation())
            if (!verdict.unlocked()) PracticeCopy(verdict.followUp())
        }
    }
}

@Composable
private fun TutorialTeam(answers: Map<String, String>, act: (String, String) -> Unit) {
    val config = TutorialPractice.teamConfiguration(answers)
    val preset = TutorialPractice.TEAM_PRESET
    if (config == null) {
        PracticeCard("預設出戰隊伍", badge = "module") {
            PracticeCopy(preset.summary())
            PracticeSubmit("載入並實跑預設", true) { act(TutorialPractice.TEAM_LOAD, "yes") }
        }
        return
    }
    val baseline = remember(preset) { MoeCase.run(preset) }
    PracticeCard("出戰隊伍", badge = "module", shaded = true, modifier = Modifier.practiceReveal("team-loaded")) {
        Text(config.summary(), color = Paper, style = MaterialTheme.typography.bodyMedium)
        PracticeTeamMetrics(baseline, "預設重播")
        PracticeCopy("改一個模組，再跑同一批 token。")
    }
    PracticeOptions("路由 · 每筆啟用", listOf("1" to "Top‑1", "2" to "Top‑2"),
        config.topK().toString(), shortLabels = true) {
        act(TutorialPractice.TEAM_TOP_K, it)
    }
    PracticeOptions("負載均衡", listOf("0" to "關閉均衡", "1" to "開啟均衡"),
        if (config.balancing()) "1" else "0", shortLabels = true) {
        act(TutorialPractice.TEAM_BALANCE, it)
    }
    PracticeOptions("專家放置", MoeCase.Placement.entries.map { it.name to it.label },
        config.placement().name, shortLabels = true) {
        act(TutorialPractice.TEAM_PLACEMENT, it)
    }
    PracticeSubmit("實跑並比較隊伍", TutorialPractice.canSubmit(3, answers)) {
        act(TutorialPractice.TEAM_COMPARE, "yes")
    }
    val comparison = TutorialPractice.teamComparison(answers)
    if (comparison != null) {
        PracticeCard("同一批 token 的結果", accent = Mint, modifier = Modifier.practiceReveal(comparison)) {
            PracticeTeamMetrics(comparison.preset().metrics(), "預設")
            HorizontalDivider(color = Line)
            PracticeTeamMetrics(comparison.adjusted().metrics(), "微調")
            val feedback = TutorialPractice.feedback(3, answers)
            if (feedback.isNotBlank()) PracticeCopy(feedback)
        }
    }
}

@Composable
private fun PracticeTeamMetrics(stats: MoeCase.Metrics, name: String? = null) {
    if (name != null) Text(name, color = Paper, style = MaterialTheme.typography.titleSmall)
    Text("${stats.latencyUs()} µs  ·  命中 ${stats.qualityHits()} / ${stats.sampleSize()}",
        color = Paper, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
    val memory = String.format(Locale.ROOT, "%.1f", stats.peakVramBytes() / 1_048_576.0)
    Text("跨卡 ${stats.remoteRoutes()} 路／${stats.transferBytes()} B　單卡峰值 $memory MiB",
        color = Muted, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun TutorialMarket(answers: Map<String, String>, briefingComplete: Boolean, act: (String, String) -> Unit) {
    if (!TutorialPractice.marketLearned(answers)) {
        val example = remember { MarketCase.visible().last() }
        PracticeCard("讀一根 K 線", badge = "quest", accent = Amber) {
            Text("${example.date()} UTC · BTCUSDT", color = Paper, style = MaterialTheme.typography.titleSmall)
            Text("開 ${marketUsdt(example.openCents())}　收 ${marketUsdt(example.closeCents())} USDT",
                color = Paper, style = MaterialTheme.typography.bodyMedium)
            PracticeCandle(example)
            PracticeSellShare(example.sellShareBp(), example.volumeBtc())
            PracticeCopy("開收看價格方向，主動賣出占比看成交發起方。用兩項觀察支持判斷。")
        }
        PracticeSubmit("看懂價量，開始練習", briefingComplete) { act(TutorialPractice.MARKET_LEARN, "yes") }
        return
    }

    val citation = answers[TutorialPractice.MARKET_CITATION]
    PracticeEvidence(4, citation) { act(TutorialPractice.MARKET_CITATION, it) }
    if (citation.isNullOrBlank()) return
    PracticeOptions("依據原始資料判斷", MarketCase.Judgment.entries.map { it.name to it.label },
        answers[TutorialPractice.MARKET_JUDGMENT]) {
        act(TutorialPractice.MARKET_JUDGMENT, it)
    }
    if (answers[TutorialPractice.MARKET_JUDGMENT].isNullOrBlank()) return
    val result = TutorialPractice.marketResult(answers)
    val actions = if (result == null) Modifier.practiceReveal(TutorialPractice.MARKET_JUDGMENT) else Modifier
    Column(actions, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PracticeOptions("次日開盤的操作", MarketCase.Trade.entries.map { it.name to it.label },
            answers[TutorialPractice.MARKET_TRADE]) {
            act(TutorialPractice.MARKET_TRADE, it)
        }
        PracticeSubmit("結算市場練習", TutorialPractice.canSubmit(4, answers)) {
            act(TutorialPractice.MARKET_SUBMIT, "yes")
        }
    }
    if (result != null) {
        Column(Modifier.practiceReveal(result), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PracticeCard("盤面已揭曉", badge = "raid", accent = Amber) {
                val first = result.marks().first().candle()
                val end = result.marks().last().candle()
                PracticeCopy("${first.date()} 日內低點 ${marketUsdt(first.lowCents())} USDT。")
                Text("${end.date()} 收盤 ${marketUsdt(end.closeCents())} USDT",
                    color = Paper, style = MaterialTheme.typography.bodyMedium)
                Text("滑價 ${marketUsdt(result.slippageCents())}  ＋  費用 ${marketUsdt(result.feeCents())} USDT",
                    color = Paper, style = MaterialTheme.typography.bodyMedium)
                Text("結算損益 ${marketUsdt(result.pnlCents())} USDT　最大回撤 ${marketPercent(result.drawdownBp())}", color = Amber,
                    style = MaterialTheme.typography.labelLarge)
            }
            PracticeOptions("本次滑價與費用合計？",
                TutorialPractice.costOptions(answers).map { it.toString() to "${marketUsdt(it)} USDT" },
                answers[TutorialPractice.MARKET_COST], shortLabels = true) {
                act(TutorialPractice.MARKET_COST, it)
            }
        }
        val feedback = TutorialPractice.feedback(4, answers)
        if (feedback.isNotBlank()) {
            val ready = TutorialPractice.ready(4, answers)
            PracticeCard(if (ready) "市場練習完成" else "核對交易收據", accent = if (ready) Mint else Amber,
                modifier = if (answers[TutorialPractice.MARKET_COST].isNullOrBlank()) Modifier
                    else Modifier.practiceReveal(ready to feedback)) {
                PracticeCopy(feedback)
            }
        }
    }
}

@Composable
private fun PracticeEvidence(step: Int, citation: String?, cite: (String) -> Unit) {
    val clues = remember(step) { TutorialPractice.clues(step) }
    if (clues.isEmpty()) return
    var lookingAt by rememberSaveable(step) { mutableStateOf(citation ?: clues.first().id()) }
    val active = clues.firstOrNull { it.id() == lookingAt } ?: clues.first()
    PracticeCard(if (step == 2) "閱讀原始追蹤" else "引用一根日 K", badge = "quest") {
        val titles = clues.map { clue ->
            val label = when {
                step == 2 -> clue.phenomenon()
                clue.id() == "market-schema" -> "欄位"
                clue.id() == "market-chat" -> "情境備忘"
                else -> clue.paragraph().substringBefore(' ').removePrefix("2024-")
            }
            clue.id() to label
        }
        PracticeOptions(null, titles, active.id(), shortLabels = true) { lookingAt = it }
        Text("${active.source()} · ${active.paragraph()}", color = Mint,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(active.excerpt(), color = Paper,
            fontFamily = if (step == 2) FontFamily.Monospace else FontFamily.Default,
            style = MaterialTheme.typography.bodySmall)
        PracticeSubmit(if (citation == active.id()) "已引用此段" else "引用此段", citation != active.id()) {
            cite(active.id())
        }
    }
}

@Composable
private fun PracticeOptions(
    title: String?, options: List<Pair<String, String>>, selected: String?,
    shortLabels: Boolean = false, choose: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (title != null) {
            Text(title, color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (shortLabels && maxWidth >= 184.dp) {
                val columns = if (maxWidth >= 270.dp && options.size >= 3) 3 else 2
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (line in options.chunked(columns)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for ((key, label) in line) {
                                PracticeChoice(label, key == selected, { choose(key) }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((key, label) in options) PracticeChoice(label, key == selected, { choose(key) })
                }
            }
        }
    }
}

@Composable
private fun PracticeSellShare(sellBp: Int, volume: Double) {
    val volumeText = String.format(Locale.ROOT, "%,.2f", volume)
    Text("主動賣出 ${marketPercent(sellBp)}  ·  成交量 $volumeText BTC", color = Paper,
        style = MaterialTheme.typography.bodySmall)
    Canvas(Modifier.fillMaxWidth().height(9.dp).background(PanelRaised)) {
        drawRect(if (sellBp > 5_000) Coral else Mint, size = Size(size.width * sellBp / 10_000, size.height))
        val half = size.width / 2
        drawLine(Paper, Offset(half, 0f), Offset(half, size.height), 1.dp.toPx())
    }
}

@Composable
private fun PracticeCandle(candle: MarketCase.Candle) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Canvas(Modifier.size(62.dp, 52.dp).background(PanelRaised)) {
            val pad = 6.dp.toPx()
            val span = (candle.highCents() - candle.lowCents()).coerceAtLeast(1)
            fun y(value: Int) = pad + (candle.highCents() - value).toFloat() / span * (size.height - pad * 2)
            val x = size.width / 2
            val openY = y(candle.openCents())
            val closeY = y(candle.closeCents())
            val color = if (candle.closeCents() < candle.openCents()) Coral else Mint
            drawLine(color, Offset(x, y(candle.highCents())), Offset(x, y(candle.lowCents())), 2.dp.toPx())
            val bodyWidth = size.width * .32f
            drawRect(color, Offset(x - bodyWidth / 2, minOf(openY, closeY)),
                Size(bodyWidth, kotlin.math.abs(openY - closeY).coerceAtLeast(2.dp.toPx())))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PracticeCopy("高 ${marketUsdt(candle.highCents())}")
            PracticeCopy("低 ${marketUsdt(candle.lowCents())} USDT")
        }
    }
}
