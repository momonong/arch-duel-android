package me.momonong.archduel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.LessonStep
import me.momonong.archduel.engine.ModelLesson as A
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ModelLab(step: LessonStep, revealed: Boolean, onReady: (Boolean) -> Unit) {
    val d = step.data
    Column(Modifier.fillMaxWidth().background(Ink, MaterialTheme.shapes.medium).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        when (step.scene) {
            A.TRACE -> Trace(d[0], d[1], revealed, onReady)
            A.FLOW -> Visibility(d[0] == 1, revealed)
            A.BLOCK -> Decoder(d[0] == 1, revealed)
            A.MIX -> Mix(d, revealed)
            A.GRID -> Grid(d[0], d[1], d[2] == 1, revealed)
            A.ROTARY -> Rotation(d, revealed)
        }
    }
}

@Composable
private fun Note(text: String, color: Color = Muted) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun Tile(text: String, modifier: Modifier, active: Boolean = false,
                 description: String = text, tap: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    Box(modifier.heightIn(min = 48.dp)
        .background(if (active) Mint else Panel, shape).border(1.dp, if (active) Mint else Line, shape)
        .semantics { contentDescription = description; selected = active }.clickable(role = Role.Button, onClick = tap)
        .padding(2.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = if (active) Panel else Paper,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Strip(labels: List<String>, selected: Int, choose: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, text -> Tile(text, Modifier.weight(1f), selected == i) { choose(i) } }
    }
}

@Composable
private fun Trace(item: Int, original: Int, revealed: Boolean, onReady: (Boolean) -> Unit) {
    var outcome by rememberSaveable { mutableIntStateOf(original) }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(1) }
    val answer = A.record(item, outcome, 3)
    Note("查詢　" + A.query(item), Paper)
    if (revealed) {
        Strip(listOf("漏選", "截斷", "誤用", "正確", "漏檢"), outcome) { outcome = it; count = 1 }
    }
    var compared by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(compared, revealed) { onReady(compared || revealed) }
    Note(if (compared || revealed) "切換站名，找出附錄最後出現在哪裡。" else "先看檢索結果，再點「③ 輸入」比對模型收到的文字。")
    Strip(listOf("① 檢索", "② 選文", "③ 輸入", "④ 輸出"), stage) { stage = it; count = 1; if (it == 2) compared = true }
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val dx = size.width / 4
        val start = Offset(dx * .5f, center.y)
        val end = start + Offset(dx * stage, 0f)
        drawLine(Line, start, start + Offset(dx * 3, 0f), 2.dp.toPx())
        drawLine(Mint, start, end, 3.dp.toPx())
        for (i in 0..3) {
            val p = start + Offset(dx * i, 0f)
            drawCircle(if (i <= stage) Mint else Line, 4.dp.toPx(), p)
            if (i == stage) drawLine(Mint, p, Offset(p.x, size.height), 3.dp.toPx())
        }
    }
    val labels = listOf("找回的原文", "裁切前的選文", "實際送入的文字", "逐字回放")
    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.small).padding(10.dp)) {
        Note(labels[stage], Amber)
        if (stage != 3) Note(A.record(item, outcome, stage), Paper)
        else {
            Note(answer.take(count) + if (count < answer.length) "▍" else "", Paper)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(if (count >= answer.length) "從頭看" else "下一字", Modifier.weight(1f)) {
                    count = if (count >= answer.length) 1 else count + 1
                }
                Tile("顯示全句", Modifier.weight(1f)) { count = answer.length }
            }
        }
    }
}

private val tokens = listOf("交換生", "須", "另送", "審")

@Composable
private fun Visibility(exam: Boolean, revealed: Boolean) {
    var mode by rememberSaveable(revealed) { mutableIntStateOf(if (revealed && !exam) 1 else 0) }
    var position by rememberSaveable(revealed) { mutableIntStateOf(1) }
    val cross = mode == 2
    val showLabels = revealed || !exam
    Note("點下排切換讀取位置，線條連到可讀的來源。")
    if (exam || revealed) Strip(if (showLabels) listOf("雙向編碼", "因果解碼", "編碼＋解碼")
        else listOf("路徑甲", "路徑乙", "路徑丙"), mode) { mode = it }
    Note(if (cross) "已編碼的附錄" else "附錄中的位置", Amber)
    Row {
        tokens.forEachIndexed { i, token ->
            Text(token, Modifier.weight(1f), textAlign = TextAlign.Center, color = if (mode == 1 && i > position) Coral else Paper)
        }
    }
    val sources = tokens.indices.filter { mode != 1 || A.visible(position + 1, it + 1) }
    Wires(4, position, sources)
    Strip(if (cross) listOf("起始", "要", "另行", "送審") else tokens, position) { position = it }
    Note((if (cross) "答案位置讀取已編碼的來源" else "第 ${position + 1} 格可讀") +
        "　" + sources.joinToString("、") { tokens[it] }, Mint)
    if (cross) Note("上圖只畫交叉注意力。答案內部仍有因果遮罩。")
}

@Composable
private fun Wires(n: Int, target: Int, sources: List<Int>) {
    Canvas(Modifier.fillMaxWidth().height(38.dp)) {
        val dx = size.width / n
        val bottom = Offset(dx * (target + .5f), size.height - 3.dp.toPx())
        sources.forEach {
            val top = Offset(dx * (it + .5f), 3.dp.toPx())
            drawLine(Mint, top, bottom, 2.dp.toPx())
            drawCircle(Amber, 3.dp.toPx(), top)
        }
        drawCircle(Mint, 3.dp.toPx(), bottom)
    }
}

@Composable
private fun Decoder(exam: Boolean, revealed: Boolean) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableIntStateOf(2) }
    val labels = listOf("切詞", "嵌入", "正規化", "投影", "注意力", "殘差①", "正規化", "前饋", "殘差②", "詞表")
    val detail = listOf("將原文切成可處理的小片段。", "每格查表取得一排數字，記作 x。",
        "在第 1 條分支中，先調整這一格的數值尺度。", "同一格投影成提問 Q、比對用的 K、內容 V。",
        "Q 與可見的 K 比對，再依權重收集 V，合併各頭並投影。",
        "把注意力分支的結果加回 x，得到 y。", "在第 2 條分支中，先調整 y 的尺度。",
        "小網路在每一格內改寫特徵。", "把前饋分支的結果加回 y。", "疊完所有區塊再正規化，投影出各候選 token 的分數。")
    Note("點流程站與下排文字，追蹤一格的來源。")
    labels.chunked(5).forEachIndexed { r, group ->
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            group.forEachIndexed { c, label ->
                val i = r * 5 + c
                Tile("${i + 1}\n$label", Modifier.weight(1f), stage == i) { stage = i }
            }
        }
    }
    val reads = if (stage == 4) (0..target).toList() else listOf(target)
    Row { tokens.forEach { Text(it, Modifier.weight(1f), color = Amber, textAlign = TextAlign.Center) } }
    Wires(4, target, reads)
    Strip(tokens, target) { target = it }
    if (!exam || revealed) Note(detail[stage], Mint)
    else Note("本步直接讀取第 " + reads.joinToString("、") { "${it + 1}" } + " 格。")
}

@Composable
private fun Mix(d: IntArray, revealed: Boolean) {
    val a = d[0]
    // Show the original pair first. Once submitted, apply exactly the change in the prompt.
    val change = if (revealed) d[3] else A.BASE
    var b by rememberSaveable(revealed) {
        mutableIntStateOf(when (change) {
            A.RAISE -> d[1] + 4
            A.EQUALIZE -> a
            else -> d[1]
        })
    }
    var masked by rememberSaveable(revealed) { mutableStateOf(d[2] == 1 || change == A.HIDE) }
    var highlighted by rememberSaveable { mutableIntStateOf(0) }
    val w = A.secondWeight(masked)
    val show = revealed || d[4] == 1
    Note(if (revealed) "點附錄開關遮罩，點下方的 V 改值。" else "點原文格，沿線查看它的 V。")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Tile("一般辦法\n分數 0　V = $a", Modifier.weight(1f), highlighted == 0) { highlighted = 0 }
        Tile("附錄\n" + (if (masked) "遮住" else "分數 0") + "　V = $b", Modifier.weight(1f), highlighted == 1) {
            highlighted = 1
            if (revealed) masked = !masked
        }
    }
    Canvas(Modifier.fillMaxWidth().height(36.dp)) {
        listOf(1 - w, w).forEachIndexed { i, weight ->
            if (weight > 0) drawLine(if (highlighted == i) Mint else Amber, Offset(size.width * (.25f + .5f * i), 0f),
                Offset(center.x, size.height), (if (show) (weight * 9).toFloat() else 3f).dp.toPx())
        }
    }
    if (show) Note("${((1 - w) * 100).toInt()}% × $a ＋ ${(w * 100).toInt()}% × $b ＝ ${A.blend(a, b, masked)}", Mint)
    else Note(if (highlighted == 0) "一般辦法送來 $a" else if (masked) "附錄目前被遮住" else "附錄送來 $b", Mint)
    if (revealed) {
        val values = listOf(d[1], d[1] + 4, a)
        Strip(values.map { "V = $it" }, values.indexOf(b)) { b = values[it] }
    }
}

@Composable
private fun Grid(n: Int, initialRow: Int, exam: Boolean, revealed: Boolean) {
    var row by rememberSaveable { mutableIntStateOf(initialRow) }
    var col by rememberSaveable { mutableIntStateOf(1) }
    var masked by rememberSaveable { mutableStateOf(true) }
    val labels = (1..n).map { it.toString() }
    if (exam && !revealed) {
        Note("點一個 token，拆開它的 6 個數。")
        Strip(labels.map { "第 $it 格" }, row - 1) { row = it + 1 }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(6) {
                Text("x$row·${it + 1}", Modifier.weight(1f).background(if (it < 3) Mint else Amber).padding(vertical = 6.dp),
                    color = Panel, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
        }
        Note("第 $row 格　左 3 個交給頭一，右 3 個交給頭二。")
        return
    }
    Note("上方是來源 K，左邊是提問 Q。點一格查看兩者。")
    if (revealed) Strip(listOf("因果遮罩", "全部可見"), if (masked) 0 else 1) { masked = it == 0 }
    Row {
        Text("Q / K", Modifier.width(36.dp), style = MaterialTheme.typography.labelSmall, color = Muted)
        labels.forEach { Text(it, Modifier.weight(1f), color = Amber, textAlign = TextAlign.Center) }
    }
    for (r in 1..n) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$r", Modifier.width(34.dp), color = if (r == row) Mint else Muted, textAlign = TextAlign.Center)
            for (c in 1..n) {
                val known = revealed || r != initialRow
                val open = !masked || A.visible(r, c)
                val symbol = if (!known) "?" else if (open) "●" else "×"
                val state = if (!known) "待預測" else if (open) "可讀" else "遮住"
                Tile(symbol, Modifier.weight(1f), row == r && col == c, description = "提問 $r 來源 $c $state") {
                    row = r
                    col = c
                }
            }
        }
    }
    val message = when {
        !revealed && row == initialRow -> "先預測這一行"
        !masked || A.visible(row, col) -> "可讀"
        else -> "未來位置，遮住"
    }
    Note("Q$row → K$col　$message　　● 可讀　× 遮住", Mint)
}

@Composable
private fun Rotation(d: IntArray, revealed: Boolean) {
    var q by rememberSaveable(revealed) { mutableIntStateOf(if (revealed) d[2] else d[0]) }
    var k by rememberSaveable(revealed) { mutableIntStateOf(if (revealed) d[3] else d[1]) }
    var focusQ by rememberSaveable { mutableStateOf(true) }
    Note(if (revealed) "選 Q 或 K，再點格子移動箭頭。" else "點 Q 或 K 查看角度。")
    val angleQ = A.angle(q)
    val angleK = A.angle(k)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.weight(1f).height(120.dp).clickable { focusQ = !focusQ }) {
            val radius = size.minDimension * .41f
            drawCircle(Panel, radius)
            drawCircle(Line, radius, style = Stroke(1.dp.toPx()))
            fun point(angle: Int, distance: Float): Offset {
                val rad = Math.toRadians(angle.toDouble())
                return center + Offset(cos(rad).toFloat(), -sin(rad).toFloat()) * distance
            }
            for (angle in 0 until 360 step 30) {
                drawLine(Line, point(angle, radius * .91f), point(angle, radius), 1.dp.toPx())
            }
            fun arrow(angle: Int, color: Color, focused: Boolean) {
                val tip = point(angle, radius * .94f)
                val width = if (focused) 4.dp.toPx() else 2.dp.toPx()
                drawLine(color, center, tip, width, StrokeCap.Round)
                for (a in listOf(angle - 145, angle + 145)) {
                    drawLine(color, tip, tip + (point(a, radius * .19f) - center), width, StrokeCap.Round)
                }
            }
            arrow(angleQ, Mint, focusQ)
            arrow(angleK, Amber, !focusQ)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("Q　第 $q 格", Modifier.fillMaxWidth(), focusQ) { focusQ = true }
            Tile("K　第 $k 格", Modifier.fillMaxWidth(), !focusQ) { focusQ = false }
        }
    }
    Note(if (focusQ) "綠色 Q　$angleQ°" else "棕色 K　$angleK°", if (focusQ) Mint else Amber)
    if (revealed) {
        val pos = if (focusQ) q else k
        Strip((1..4).map { "第 $it 格" }, pos - 1) { if (focusQ) q = it + 1 else k = it + 1 }
        Note("夾角 ${abs(angleQ - angleK)}°　內積 " + String.format(Locale.ROOT, "%.3f", A.dot(q, k)), Paper)
        Note("這裡只看一對分量旋轉後的比對，還沒套遮罩。")
    }
}
