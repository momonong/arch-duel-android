package me.momonong.archduel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.TowerLog
import me.momonong.archduel.engine.TowerProblem
import me.momonong.archduel.engine.TowerTrial

private const val ROOM = "tower.room"
internal fun CaseBook.log(p: TowerProblem): TowerLog = TowerLog.restore(this["tower.lab.${p.id}"])

@Composable
internal fun TowerScreen(split: PaneSplit?, book: CaseBook, exit: () -> Unit) {
    val trial = TowerTrial.restore(book[TRIAL])
    val legacy = book[TRIAL].isNotBlank() && trial.room() != TowerTrial.Room.CLEAR
    val room = book[ROOM].ifBlank { if (legacy) "0" else "map" }
    val p = TowerProblem.find(room)
    val move: (String) -> Unit = { dest ->
        if (TowerProblem.find(dest) != null || dest == "0")
            book.putAll(ROOM to dest, "tower.last" to dest)
        else book.put(ROOM, dest)
    }
    val map = { move("map") }
    BackHandler(enabled = room != "map", onBack = map)
    key(room) {
        when {
            room == "0" -> GroundFloor(split, book, map) { move(TowerProblem.FIND.id) }
            p != null -> TowerLab(split, p, book.log(p), book, map, move) {
                book.put("tower.lab.${p.id}", it.save())
            }
            else -> TowerMap(split, book, trial, exit, move)
        }
    }
}

@Composable
private fun TowerMap(split: PaneSplit?, book: CaseBook, trial: TowerTrial, exit: () -> Unit, move: (String) -> Unit) {
    val ground = book[PASSED] == "yes" || trial.room() == TowerTrial.Room.CLEAR
    val levels = TowerProblem.values().toList()
    val logs = levels.associateWith { book.log(it) }
    val cracks = levels.count { book["tower.break.${it.id}"].isNotEmpty() }
    val passed = logs.values.count { it.stars() >= 2 }
    val last = TowerProblem.find(book["tower.last"])
    val pending = levels.firstOrNull { logs.getValue(it).stars() < 2 }
    val next = when {
        last != null && !logs.getValue(last).cleared() -> last
        !ground && last == null -> null
        else -> pending ?: last
    }
    val retry = levels.filter { logs.getValue(it).misses() > 0 && logs.getValue(it).stars() < 4 }
        .maxByOrNull { logs.getValue(it).misses() }
    var selected by rememberSaveable { mutableIntStateOf(next?.floor() ?: 1) }
    val destination = if (selected == (next?.floor() ?: 1)) next
        else levels.firstOrNull { it.floor() == selected && logs.getValue(it).stars() < 2 }
            ?: levels.first { it.floor() == selected }
    var journal by rememberSaveable { mutableStateOf(false) }
    val feedback = rememberFeedback()
    QuestLayout(split, "演算法試煉塔", exit, "章節", scene = {
        Box {
            QuestVista(if (selected == 1) Vista.MINES else Vista.STACKS, passed == 10,
                Modifier.fillMaxWidth().height(if (split == null) 117.dp else 170.dp))
            Text(if (selected == 1) "1F　遺失的能量石" else "2F　記憶圖書館",
                Modifier.padding(9.dp).background(TowerNight, MaterialTheme.shapes.small).padding(7.dp),
                style = MaterialTheme.typography.titleMedium, color = Torch, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已突破 $passed / 10　秘印 ${logs.values.count { it.bonus() }} / 2",
                Modifier.weight(1f), color = Mint, fontWeight = FontWeight.Bold)
            TextButton({ journal = !journal }) { Text(if (journal) "回塔圖" else "學習紀錄") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (p in levels) {
                val reached = logs.getValue(p).stars() >= 2
                Spacer(Modifier.weight(1f).height(6.dp).background(if (reached) Mint else PanelRaised))
                if (p == TowerProblem.PAIRS) Spacer(Modifier.width(6.dp))
            }
        }
        if (!journal) {
            Surface({ move("0") }, Modifier.fillMaxWidth(), color = TowerNight, shape = MaterialTheme.shapes.medium) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TowerSky(Modifier.width(88.dp).height(60.dp), ground)
                    Text("0F　" + when {
                        trial.room() == TowerTrial.Room.CLEAR -> "已領徽章・重玩與口說"
                        book[TRIAL].isBlank() -> "第一次玩？跟守衛找鑰匙"
                        else -> "繼續 " + trial.room().title
                    }, Modifier.padding(10.dp), color = Panel)
                }
            }
        } else {
            Lesson("星星是練習紀錄", "一星解對眼前的題目，二星策略通過整組測資，三星通過變化題，四星代表變化題首次無提示答對。口說自行對照，這裡只記錄遊戲內的成果。")
            Text("已找出反例　$cracks / 10", color = Mint, fontWeight = FontWeight.Bold)
            if (retry != null) TowerAction("複習 ${retry.id}・${retry.skill}") { move(retry.id) }
        }
    }, play = {
        if (!journal) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (floor in 1..2) {
                    FilterChip(selected == floor, { selected = floor; feedback(false) }, {
                        Text(if (floor == 1) "1F　陣列" else "2F　雜湊")
                    }, Modifier.weight(1f).heightIn(min = 48.dp))
                }
            }
        }
        levels.filter { journal || it.floor() == selected }.forEach { p ->
            val log = logs.getValue(p)
            val lit = log.stars() >= 2
            val active = destination == p
            Surface({ move(p.id) }, Modifier.fillMaxWidth(), color = if (p.boss()) TowerNight else Panel,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Mint else Line),
                shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(10.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.id, color = if (p.boss()) Torch else Mint, fontWeight = FontWeight.Black)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(p.title + (if (log.bonus()) " ◆" else "") + (if (journal && book["tower.break.${p.id}"].isNotEmpty()) "・反例 ✓" else ""), color = if (p.boss()) Panel else Paper,
                            fontWeight = FontWeight.Bold)
                        Text(if (journal) "${p.skill} · 錯 ${log.misses()} 次" else p.topic,
                            style = MaterialTheme.typography.bodySmall, color = if (p.boss()) Panel else Muted)
                    }
                    Text(when {
                        log.stars() > 0 -> "★".repeat(log.stars())
                        p.boss() -> "首領"
                        active -> "出發"
                        else -> "›"
                    }, color = if (p.boss()) Torch else if (lit) Amber else Mint)
                }
            }
        }
    }, footer = {
        if (!journal) TowerAction(if (destination == null) "進入 0F・冒險者試煉" else "前往 ${destination.id}・${destination.title}") {
            move(destination?.id ?: "0")
        }
    })
}
