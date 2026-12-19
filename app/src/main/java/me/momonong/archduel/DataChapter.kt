package me.momonong.archduel

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.DataCase
import me.momonong.archduel.engine.DataCase.Evaluation
import me.momonong.archduel.engine.DataCase.Feature
import me.momonong.archduel.engine.DataCase.Hypothesis
import java.util.Locale

private const val DATA_CASE = "baseline"

private val sampleGround = Color(0xFFF4E3C3)
private val sampleTrail = Color(0xFF96614A)
private val sampleArchive = Color(0xFFD69A70)
private val sampleCanopy = Color(0xFF699885)

private enum class DataSection(val id: String, val label: String) {
    SAMPLES("samples", "原始抽樣"), REDUCTION("reduction", "特徵降維"), BASELINE("baseline", "盲測對決")
}

private data class DataBrief(val title: String, val text: String, val badge: String)
private val dataBriefs = listOf(
    DataBrief("鏡像倉的樣本", "先查原始列。缺漏、重複和來源變動都可能改變你看到的分布。", "monster"),
    DataBrief("把欄位放上工作台", "先保留能描述任務的訊號。當資料來源換班，依賴捷徑的模型會失準。", "module"),
    DataBrief("保留集封存", "用訓練集建立基線，再以同一份未參與訓練的保留集檢查調整是否有效。", "quest"),
)

@Composable
private fun DataBriefing(page: Int, advance: () -> Unit, back: () -> Unit) {
    Surface(shape = CutCornerShape(topEnd = 18.dp), color = Panel,
        border = BorderStroke(1.dp, Mint.copy(alpha = .5f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("戰前分鏡 ${page + 1} / ${dataBriefs.size}", color = Mint, style = MaterialTheme.typography.labelLarge)
            Crossfade(targetState = page, label = "讀取戰前分鏡") { scene ->
                val frame = dataBriefs[scene]
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DataBriefDiagram(scene, frame.badge)
                    Text(frame.title, color = Paper, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(frame.text, color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page > 0) {
                    OutlinedButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text("上一幕") }
                }
                Button(onClick = advance, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (page == dataBriefs.lastIndex) "開始樣本偵察" else "下一幕")
                }
            }
        }
    }
}

@Composable
private fun DataBriefDiagram(scene: Int, badge: String) {
    Box(Modifier.fillMaxWidth().height(144.dp).background(sampleGround), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(144.dp)) {
            val w = size.width
            val h = size.height
            drawRect(sampleArchive, Offset(0f, h * .79f), Size(w, h * .21f))
            for (side in listOf(.10f, .75f)) {
                val x = side * w
                drawRect(sampleTrail, Offset(x, h * .30f), Size(w * .15f, h * .48f))
                drawRect(sampleCanopy, Offset(x - w * .025f, h * .23f), Size(w * .20f, h * .09f))
                for (row in 0..2) {
                    val empty = scene == 1 && row == 1
                    val tone = if (empty) sampleTrail else if (scene == 2 && side > .5f) sampleArchive else sampleGround
                    drawRect(tone, Offset(x + w * .025f, h * (.37f + row * .13f)),
                        Size(w * .10f, h * .09f))
                }
            }
            drawRect(sampleTrail, Offset(w * .30f, h * .84f), Size(w * .40f, h * .05f))
            for (i in 0..7) {
                drawRect(sampleGround.copy(alpha = .61f), Offset(i * w / 8, h * .94f), Size(w / 16, h * .02f))
            }
        }
        PixelBadge(badge, Modifier.size(112.dp))
    }
}

@Composable
private fun DataStageStrip(section: DataSection, samplesDone: Boolean, reductionDone: Boolean,
    go: (DataSection) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (stage in DataSection.entries) {
            val available = when (stage) {
                DataSection.SAMPLES -> true
                DataSection.REDUCTION -> samplesDone
                DataSection.BASELINE -> samplesDone && reductionDone
            }
            val active = stage == section
            Surface(color = if (active) PanelRaised else Panel,
                border = BorderStroke(1.dp, if (active) Mint else Line),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .selectable(active, enabled = available, role = Role.Tab, onClick = { go(stage) })) {
                Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (active) PixelBadge("quest", Modifier.size(18.dp))
                    Text(stage.label, color = if (active) Mint else if (available) Paper else Muted,
                        style = MaterialTheme.typography.labelMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun DataScore(title: String, trainCorrect: Int, trainTotal: Int, heldCorrect: Int, heldTotal: Int,
    accent: Color) {
    Surface(shape = MaterialTheme.shapes.medium, color = Panel,
        border = BorderStroke(1.dp, accent.copy(alpha = .5f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            DataScoreLine("訓練集", trainCorrect, trainTotal, accent)
            DataScoreLine("保留集", heldCorrect, heldTotal, accent)
        }
    }
}

@Composable
private fun DataScoreLine(label: String, correct: Int, total: Int, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Paper, style = MaterialTheme.typography.bodyMedium)
            Text("$correct / $total", color = accent, style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace)
        }
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            if (total > 0) {
                drawRect(Line)
                drawRect(accent, size = Size(size.width * correct / total, size.height))
            }
        }
    }
}

private data class DataAttempt(val citation: String, val features: Set<Feature>, val hypothesis: Hypothesis) {
    fun encode() = "1|$citation|${features.joinToString(",") { it.name }}|${hypothesis.name}"

    companion object {
        fun decode(raw: String): DataAttempt? {
            val fields = raw.split('|')
            if (fields.size != 4 || fields[0] != "1") return null
            val selected = parseDataFeatures(fields[2])
            val inference = Hypothesis.entries.firstOrNull { it.name == fields[3] } ?: return null
            if (selected.isEmpty() || selected.size != fields[2].split(',').size ||
                DataCase.clues().none { it.id() == fields[1] }) return null
            return DataAttempt(fields[1], selected, inference)
        }
    }
}

private fun parseDataFeatures(raw: String): Set<Feature> {
    val stored = raw.split(',').toSet()
    return Feature.entries.filterTo(linkedSetOf()) { it.name in stored }
}

@Composable
internal fun DataChapter(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val rows = remember { DataCase.trainRows() }
    val scene = book["baseline.scene"].toIntOrNull()?.coerceIn(0, dataBriefs.size) ?: 0
    val sample = book["baseline.sample"].toIntOrNull()?.takeIf { it in rows.indices }
    val selected = parseDataFeatures(book["baseline.features"])
    val estimate = Hypothesis.entries.firstOrNull { it.name == book["baseline.hypothesis"] }
    val clues = remember { DataCase.clues() }
    val citation = book["baseline.citation"]
    val clue = clues.firstOrNull { it.id() == citation }
    val hasSamples = book["baseline.samplesDone"] == "yes"
    val hasReduction = book["baseline.reductionDone"] == "yes"
    val requested = DataSection.entries.firstOrNull { it.id == book["baseline.section"] } ?: DataSection.SAMPLES
    val section = when {
        scene < dataBriefs.size || !hasSamples -> DataSection.SAMPLES
        requested == DataSection.BASELINE && !hasReduction -> DataSection.REDUCTION
        else -> requested
    }
    val ranBaseline = book["baseline.ranBaseline"] == "yes"
    val rawAttempt = book["baseline.attempt"]
    val attempt = remember(rawAttempt) { DataAttempt.decode(rawAttempt) }
    val original = remember(ranBaseline) { if (ranBaseline) DataCase.evaluate(DataCase.STARTER_PRESET.features()) else null }
    val report = remember(attempt) { attempt?.let { DataCase.assess(it.features, it.citation, it.hypothesis) } }
    val haptics = LocalHapticFeedback.current
    fun go(next: DataSection) = book.put("baseline.section", next.id)

    CaseLayout(split, DATA_CASE, "第一章 · 資料與基線", exit, evidence = {
        if (scene < dataBriefs.size) {
            DataBriefing(scene, { book.put("baseline.scene", (scene + 1).toString()) },
                { book.put("baseline.scene", (scene - 1).toString()) })
        } else {
            DataStageStrip(section, hasSamples, hasReduction, ::go)
            when (section) {
                DataSection.SAMPLES -> {
                    DataRawSample(rows, sample) {
                        val next = if (sample == null) 0 else (sample + 1) % rows.size
                        book.put("baseline.sample", next.toString())
                    }
                    CaseSources(DATA_CASE, book)
                    SelectionContainer {
                        Text(DataCase.SOURCE_CREDIT + "\n" + DataCase.RAW_DATA_URL, color = Muted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = {
                        book.putAll("baseline.samplesDone" to "yes", "baseline.section" to DataSection.REDUCTION.id)
                    }, enabled = sample != null && clue != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("進入特徵降維")
                    }
                }
                DataSection.REDUCTION -> {
                    DataWorkshopOverview(selected)
                    CaseSources(DATA_CASE, book)
                    if (split == null) CaseBlock("選擇欄位", "到下方「戰術指令」裝配你的特徵，再進入盲測。")
                }
                DataSection.BASELINE -> {
                    DataArenaObjective()
                    CaseBlock("怎麼分割資料", DataCase.SPLIT_DESCRIPTION)
                    if (clue != null) CaseBlock("目前引據", "${clue.source()} · ${clue.paragraph()}")
                    CaseSources(DATA_CASE, book)
                    if (split == null) CaseBlock("動手重播", "到下方「戰術指令」執行舊版基線與調整後的模型。")
                }
            }
        }
    }, decisions = {
        if (scene < dataBriefs.size) {
            DataArenaObjective()
            if (split == null) CaseBlock("等待戰前分鏡", "由下方「戰場偵察」進入分鏡。")
        } else when (section) {
            DataSection.SAMPLES -> {
                DataArenaObjective()
                CaseBlock("回收線索", "在戰場偵察抽查原始資料，並從線索庫引用一段可核對的依據。")
                if (sample != null) CaseBlock("最近偵察", "樣本 ${rows[sample].id()} · 資料列 ${rows[sample].sourceLine()}")
                if (clue != null) CaseBlock("已引用", "${clue.source()} · ${clue.paragraph()}")
            }
            DataSection.REDUCTION -> {
                DataFeatureLoadout(selected,
                    install = { choices -> book.put("baseline.features", choices.joinToString(",") { it.name }) },
                    toggle = { feature ->
                        val updated = if (feature in selected) selected - feature else selected + feature
                        book.put("baseline.features", Feature.entries.filter { it in updated }.joinToString(",") { it.name })
                    })
                Button(onClick = {
                    book.putAll("baseline.reductionDone" to "yes", "baseline.section" to DataSection.BASELINE.id)
                }, enabled = selected.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("進入基線對決")
                }
            }
            DataSection.BASELINE -> {
                if (attempt != null && report != null && original != null) {
                    DataReport(attempt, report, original, book)
                    if (report.cleared()) TowerAction("下一站・消失的刮痕", advance)
                    OutlinedButton(onClick = { book.put("baseline.attempt", "") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("重試調整") }
                } else {
                    DataExperiment(original, estimate, selected, clue != null,
                        baseline = { book.put("baseline.ranBaseline", "yes") },
                        infer = { book.put("baseline.hypothesis", it.name) },
                        returnToLoadout = { go(DataSection.REDUCTION) },
                        replay = {
                            if (clue != null && estimate != null && selected.isNotEmpty() && ranBaseline) {
                                val chosen = DataAttempt(citation, selected, estimate)
                                val verdict = DataCase.assess(chosen.features, chosen.citation, chosen.hypothesis)
                                if (verdict.cleared()) {
                                    book.putAll("baseline.attempt" to chosen.encode(), "baseline.cleared" to "yes",
                                        "baseline.reward" to verdict.reward())
                                } else {
                                    book.put("baseline.attempt", chosen.encode())
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            }
                        })
                }
            }
        }
    })
}

@Composable
private fun DataArenaObjective() {
    Surface(shape = CutCornerShape(topEnd = 14.dp), color = Panel, border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                DataActor("調查隊", "quest", sampleGround, Modifier.weight(.7f))
                DataActor("鏡像樣本守衛", "monster", sampleArchive, Modifier.weight(1f))
            }
            Text("出戰最多 ${DataCase.MAX_FEATURES} 個特徵，保留集至少判對 ${DataCase.REQUIRED_HELD_OUT_CORRECT} / ${DataCase.heldOutRows().size}。用引用說明為何調整。", color = Muted,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DataActor(name: String, icon: String, ground: Color, modifier: Modifier) {
    Surface(modifier, shape = CutCornerShape(topEnd = 10.dp), color = ground,
        border = BorderStroke(1.dp, sampleTrail)) {
        Column(Modifier.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PixelBadge(icon, Modifier.size(42.dp))
            Text(name, color = Color(0xFF362820), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DataRawSample(rows: List<DataCase.Row>, chosen: Int?, draw: () -> Unit) {
    Surface(shape = CutCornerShape(topEnd = 14.dp), color = Panel, border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("訓練樣本池", color = Mint, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${rows.size} 筆訓練資料 · ${DataCase.heldOutRows().size} 筆保留集封存", color = Muted,
                style = MaterialTheme.typography.bodyMedium)
            val row = chosen?.let(rows::get)
            if (row != null) {
                HorizontalDivider(color = Line)
                Text("${row.id()} · 原始第 ${row.sourceLine()} 列", color = Paper,
                    style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                Text("${row.batch().label} · 標記 ${row.label().label}", color = Mint, style = MaterialTheme.typography.labelLarge)
                val csv = String.format(Locale.ROOT, "%.1f,%.1f,%.1f,%.1f,%s",
                    row.sepalLength(), row.sepalWidth(), row.petalLength(), row.petalWidth(), row.label().label)
                Column(Modifier.fillMaxWidth().background(Ink).padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("CSV 欄序（前四欄為 cm）", color = Amber, style = MaterialTheme.typography.labelMedium)
                    Text("sepal_length, sepal_width, petal_length, petal_width, class",
                        color = Muted, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    SelectionContainer {
                        Text(csv, color = Paper, style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace)
                    }
                }
                Text("原始欄位：花萼長、花萼寬、花瓣長、花瓣寬、物種。",
                    color = Paper, style = MaterialTheme.typography.bodyMedium)
                Text("教學加註：同一花瓣寬 ${row.petalWidthMm()} mm，後審代碼 ${row.reviewCode() ?: "缺值"}。",
                    color = Muted, style = MaterialTheme.typography.bodyMedium)
                Text(DataCase.SOURCE_CREDIT, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = draw, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (row == null) "抽樣原始資料" else "下一筆原始樣本")
            }
        }
    }
}

@Composable
private fun DataWorkshopOverview(selected: Set<Feature>) {
    Surface(shape = MaterialTheme.shapes.medium, color = Panel, border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("欄位分流器", color = Mint, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("${Feature.entries.size} 個候選 → ${selected.size} 個出戰特徵", color = Paper,
                style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
            DataLoadoutDiagram(selected)
            Text("勝利配置最多 2 欄。保留集的真實標籤要到重播後才會揭露。", color = Muted,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DataLoadoutDiagram(selected: Set<Feature>) {
    Canvas(Modifier.fillMaxWidth().height(88.dp).background(Ink)) {
        val rowCount = Feature.entries.size
        val stroke = 2.dp.toPx()
        for ((i, f) in Feature.entries.withIndex()) {
            val y = (i + 1f) * size.height / (rowCount + 1)
            val start = Offset(size.width * .09f, y)
            val joint = Offset(size.width * .52f, y)
            val exit = Offset(size.width * .86f, size.height / 2)
            val active = f in selected
            val color = if (active) Mint else Line
            drawLine(color, start, joint, stroke)
            if (active) drawLine(color, joint, exit, stroke)
            drawRect(color, topLeft = start - Offset(stroke, stroke), size = Size(stroke * 2, stroke * 2))
        }
    }
}

@Composable
private fun DataFeatureLoadout(selected: Set<Feature>, install: (Set<Feature>) -> Unit, toggle: (Feature) -> Unit) {
    DataParty(selected, toggle)
    Text("選擇訓練特徵", color = Mint, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text("目前 ${selected.size} / ${DataCase.MAX_FEATURES} 欄",
        color = if (selected.size > DataCase.MAX_FEATURES) Coral else Muted,
        style = MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { install(DataCase.STARTER_PRESET.features()) }, modifier = Modifier.weight(1f)) {
            Text("載入舊版預設")
        }
        OutlinedButton(onClick = { install(emptySet()) }, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f)) {
            Text("清空裝配")
        }
    }
    for (feature in Feature.entries) {
        val active = feature in selected
        Surface(shape = MaterialTheme.shapes.small, color = if (active) PanelRaised else Panel,
            border = BorderStroke(1.dp, if (active) Mint else Line),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(active, role = Role.Checkbox, onClick = { toggle(feature) })) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(feature.label, color = if (active) Mint else Paper, style = MaterialTheme.typography.titleSmall)
                Text(feature.why, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DataParty(selected: Set<Feature>, release: ((Feature) -> Unit)? = null) {
    val equipped = selected.toList()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("出戰隊伍", color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(DataCase.MAX_FEATURES) { slot ->
                val feature = equipped.getOrNull(slot)
                val slotModifier = Modifier.weight(1f)
                val interactive = if (feature != null && release != null) {
                    slotModifier.clickable(role = Role.Button, onClickLabel = "卸下 ${feature.label}") { release(feature) }
                } else slotModifier
                Surface(interactive, shape = CutCornerShape(topEnd = 11.dp),
                    color = if (feature == null) Panel else sampleGround,
                    border = BorderStroke(1.dp, if (feature == null) Line else sampleTrail)) {
                    Row(Modifier.padding(7.dp).heightIn(min = 45.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelBadge(if (feature == null) "quest" else "module", Modifier.size(30.dp))
                        Column {
                            Text("特徵槽 ${slot + 1}", color = Paper, style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold)
                            Text(feature?.label ?: "未裝配", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        if (equipped.size > DataCase.MAX_FEATURES) {
            Text("另有 ${equipped.size - DataCase.MAX_FEATURES} 欄超出隊伍席位", color = Coral,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DataExperiment(original: Evaluation?, estimate: Hypothesis?, selected: Set<Feature>,
    hasCitation: Boolean, baseline: () -> Unit, infer: (Hypothesis) -> Unit, returnToLoadout: () -> Unit,
    replay: () -> Unit) {
    Text("盲測對決", color = Mint, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    if (original == null) {
        val preset = DataCase.STARTER_PRESET
        CaseBlock(preset.label(), preset.features().joinToString("、") { it.label })
        Button(onClick = baseline, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("執行舊版基線") }
        return
    }
    DataScore(DataCase.STARTER_PRESET.label(), original.trainCorrect(), original.trainTotal(),
        original.heldOutCorrect(), original.heldOutTotal(), Amber)
    Text("依照分數與引據選擇推斷", color = Mint, style = MaterialTheme.typography.titleSmall)
    for (hypothesis in Hypothesis.entries) {
        CaseChoice(hypothesis.label, estimate == hypothesis) { infer(hypothesis) }
    }
    CaseBlock("本次調整", selected.joinToString("、") { it.label }.ifBlank { "還沒有裝配特徵。" })
    DataParty(selected)
    OutlinedButton(onClick = returnToLoadout, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("返回調整特徵")
    }
    if (!hasCitation) Text("先到偵察頁引用一段線索。", color = Amber)
    Button(onClick = replay, enabled = hasCitation && selected.isNotEmpty() && estimate != null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("提交調整並揭曉盲測")
    }
}

@Composable
private fun DataReport(attempt: DataAttempt, verdict: DataCase.Verdict, baseline: Evaluation, book: CaseBook) {
    val focus = remember { BringIntoViewRequester() }
    LaunchedEffect(attempt) {
        withFrameNanos { }
        focus.bringIntoView()
    }
    val won = verdict.cleared()
    val tone = if (won) Mint else Coral
    val adjusted = verdict.evaluation()
    Surface(shape = CutCornerShape(topEnd = 16.dp), color = PanelRaised,
        border = BorderStroke(1.dp, tone), modifier = Modifier.fillMaxWidth().bringIntoViewRequester(focus)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelBadge(if (won) "subdued" else "monster", Modifier.size(46.dp))
                Text(if (won) "第一章討伐成功" else "挑戰未達標", color = tone,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(verdict.explanation(), color = Paper, style = MaterialTheme.typography.bodyMedium)
            if (won) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    PixelBadge("module", Modifier.size(29.dp))
                    Text(verdict.reward(), color = Mint, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) {
            DataScore(DataCase.STARTER_PRESET.label(), baseline.trainCorrect(), baseline.trainTotal(),
                baseline.heldOutCorrect(), baseline.heldOutTotal(), Amber)
        }
        Box(Modifier.weight(1f)) {
            DataScore("調整後", adjusted.trainCorrect(), adjusted.trainTotal(), adjusted.heldOutCorrect(), adjusted.heldOutTotal(), tone)
        }
    }
    val savedClue = DataCase.clues().firstOrNull { it.id() == attempt.citation }
    if (savedClue != null) CaseBlock("本次引用", "${savedClue.source()} · ${savedClue.paragraph()}")
    CaseBlock("調整後錯例", if (adjusted.mistakes().isEmpty()) "本次保留集沒有錯例。" else
        adjusted.mistakes().joinToString("\n") {
            val row = it.row()
            "${row.id()}（原始第 ${row.sourceLine()} 列）：預測 ${it.predicted().label}，真實 ${row.label().label}"
        })
    CaseBlock("模型怎麼判斷", DataCase.MODEL_NOTES)
    CaseBlock("追問", verdict.followUp())
    CaseNote(DATA_CASE, book, "記下哪個欄位可能讓模型在新批次失準，以及下次要如何驗證。")
}
