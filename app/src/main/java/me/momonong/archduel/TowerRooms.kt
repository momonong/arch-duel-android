package me.momonong.archduel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.momonong.archduel.engine.TowerTrial
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.log10

private fun Number.grouped() = NumberFormat.getIntegerInstance(Locale.US).format(this)

@Composable
internal fun ChestRoom(run: TowerTrial, update: (TowerTrial) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("體力　${run.energy()} / 5", Modifier.weight(1f), color = Mint, fontWeight = FontWeight.Bold)
        repeat(5) {
            Spacer(Modifier.width(20.dp).height(12.dp)
                .background(if (it < run.energy()) Mint else PanelRaised, MaterialTheme.shapes.small))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(5) { index ->
            val opened = run.order().contains(index.toString())
            val found = opened && run.key() == index
            val status = when {
                found -> "找到鑰匙"
                opened -> "空箱"
                else -> "未開啟"
            }
            Surface(onClick = { update(run.open(index)) }, enabled = !run.solved() && !opened,
                modifier = Modifier.weight(1f).heightIn(min = 80.dp).semantics {
                    contentDescription = "寶箱 $index，$status"
                }, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, if (found) Mint else Line),
                color = if (found) Mint else if (opened) PanelRaised else Panel) {
                Column(Modifier.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChestArt(opened, found, Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(38.dp))
                    Text(if (opened && !found) "空" else index.toString(), color = if (found) Panel else Paper)
                }
            }
        }
    }
    val order = run.order()
    if (order.isNotEmpty()) {
        Text("開箱順序　" + order.toList().joinToString(" → "), color = Muted)
    }
    if (run.solved()) {
        val comment = if ("01234".startsWith(order)) "你從左邊一路查了 ${order.length} 箱。" else
            "這次你用了 ${order.length} 次。若交給守衛，他能從最左邊開始，依序查到第 ${run.key() + 1} 箱。"
        Lesson("線性搜尋　Linear Search", "$comment\n逐一檢查，找到就停，沒找到就查到最後。這套能重複執行的步驟就叫演算法。")
    } else if (order.isEmpty()) {
        Text("箱子從 0 開始編號。想省下體力，就別開同一箱兩次。", color = Muted)
    } else {
        Text("第 ${order.last()} 號是空箱。再挑一個沒開過的寶箱。", color = Amber,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun HallRoom(run: TowerTrial, update: (TowerTrial) -> Unit) {
    val count = run.hallSize()
    var frame by rememberSaveable { mutableIntStateOf(0) }
    val checked = run.visibleChecks(frame)
    var running by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) {
            while (frame < count) {
                delay(32)
                frame++
            }
            running = false
        }
    }
    Surface(color = TowerNight, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("已檢查 $checked / $count 箱", color = Panel, fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                val columns = 10
                val w = size.width / columns
                val h = size.height / (count / columns)
                repeat(count) { i ->
                    val color = when {
                        i >= checked -> Color(0xFF566984)
                        i == count - 1 -> Torch
                        else -> Color(0xFF77D8B5)
                    }
                    drawRect(color, Offset(w * (i % columns), h * (i / columns)), Size(w * .86f, h * .74f))
                }
            }
        }
    }
    if (run.solved()) {
        Lesson("時間複雜度　O(n)", "n 代表箱子數量。5 箱最多查 5 次，${count} 箱最多查 ${count} 次。箱子多十倍，最壞的檢查次數也多十倍。Big O 描述的是工作量隨資料規模成長的速度。")
    } else if (running) {
        TowerAction("快轉到最後一箱") { frame = count; running = false }
    } else {
        if (checked == count) Text("找到鑰匙！最後的金色格子是第 $count 箱。", color = Mint)
        Text("這一趟最多要花幾點體力？", fontWeight = FontWeight.Bold)
        Answers(run, listOf(10, count, count / 2).map { it.toString() to "$it 點" },
            "每開一箱花 1 點。從第一箱查到最後一箱，途中沒有跳過任何一箱。", update)
        TextButton({ frame = 0; running = true }) {
            Text(if (checked == 0) "我不知道，帶我看一次" else "再看一次搜尋")
        }
    }
}

@Composable
private fun ScalePicker(run: TowerTrial, update: (TowerTrial) -> Unit) {
    val last = TowerTrial.lastScale()
    Text("資料量 n = ${run.size().grouped()}", color = Mint, fontWeight = FontWeight.Bold)
    Slider(value = run.scale().toFloat(), onValueChange = { update(run.resize(kotlin.math.round(it).toInt())) },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "調整資料量" },
        steps = last - 1, valueRange = 0f..last.toFloat())
}

@Composable
private fun RaceLane(label: String, count: Number, tint: Color) {
    // Log scale keeps 1 and 499,999,500,000 visible together. Exact counts are printed alongside.
    val fraction by animateFloatAsState(((1 + log10(count.toDouble())) / 13).toFloat(), label = "工作量")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(count.grouped(), color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).background(PanelRaised)) {
            Spacer(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(tint))
            Canvas(Modifier.matchParentSize()) {
                for (tick in 1..12) {
                    val x = size.width * tick / 13
                    drawLine(Panel, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
            }
        }
    }
}

@Composable
internal fun RaceRoom(run: TowerTrial, update: (TowerTrial) -> Unit) {
    val costs = TowerTrial.counts(run.size())
    ScalePicker(run, update)
    Surface(shape = MaterialTheme.shapes.medium, color = Panel) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RaceLane("傳送師　O(1)", costs.direct(), Mint)
            RaceLane("斥候　O(log n)", costs.binary(), Color(0xFF455CA0))
            RaceLane("劍士　O(n)", costs.linear(), Amber)
            RaceLane("騎士　O(n²)", costs.pairs(), Coral)
            Text("數字是操作次數。長條用對數刻度，每增加一格，次數就乘以十。", color = Muted,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    var show by rememberSaveable { mutableStateOf(false) }
    TextButton({ show = !show }) { Text(if (show) "收起角色說明" else "四個角色各自在做什麼？") }
    if (show) Lesson("四種任務", "傳送師知道位置，直接讀一次。斥候在已排序的資料中每次排除約一半。劍士逐一檢查。騎士把每兩人配成一隊，列出所有不重複的組合。")
    when {
        run.solved() -> Lesson("騎士要列出所有配對", "5 人有 10 對，10 人就有 45 對。每個人有 n − 1 位搭檔，去掉重複後有 n × (n − 1) ÷ 2 對，成長速度是 O(n²)。")
        !run.resized() -> TowerAction("試試 1,000 筆") { update(run.resize(3)) }
        else -> {
            Text("資料量愈來愈大，誰的工作量成長最快？", fontWeight = FontWeight.Bold)
            Answers(run, listOf("binary" to "斥候・每次排除一半", "linear" to "劍士・一個個檢查",
                "pairs" to "騎士・列出每一對搭檔"), "把滑桿推到右邊，比較最後兩列的次數。", update)
        }
    }
}

@Composable
internal fun PackRoom(run: TowerTrial, update: (TowerTrial) -> Unit) {
    val history = run.bags()
    ScalePicker(run, update)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((code, label) in listOf("P" to "只記位置", "A" to "抄下每箱")) {
            val chosen = history.endsWith(code)
            val slots = run.slots(code == "A")
            Surface({ update(run.tryBag(code == "A")) }, Modifier.weight(1f),
                enabled = !run.solved(), color = if (chosen) MaterialTheme.colorScheme.primaryContainer else Panel,
                border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) Mint else Line),
                shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, fontWeight = FontWeight.Bold)
                    Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                        val w = size.width / 5
                        val h = size.height / 3
                        repeat(15) { i ->
                            drawRect(if (history.contains(code) && i < slots) Mint else Line.copy(alpha = .45f),
                                Offset(w * (i % 5), h * (i / 5)), Size(w * .85f, h * .8f))
                        }
                    }
                    Text(if (history.contains(code)) "${slots.grouped()} 格" else "點選試背", color = Mint)
                }
            }
        }
    }
    Text("圖示最多顯示 15 格。上方數量可以調整，觀察兩個背包的變化。", color = Muted,
        style = MaterialTheme.typography.bodySmall)
    when {
        run.solved() -> Lesson("額外空間　Space Complexity", "原本的箱子不計入。只記目前位置，箱子再多都只用 1 格，叫 O(1)。把每箱內容都抄下來，需要 n 格，叫 O(n)。")
        history.length < 2 -> Text(if (history.isEmpty()) "先點任一個背包試背。" else "再試試另一個背包。", color = Amber)
        else -> {
            Text("箱子再多也只多用一格，該帶哪個背包？", fontWeight = FontWeight.Bold)
            Answers(run, listOf("cursor" to "只記目前位置", "log" to "抄下每箱的內容"),
                "調高資料量，看看哪個背包的格數一直沒變。", update)
        }
    }
}
