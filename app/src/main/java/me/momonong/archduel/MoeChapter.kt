package me.momonong.archduel

import me.momonong.archduel.engine.MissionBrief
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.MoeCase

private const val MOE_CASE_ID = "moe"

private data class MoeSubmission(
    val hypothesis: MoeCase.Hypothesis,
    val intervention: MoeCase.Intervention,
    val citation: String,
) {
    fun encode() = "${hypothesis.name}|${intervention.name}|$citation"
    fun evaluate(): MoeCase.Verdict = MoeCase.assess(hypothesis, intervention, citation)

    companion object {
        fun decode(saved: String): MoeSubmission? {
            val fields = saved.split('|')
            if (fields.size != 3) return null
            val hypothesis = MoeCase.Hypothesis.values().find { it.name == fields[0] } ?: return null
            val action = MoeCase.Intervention.values().find { it.name == fields[1] } ?: return null
            return MoeSubmission(hypothesis, action, fields[2])
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MoeChapter(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val brief = MissionBrief.EXPERTS
    BriefedMission(brief, split, book) { MoeChapterPlay(split, book, advance, exit) }
}

@Composable
private fun MoeChapterPlay(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val clues = remember { MoeCase.clues() }
    val selection = book["moe.citation"]
    val citation = clues.find { it.id() == selection }
    val hypothesisName = book["moe.hypothesis"]
    val hypothesis = MoeCase.Hypothesis.values().find { it.name == hypothesisName }
    val interventionName = book["moe.intervention"]
    val intervention = MoeCase.Intervention.values().find { it.name == interventionName }
    val savedSubmission = book["moe.submission"]
    val submission = remember(savedSubmission) { MoeSubmission.decode(savedSubmission) }
    val verdict = remember(submission) { submission?.evaluate() }
    val unlocked = book["moe.unlocked"] == "yes" || verdict?.unlocked() == true
    val attack = book["moe.attack"]
    val replay = remember(attack) { MoeCase.Configuration.decode(attack)?.let(MoeCase::replay) }
    val cleared = book["moe.cleared"] == "yes" || replay?.cleared() == true
    val baseline = remember { MoeCase.run(MoeCase.BASELINE) }
    var scanned by rememberSaveable { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current
    val phase = when {
        unlocked -> 2
        citation != null && book["moe.phase"] == "diagnose" -> 1
        else -> 0
    }
    fun inspect() = book.put("moe.phase", "investigate")
    BackHandler(enabled = phase == 1, onBack = ::inspect)
    var submissions by rememberSaveable { mutableIntStateOf(0) }
    key(phase, submissions) {
        QuestLayout(split, "4.1　MoE 專家佇列", exit, "AI", scene = {
            Journey(phase, listOf("找瓶頸", "判讀", "調度"))
            Text("兩張 GPU 在等誰？把整批壓在 ${MoeCase.LATENCY_LIMIT_US} µs 內，至少命中 ${MoeCase.REQUIRED_HITS} / ${baseline.sampleSize()} 筆。", fontWeight = FontWeight.Bold)
            if (phase == 0 || split != null) {
                Text("點 GPU 看運算時間，或點跨卡看傳輸時間。挑一筆能說明誰在等待的紀錄。")
                MoeArena(baseline, replay, selection) { scanned = it }
            }
            if (phase == 1 && citation != null) Lesson("你的證據・${citation.source()}", citation.excerpt())
            if (phase == 2 && verdict != null && split != null) Lesson("推論診斷", verdict.explanation())
        }, play = {
            when (phase) {
                0 -> {
                    if (citation != null) Lesson("已引用・${citation.source()}", citation.excerpt())
                    else Lesson("不確定先點哪裡？", "兩張卡一起開始，要等慢的那張收工。先點 GPU0 看兩張卡各花多久。")
                    CaseSources(MOE_CASE_ID, book)
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    TextButton({ expanded = !expanded }) { Text(if (expanded) "收起逐筆 token" else "選讀・查看逐筆 token") }
                    if (expanded) MoeTraceBlock(clues.first { it.id() == MoeCase.TOKENS_CLUE })
                }
                1 -> {
                    if (verdict != null && !verdict.unlocked()) Lesson("上次判斷・再檢查", verdict.explanation() + " " + verdict.followUp())
                    MoeHeading("整批主要在等什麼？")
                    MoeCase.Hypothesis.values().forEach { item ->
                        CaseChoice(item.label, hypothesis == item) { book.put("moe.hypothesis", item.name) }
                    }
                    MoeHeading("先改哪一個變因，才能驗證推斷？")
                    MoeCase.Intervention.values().forEach { item ->
                        CaseChoice(item.label, intervention == item) { book.put("moe.intervention", item.name) }
                    }
                }
                else -> {
                    MoeHeading(if (cleared) "已完成討伐" else "解鎖配置・換你調度")
                    Text("Top‑2 表示每份工作派給兩位專家。先只換專家放置，重播同一批工作，比較速度與命中。")
                    MoeWorkspace(book, baseline, replay, cleared)
                    CaseNote(MOE_CASE_ID, book, "哪個調整縮短了等待時間？")
                }
            }
        }, footer = {
            when (phase) {
                0 -> Button({ book.put("moe.phase", "diagnose") }, Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    enabled = citation != null) { Text(if (citation == null) "先點節點並引用紀錄" else "帶著證據判斷") }
                1 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(::inspect) { Text("換證據") }
                    Button({
                        if (hypothesis != null && intervention != null && citation != null) {
                            val attempt = MoeSubmission(hypothesis, intervention, citation.id())
                            val ok = attempt.evaluate().unlocked()
                            submissions++
                            book.putAll("moe.submission" to attempt.encode(), "moe.unlocked" to if (ok) "yes" else "")
                            haptics.performHapticFeedback(if (ok) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
                        }
                    }, Modifier.weight(1f).heightIn(min = 50.dp), enabled = hypothesis != null && intervention != null) {
                        Text(when {
                            hypothesis == null -> "先選一個瓶頸"
                            intervention == null -> "再選一種調整"
                            else -> "驗證推斷與行動"
                        })
                    }
                }
                else -> if (cleared) TowerAction("下一站・6.2 KV Cache 容量戰", advance)
                    else Text("調整專家放置後，按「部署模組並重播」。", color = Mint, fontWeight = FontWeight.Bold)
            }
        })
    }
    val scannedClue = clues.find { it.id() == scanned }
    if (scannedClue != null) {
        MoeTraceSheet(scannedClue, scanned == selection, onDismiss = { scanned = "" }) {
            book.put("moe.citation", scanned)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            scanned = ""
        }
    }
}

@Composable
private fun MoeHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, color = Paper, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoeWorkspace(book: CaseBook, baseline: MoeCase.Metrics, replay: MoeCase.Replay?, cleared: Boolean) {
    val saved = book["moe.config"]
    val config = remember(saved) { MoeCase.Configuration.decode(saved) ?: MoeCase.BASELINE }
    val metrics = remember(config) { MoeCase.run(config) }
    val publishedKey = book["moe.profileConfig"]
    val published = remember(publishedKey) { MoeCase.Configuration.decode(publishedKey) }
    val haptics = LocalHapticFeedback.current
    val replayTarget = remember { BringIntoViewRequester() }
    var attempts by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempts) {
        if (attempts > 0) {
            withFrameNanos { }
            replayTarget.bringIntoView()
        }
    }
    fun change(topK: Int = config.topK(), balancing: Boolean = config.balancing(),
               placement: MoeCase.Placement = config.placement()) {
        book.put("moe.config", MoeCase.Configuration(topK, balancing, placement).encode())
    }

    HorizontalDivider(color = Line)
    MoeCrew(config)
    MoeHeading("戰術模組槽")
    MoeSlot("路由槽 · 每個 token 啟用幾個專家", listOf(1 to "Top‑1", 2 to "Top‑2"), config.topK()) { change(topK = it) }
    MoeSlot("均衡槽 · 調整專家接單", listOf(false to "關閉", true to "開啟"), config.balancing()) { change(balancing = it) }
    MoeSlot("放置槽 · 分配常駐專家", MoeCase.Placement.values().map { it to it.label }, config.placement(),
        detail = config.placement().description()) { change(placement = it) }
    Button(onClick = {
        val attempt = MoeCase.replay(config)
        if (attempt.cleared()) {
            book.putAll("moe.attack" to config.encode(), "moe.cleared" to "yes")
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        } else {
            book.put("moe.attack", config.encode())
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
        }
        attempts++
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("部署模組並重播") }

    if (replay != null) MoeReplayReport(replay, config, Modifier.bringIntoViewRequester(replayTarget))
    MoeResults(metrics, baseline, "配置比較 · " + if (replay?.configuration() == config) "已重播" else "部署前試算")

    var formulas by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { formulas = !formulas }) { Text(if (formulas) "收起計算方式" else "查看計算方式") }
    if (formulas) CaseBlock("教學 trace 的計算方式", MoeCase.modelNotes())
    if (cleared) {
        Button(onClick = {
            book.putAll(
                "moe.profileConfig" to config.encode(),
                "moe.profileLatencyUs" to metrics.latencyUs().toString(),
                "moe.profileTransferBytes" to metrics.transferBytes().toString(),
                "moe.profileQualityHits" to metrics.qualityHits().toString(),
                "moe.profile" to config.profile().name,
            )
        }, enabled = published != config, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (published == config) "這組配置已送出" else "送入跨章組隊")
        }
    } else {
        Text("擊退專家陣列即可解鎖組隊裝備。", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
    if (published != null) {
        Text("組隊使用 ${published.summary()}", color = Mint,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MoeCrew(config: MoeCase.Configuration) {
    val members = listOf(
        Triple("路由手", "每筆 ${config.topK()} 位", "quest"),
        Triple("均衡手", if (config.balancing()) "已啟用" else "待命", "module"),
        Triple("部署手", if (config.placement() == MoeCase.Placement.SPREAD) "分散部署" else "集中部署", "raid"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("出戰隊伍", color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((name, value, badge) in members) {
                Surface(Modifier.weight(1f), shape = CutCornerShape(topEnd = 10.dp), color = PanelRaised,
                    border = BorderStroke(1.dp, Line)) {
                    Column(Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PixelBadge(badge, Modifier.size(32.dp))
                        Text(name, color = Paper, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(value, color = Muted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> MoeSlot(
    label: String, options: List<Pair<T, String>>, current: T, detail: String? = null, choose: (T) -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), shape = CutCornerShape(topEnd = 11.dp), color = Panel,
        border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelBadge("module", Modifier.size(26.dp))
                Text(label, color = Mint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (value, name) ->
                    Box(Modifier.weight(1f).heightIn(min = 48.dp)) { CaseChoice(name, current == value) { choose(value) } }
                }
            }
            if (detail != null) Text(detail, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MoeReplayReport(replay: MoeCase.Replay, current: MoeCase.Configuration, modifier: Modifier) {
    val accent = if (replay.cleared()) Mint else Coral
    val stats = replay.metrics()
    Surface(modifier.fillMaxWidth(), color = PanelRaised, shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = .58f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val title = if (replay.cleared()) "擊退成功" else "未達擊退條件"
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelBadge(if (replay.cleared()) "subdued" else "monster", Modifier.size(46.dp))
                Text(if (replay.configuration() == current) title else "上一輪重播 · $title", color = accent,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(replay.configuration().summary(), color = Paper, style = MaterialTheme.typography.bodyMedium)
            Text("${stats.latencyUs()} µs · ${stats.qualityHits()} / ${stats.sampleSize()} 筆命中",
                color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (replay.lateByUs() > 0) {
                Text("延遲超出 ${replay.lateByUs()} µs。比較兩張 GPU 的運算時間，再調整模組。", color = Paper)
            }
            if (replay.missingHits() > 0) {
                Text("還差 ${replay.missingHits()} 筆命中。調整路由候選數或均衡後再重播。", color = Paper)
            }
        }
    }
}

@Composable
private fun MoeResults(metrics: MoeCase.Metrics, baseline: MoeCase.Metrics, title: String) {
    Surface(Modifier.fillMaxWidth(), color = Panel, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            MoeHeading(title)
            MoeMetric("批次延遲", "${metrics.latencyUs()} µs", "${baseline.latencyUs()} µs")
            MoeMetric("單卡峰值顯存", moeMemory(metrics.peakVramBytes()), moeMemory(baseline.peakVramBytes()))
            MoeMetric("跨卡往返", "${metrics.transferBytes()} B", "${baseline.transferBytes()} B")
            MoeMetric("標註專家命中", "${metrics.qualityHits()} / ${metrics.sampleSize()} 筆",
                "${baseline.qualityHits()} / ${baseline.sampleSize()} 筆")
            HorizontalDivider(color = Line)
            for ((rank, count) in metrics.rankAssignments().withIndex()) {
                Text("GPU$rank · $count / ${metrics.assignments()} 路", color = Paper,
                    style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { count.toFloat() / metrics.assignments() },
                    modifier = Modifier.fillMaxWidth().height(4.dp), color = if (rank == 0) Mint else Amber,
                    trackColor = Line, gapSize = 0.dp, drawStopIndicator = {})
            }
            Text(metrics.expertAssignments().mapIndexed { expert, count -> "E$expert $count" }.joinToString(" · "),
                color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MoeMetric(label: String, computed: String, baseline: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
        Text("本次 $computed", color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("原始 $baseline", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun moeMemory(bytes: Long): String {
    val mib = bytes / (1024 * 1024)
    val kib = bytes % (1024 * 1024) / 1024
    return "$mib MiB + $kib KiB"
}
