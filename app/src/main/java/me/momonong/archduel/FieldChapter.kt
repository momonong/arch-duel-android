package me.momonong.archduel

import me.momonong.archduel.engine.MissionBrief

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
    val report = result != null && book["$id.mode"] !in listOf("retry", "choose")
    val choose = !report && cite != null && book["$id.mode"] == "choose"
    val current = if (report) 2 else if (choose) 1 else 0
    fun mode(value: String) = book.put("$id.mode", value)
    androidx.activity.compose.BackHandler(enabled = choose) { mode("retry") }
    key(current) {
        QuestLayout(split, if (kv) "6.2　KV Cache 容量戰" else "M3.1　換手成本戰", exit,
            if (kv) "AI" else "投資", scene = {
            Journey(current)
            Text(mission.objective, fontWeight = FontWeight.Bold)
            FieldBoard(mission, if (kv) (pick ?: 2) + 2 else 0)
            Text(if (kv) "${if (pick == null) "原配置" else "試算"}　${FieldMission.kvMiB((pick ?: 2) + 2)} / ${FieldMission.KV_BUDGET_MIB} MiB"
                else "毛利　A 12　 B 48　 C 14 bp\n紅線是買賣合計 ${FieldMission.ROUND_TRIP_BP} bp",
                color = accent, fontWeight = FontWeight.Bold)
            if (choose) Lesson("已選紀錄", if (cite == 0) mission.clueA else mission.clueB)
            if (report) {
                Text(if (result.cleared()) "任務完成" else "還沒達標", color = if (result.cleared()) Mint else Coral,
                    style = MaterialTheme.typography.titleLarge)
                Lesson(result.readout(), result.detail())
            }
        }, play = {
            when {
                report -> {
                    Text("本次判讀　" + if (hypothesis == 0) mission.supported else mission.distractor)
                    if (pick != null) Text("採用　" + mission.choices[pick])
                    Lesson(if (kv) "一次能開幾路？" else "再算一遍",
                        if (kv) "先算一路需要 ${FieldMission.kvMiB(1)} MiB，再把容量除以每路的用量。算力有餘也可能先用完記憶體。"
                        else "每窗都要扣買入和賣出兩側的費用。A、B、C 淨額依序是 " +
                            FieldMission.WINDOWS.joinToString("、") { FieldMission.netWindow(it).toString() } + " 點。")
                    if (kv && result.cleared()) Text("已取得批次檢核模組，可帶進換手成本戰。", color = Mint)
                    if (result.cleared()) TextButton({ mode("retry") }) { Text("換配置重試") }
                }
                choose -> {
                    Text(mission.question, fontWeight = FontWeight.Bold)
                    listOf(mission.supported, mission.distractor).forEachIndexed { i, label ->
                        CaseChoice(label, hypothesis == i) { book.put("$id.hypothesis", i.toString()) }
                    }
                    Text("選擇${mission.slot}", color = accent, fontWeight = FontWeight.Bold)
                    FieldOrders(mission, pick) { book.put("$id.pick", it.toString()) }
                    if (!kv && book["kv.cleared"] == "yes") {
                        val equipped = book["friction.batch"] == "yes"
                        OutlinedButton({ book.put("friction.batch", if (equipped) "" else "yes") }) {
                            Text(if (equipped) "拆下批次檢核模組" else "掛載批次檢核模組")
                        }
                        if (equipped) Text("三窗淨額　" + FieldMission.WINDOWS.joinToString(" / ") { FieldMission.netWindow(it).toString() })
                    }
                }
                else -> {
                    Text("讀兩份紀錄，點一份帶去判斷", fontWeight = FontWeight.Bold)
                    listOf(mission.sourceA to mission.clueA, mission.sourceB to mission.clueB).forEachIndexed { i, (source, clue) ->
                        CaseChoice("$source｜$clue", cite == i) { book.put("$id.citation", i.toString()) }
                    }
                    Text(if (kv) "容量是能存多少，算力是算得多快。找出哪一項先到頂。"
                        else "小心，單邊成本要算兩次。試著讓每一筆淨額都大於零。", color = Muted)
                }
            }
        }, footer = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (choose) TextButton({ mode("retry") }) { Text("回調查") }
                Button({
                    when {
                        report -> if (result.cleared()) advance() else mode("retry")
                        !choose -> mode("choose")
                        hypothesis != null && pick != null -> {
                            val win = mission.resolve(cite, hypothesis == 0, pick).cleared()
                            book.putAll("$id.result" to "$cite|$hypothesis|$pick", "$id.mode" to "report",
                                "$id.cleared" to if (win) "yes" else book["$id.cleared"])
                            haptic.performHapticFeedback(if (win) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
                        }
                    }
                }, Modifier.weight(1f).heightIn(min = 50.dp),
                    enabled = report || (cite != null && (!choose || hypothesis != null && pick != null))) {
                    Text(when {
                        report && !result.cleared() -> "回到調查・重試"
                        report -> if (kv) "回到 AI 大廳" else "下一站・倒流的獲利"
                        cite == null -> "先點一份紀錄"
                        !choose -> "帶著紀錄做決策"
                        hypothesis == null -> "選擇你的判讀"
                        pick == null -> "選擇${mission.slot}"
                        else -> if (kv) "部署並測量容量" else "執行三窗撮合"
                    })
                }
            }
        })
    }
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
