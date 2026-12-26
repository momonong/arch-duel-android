package me.momonong.archduel

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.LessonStep
import me.momonong.archduel.engine.PairLesson

@Composable
internal fun PairLab(step: LessonStep, revealed: Boolean, onReady: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = Ink, border = BorderStroke(1.dp, Line)
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (step.scene) {
                PairLesson.PICK, PairLesson.LOOP -> PairWalk(step, revealed, onReady)
                PairLesson.BUCKET -> BucketWalk(step.data, revealed)
                PairLesson.TABLE, PairLesson.ALL, PairLesson.STREAM, PairLesson.TESTS, PairLesson.SET ->
                    LookupWalk(step, revealed)
                else -> error("Unknown pair scene ${step.scene}")
            }
        }
    }
}

@Composable
private fun PairLabel(label: String, color: Color = Paper) {
    Text(label, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun PairReadout(message: String, color: Color = Mint) {
    Text(
        message, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.small)
            .padding(9.dp).semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/** The two coloured tabs and the bridge refer to positions, even for equal values. */
@Composable
private fun NumberTiles(
    data: IntArray, first: Int = 0, second: Int = 0, past: Int = 0,
    pick: ((Int) -> Unit)? = null
) {
    val n = data.lastIndex
    if (n == 0) {
        PairReadout("空清單　尚未收到票號", Muted)
        return
    }
    val linked = first != 0 && second != 0 && first != second
    Canvas(Modifier.fillMaxWidth().height(13.dp)) {
        fun center(i: Int) = size.width * (i - .5f) / n
        if (linked) {
            val path = Path().apply {
                moveTo(center(first), size.height)
                lineTo(center(first), 3.dp.toPx())
                lineTo(center(second), 3.dp.toPx())
                lineTo(center(second), size.height)
            }
            drawPath(path, Amber, style = Stroke(2.dp.toPx()))
        } else if (first != 0) {
            drawCircle(Mint, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(center(first), size.height / 2))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        for (i in 1..n) {
            val active = i == first || i == second
            val fill by animateColorAsState(
                when {
                    i == first -> Mint
                    i == second -> Amber
                    i <= past -> PanelRaised
                    else -> Panel
                }, label = "pair tile"
            )
            val label = when {
                i == first -> if (linked) "先選位置" else "目前位置"
                i == second -> "後選位置"
                i <= past -> "已讀"
                else -> "位置"
            }
            val fg = if (active) Panel else Paper
            val modifier = Modifier.weight(1f).padding(horizontal = 1.dp)
                .semantics { contentDescription = "$label $i，數值 ${data[i]}" }
            val tile: @Composable () -> Unit = {
                Column(
                    Modifier.heightIn(min = 58.dp).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("#$i", color = fg, style = MaterialTheme.typography.labelMedium)
                    Text("${data[i]}", color = fg, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                }
            }
            if (pick == null) {
                Surface(modifier, MaterialTheme.shapes.medium, fill, content = tile)
            } else {
                Surface(onClick = { pick(i) }, modifier = modifier,
                    shape = MaterialTheme.shapes.medium, color = fill, content = tile)
            }
        }
    }
}

@Composable
private fun PairControls(
    position: Int, end: Int, next: String, setPosition: (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { setPosition(0) }, modifier = Modifier.weight(1f), enabled = position > 0,
            contentPadding = PaddingValues(4.dp)) { Text("重走") }
        OutlinedButton(onClick = { setPosition(position - 1) }, modifier = Modifier.weight(1f), enabled = position > 0,
            contentPadding = PaddingValues(6.dp)) { Text("退一步") }
        Button(onClick = { setPosition(position + 1) }, enabled = position < end,
            contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
            Text(if (position < end) next else "走完了")
        }
    }
}

@Composable
private fun PairWalk(step: LessonStep, revealed: Boolean, onReady: (Boolean) -> Unit) {
    val data = step.data
    val loop = step.scene == PairLesson.LOOP
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var first by rememberSaveable { mutableIntStateOf(0) }
    var second by rememberSaveable { mutableIntStateOf(0) }
    val pair = if (loop) PairLesson.pairAt(data.lastIndex, offset) else intArrayOf(first, second)
    val a = pair[0]
    val b = pair[1]
    if (!loop) LaunchedEffect(a, b, revealed) { onReady(revealed || (a != b && b != 0)) }
    PairLabel("目標和 ${data[0]}　" + if (loop) "左格 #$a　右格 #$b" else "點兩格試配")
    if (loop) {
        NumberTiles(data, a, b)
        PairControls(offset, PairLesson.pairCount(data.lastIndex) - 1, "下一對") { offset = it }
        if (revealed) {
            for (left in 1 until data.lastIndex) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (right in 2..data.lastIndex) {
                        val cell = Modifier.weight(1f)
                        if (right <= left) {
                            Spacer(cell)
                        } else {
                            val current = a == left && b == right
                            val checked = left < a || (left == a && right <= b)
                            Box(cell.background(if (current) Mint else if (checked) PanelRaised else Panel,
                                MaterialTheme.shapes.small).padding(vertical = 3.dp),
                                contentAlignment = Alignment.Center) {
                                PairLabel("$left · $right", if (current) Panel else Paper)
                            }
                        }
                    }
                }
            }
        }
    } else {
        NumberTiles(data, a, b) { pos ->
            if (first == 0 || second != 0) {
                first = pos
                second = 0
            } else second = pos
        }
    }
    when {
        a == 0 -> PairReadout("先選一格。上面是格號，下面是數值。")
        b == 0 -> PairReadout("已選 #$a，接著選搭檔。")
        a == b -> PairReadout("兩次都點了 #$a。再點一格可重新開始。", Coral)
        else -> {
            val total = PairLesson.sum(data, a, b)
            val result = when {
                !revealed -> "？"
                total == data[0] -> "$total 符合目標"
                else -> "$total 不符合目標"
            }
            val counter = if (loop && revealed) "第 ${offset + 1} 對　" else "#$a 和 #$b　"
            PairReadout("$counter${data[a]} ＋ ${data[b]} ＝ $result",
                if (revealed && total != data[0]) Amber else Mint)
        }
    }
}

@Composable
private fun LookupWalk(step: LessonStep, revealed: Boolean) {
    val samples = step.scene == PairLesson.TESTS
    val stream = step.scene == PairLesson.STREAM || samples
    var sample by rememberSaveable { mutableIntStateOf(0) }
    var read by rememberSaveable { mutableIntStateOf(0) }
    var writeFirst by rememberSaveable { mutableStateOf(false) }
    val data = if (samples) PairLesson.tickets(sample) else step.data
    val trace = if (revealed) PairLesson.trace(data, read, stream, writeFirst) else null
    if (samples) {
        PairLabel("挑一組票號，從空清單開始試")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("空", "單筆", "隔筆", "連續").forEachIndexed { index, label ->
                FilterChip(selected = sample == index, modifier = Modifier.weight(1f),
                    onClick = { sample = index; read = 0 }, label = { Text(label) })
            }
        }
    }
    PairLabel((if (stream) "票號" else "目標和 ${data[0]}") + "　已讀 $read / ${data.lastIndex}" +
        if (data.lastIndex > 0) "　點格可跳讀" else "")
    val hit = if (trace != null && trace.match != read && step.scene != PairLesson.SET) trace.match else 0
    NumberTiles(data, if (hit > 0) hit else read, if (hit > 0) read else 0, read) { read = it }
    if (data.lastIndex > 0) {
        PairControls(read, data.lastIndex, if (stream) "讀下一筆" else "讀下一格") { read = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(!writeFirst, { writeFirst = false }, { Text("先查再寫") }, modifier = Modifier.weight(1f))
            FilterChip(writeFirst, { writeFirst = true }, { Text("先寫再查") }, modifier = Modifier.weight(1f))
        }
    }
    if (trace == null) {
        val available = if (writeFirst) read else read - 1
        PairReadout(when {
            read == 0 -> "預測每一步會發生什麼，作答後可查對紀錄。"
            else -> "查詢時已寫過　" + if (available == 0) "空表"
                else (1..available).joinToString("　") { "#$it · ${data[it]}" }
        }, Muted)
        return
    }
    val self = read > 0 && trace.match == read
    val report = when {
        read == 0 -> if (stream) "尚未收票，沒有重複。" else "空表，還沒有搭檔。"
        self -> "查 ${trace.key} 命中剛寫的 #$read，誤把自己算進去了。"
        stream -> (if (trace.match == 0) "這筆是新號。" else "這筆曾在 #${trace.match} 出現。") +
            when {
                writeFirst -> "記號在首筆就誤亮了。"
                trace.firstRepeat == 0 -> "至今沒有重複。"
                else -> "從第 ${trace.firstRepeat} 筆起，曾重複。"
            }
        step.scene == PairLesson.SET -> "查 ${trace.key}　" + if (trace.match == 0) "沒見過" else "見過"
        else -> "${data[0]} − ${data[read]} ＝ ${trace.key}　" +
            if (trace.match == 0) "查無搭檔" else "找到 #${trace.match}"
    }
    PairReadout(report, if (self || (stream && writeFirst && read > 0)) Coral else Mint)
    if (stream || step.scene == PairLesson.SET) {
        PairLabel((if (stream) "已見票號" else "已見數值") + "　{ ${trace.seen.keys.joinToString("、")} }")
    } else {
        PairLabel("寫入後的表　值 → 位置")
        if (read == 0) PairLabel("空表", Muted)
        for ((value, positions) in trace.seen) {
            val saved = if (step.scene == PairLesson.ALL) positions else positions.take(1)
            val match = value == trace.key
            Row(Modifier.fillMaxWidth().background(if (match) PanelRaised else Panel,
                MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 4.dp)) {
                PairLabel("$value　→　" + saved.joinToString("、") { "#$it" })
            }
        }
        if (step.scene == PairLesson.ALL) {
            PairReadout("列出 ${trace.pairs.size} 對　" + trace.pairs.joinToString("") +
                if (writeFirst) "　左右同格要剔除" else "", if (writeFirst) Coral else Mint)
        }
    }
}

@Composable
private fun BucketWalk(data: IntArray, revealed: Boolean) {
    var read by rememberSaveable { mutableIntStateOf(0) }
    var crowded by rememberSaveable { mutableStateOf(false) }
    val buckets = PairLesson.Buckets(data, read, crowded)
    PairLabel("逐格放入桶子　$read / ${data.lastIndex}")
    NumberTiles(data, read, past = read) { read = it }
    PairControls(read, data.lastIndex, "放下一格") { read = it }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(!crowded, { crowded = false }, { Text("分散到各桶") }, modifier = Modifier.weight(1f))
        FilterChip(crowded, { crowded = true }, { Text("擠進同一桶") }, modifier = Modifier.weight(1f))
    }
    buckets.positions.forEachIndexed { index, positions ->
        Row(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PairLabel("桶 ${index + 1}", Muted)
            for (pos in positions) {
                Box(Modifier.weight(1f).background(if (read == pos) Mint else PanelRaised, MaterialTheme.shapes.small)
                    .padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
                    PairLabel("${data[pos]}", if (read == pos) Panel else Paper)
                }
            }
            if (positions.isEmpty()) PairLabel("空", Muted)
        }
    }
    if (revealed) {
        PairReadout("確認新值沒出現過　這次比 ${buckets.last} 次，累計 ${buckets.total} 次。另有 $read 次放入。")
    }
}
