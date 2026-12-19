package me.momonong.archduel

import me.momonong.archduel.engine.MissionBrief

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.FieldMission

@Composable
internal fun FieldChapter(id: String, split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val brief = if (id == "kv") MissionBrief.CACHE else MissionBrief.COST
    BriefedMission(brief, split, book) { FieldChapterPlay(id, split, book, advance, exit) }
}

@Composable
private fun FieldChapterPlay(id: String, split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val mission = FieldMission.entries.first { it.id == id }
    val kv = mission == FieldMission.KV
    val accent = if (kv) Mint else Amber
    val haptic = LocalHapticFeedback.current
    val cite = book["$id.citation"].toIntOrNull()?.takeIf { it in 0..1 }
    val hypothesis = book["$id.hypothesis"].toIntOrNull()?.takeIf { it in 0..1 }
    val pick = book["$id.pick"].toIntOrNull()?.takeIf { it in mission.choices.indices }
    val receipt = book["$id.result"]
    val result = remember(mission, receipt) {
        val fields = receipt.split('|').map { it.toIntOrNull() }
        if (fields.size == 3 && fields[0] in 0..1 && fields[1] in 0..1 && fields[2] in mission.choices.indices)
            mission.resolve(fields[0]!!, fields[1] == 0, fields[2]!!) else null
    }
    val reportTarget = remember { BringIntoViewRequester() }
    var replayCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(replayCount) {
        if (replayCount > 0) {
            withFrameNanos { }
            reportTarget.bringIntoView()
        }
    }
    CaseLayout(split, id, mission.title, exit, evidence = {
        Surface(shape = CutCornerShape(topEnd = 16.dp), color = if (kv) Panel else Color(0xFFF8DBB2),
            border = BorderStroke(1.dp, accent.copy(alpha = .45f))) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(if (kv) "Ch.6  /  推論瓶頸" else "量化副本  /  撮合演練", color = accent,
                    style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PixelBadge(if (!kv) "raid" else if (result?.cleared() == true) "subdued" else "monster", Modifier.size(44.dp))
                    Text(mission.threat, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Paper)
                }
                Text(mission.objective, color = Muted, style = MaterialTheme.typography.bodyMedium)
                FieldBoard(mission, if (kv) (pick ?: 2) + 2 else 0)
                Text(if (kv) "目前配置  ${FieldMission.kvMiB((pick ?: 2) + 2)} MiB   /   預算  ${FieldMission.KV_BUDGET_MIB} MiB"
                     else "A  12 bp     B  48 bp     C  14 bp\n紅線 · 每筆往返成本 ${FieldMission.ROUND_TRIP_BP} bp",
                    fontFamily = FontFamily.Monospace, color = Paper, style = MaterialTheme.typography.labelLarge)
            }
        }
        Text("點選紀錄以偵察及引用", color = Muted, style = MaterialTheme.typography.labelLarge)
        listOf(mission.sourceA to mission.clueA, mission.sourceB to mission.clueB).forEachIndexed { i, (source, clue) ->
            Surface(onClick = { book.put("$id.citation", i.toString()) }, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small, color = Panel,
                border = BorderStroke(1.dp, if (cite == i) accent else Line)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (cite == i) "✓ 已引用 · $source" else source, color = accent, fontWeight = FontWeight.Bold)
                    Text(clue, color = Paper, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }, decisions = {
        if (result != null) {
            val tone = if (result.cleared()) Mint else Coral
            Surface(modifier = Modifier.bringIntoViewRequester(reportTarget), color = PanelRaised, border = BorderStroke(1.dp, tone), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(if (result.cleared()) "已通關" else "挑戰未達標", color = tone, fontWeight = FontWeight.Bold)
                    Text(result.readout(), color = Paper, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleLarge)
                    Text(result.detail(), color = Muted, style = MaterialTheme.typography.bodyMedium)
                    if (kv && result.cleared()) Text("已取得批次檢核模組 · 可在換手成本戰掛載", color = Mint)
                }
            }
            if (!kv && result.cleared()) TowerAction("下一站・倒流的獲利", advance)
        }
        Text(cite?.let { "引用 · " + if (it == 0) mission.sourceA else mission.sourceB }
            ?: "先從偵察頁引用一段紀錄", color = accent, style = MaterialTheme.typography.labelMedium)
        Text(mission.question, color = Paper, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        listOf(mission.supported, mission.distractor).forEachIndexed { i, label ->
            CaseChoice(label, hypothesis == i) { book.put("$id.hypothesis", i.toString()) }
        }
        Text("出戰槽位  /  ${mission.slot}", color = accent, fontWeight = FontWeight.Bold)
        FieldOrders(mission, pick) { book.put("$id.pick", it.toString()) }
        if (!kv && book["kv.cleared"] == "yes") {
            val equipped = book["friction.batch"] == "yes"
            OutlinedButton(onClick = { book.put("friction.batch", if (equipped) "" else "yes") },
                modifier = Modifier.fillMaxWidth()) { Text(if (equipped) "拆下批次檢核模組" else "掛載批次檢核模組") }
            if (equipped) {
                val checks = FieldMission.WINDOWS.map(FieldMission::netWindow)
                Text("逐窗淨額  " + checks.joinToString("  /  ") { if (it > 0) "+$it" else it.toString() } + " 點",
                    color = Mint, fontFamily = FontFamily.Monospace)
            }
        }
        Button(onClick = {
            if (cite != null && hypothesis != null && pick != null) {
                val win = mission.resolve(cite, hypothesis == 0, pick).cleared()
                val record = "$cite|$hypothesis|$pick"
                if (win) book.putAll("$id.result" to record, "$id.cleared" to "yes") else book.put("$id.result", record)
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                replayCount++
            }
        }, enabled = cite != null && hypothesis != null && pick != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (kv) "部署並測量容量" else "執行三窗撮合")
        }
    })
}

@Composable
private fun FieldOrders(mission: FieldMission, pick: Int?, choose: (Int) -> Unit) {
    val kv = mission == FieldMission.KV
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        mission.choices.forEachIndexed { i, label ->
            val active = pick == i
            Surface(onClick = { choose(i) }, modifier = Modifier.weight(1f).semantics { selected = active },
                color = if (active) MaterialTheme.colorScheme.primaryContainer else Panel,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Mint else Line),
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 5.dp)) {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(29.dp)) {
                        val count = if (kv) i + 2 else listOf(3, 1, 0)[i]
                        val slots = if (kv) 4 else 3
                        val pitch = size.width / slots
                        for (slot in 0 until slots) {
                            val color = if (slot < count) (if (kv) Mint else Amber) else Line.copy(alpha = .45f)
                            val lift = (slot % 2) * 3.dp.toPx()
                            drawRect(color, Offset(slot * pitch, 4.dp.toPx() + lift),
                                Size(pitch*.72f, size.height*.56f))
                            drawRect(color, Offset(slot * pitch + pitch*.12f, size.height*.72f + lift),
                                Size(pitch*.48f, 2.dp.toPx()))
                        }
                    }
                    Text(label, color = Paper, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FieldBoard(mission: FieldMission, lanes: Int) {
    Canvas(Modifier.fillMaxWidth().height(106.dp).background(Ink)) {
        val w = size.width
        val h = size.height
        for (i in 1..5) drawLine(Line.copy(alpha = .62f), Offset(0f, i*h/6), Offset(w, i*h/6), 1.dp.toPx())
        if (mission == FieldMission.KV) {
            // Four cache pages, each representing one live request; the fourth breaches the budget.
            for (i in 0 until 4) {
                val x = w * (.06f + .235f * i); val rw = w * .17f
                val tone = when { i >= lanes -> Line; i >= 3 -> Coral; else -> Mint }
                for (level in 0 until 4) {
                    val y = h * (.80f - level * .13f)
                    val bank = Path().apply {
                        moveTo(x, y); lineTo(x + rw*.24f, y-h*.13f); lineTo(x+rw,y-h*.13f)
                        lineTo(x+rw*.76f,y); close()
                    }
                    drawPath(bank, tone.copy(alpha = if (i < lanes) .85f else .30f))
                    drawLine(tone, Offset(x,y+h*.027f), Offset(x+rw*.76f,y+h*.027f), 1.dp.toPx())
                }
            }
        } else {
            val scale = h / 60f
            for ((i, gross) in FieldMission.WINDOWS.withIndex()) {
                val x = w * (.11f + .31f*i); val height = scale*gross
                drawRect(if (gross > FieldMission.ROUND_TRIP_BP) Mint else Amber, Offset(x,h-height), Size(w*.16f,height))
            }
            drawLine(Coral, Offset(0f,h-scale*FieldMission.ROUND_TRIP_BP), Offset(w,h-scale*FieldMission.ROUND_TRIP_BP), 2.dp.toPx())
        }
    }
}
