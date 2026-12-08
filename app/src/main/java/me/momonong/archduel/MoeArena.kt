package me.momonong.archduel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.momonong.archduel.engine.CaseLibrary
import me.momonong.archduel.engine.MoeCase

private val foundry = Color(0xFF253943)
private val foundryTrack = Color(0xFF49616A)
private val foundryText = Color(0xFFFFEAD0)
private val foundryAlly = Color(0xFF84E3C0)
private val foundryThreat = Color(0xFFFFAB9F)

@Composable
internal fun MoeArena(
    baseline: MoeCase.Metrics,
    replay: MoeCase.Replay?,
    citationId: String,
    onInspect: (String) -> Unit,
) {
    val metrics = replay?.metrics() ?: baseline
    val cleared = replay?.cleared() == true
    val volume0 = metrics.rankAssignments()[0].toFloat() / metrics.assignments()
    val volume1 = metrics.rankAssignments()[1].toFloat() / metrics.assignments()
    val rank0Accent = if (volume0 > volume1 && !cleared) Coral else Mint
    val rank1Accent = if (volume1 > volume0 && !cleared) Coral else Mint
    val kernelCited = citationId == MoeCase.KERNEL_CLUE
    val inspectGpu = { onInspect(MoeCase.KERNEL_CLUE) }
    Surface(Modifier.fillMaxWidth(), shape = CutCornerShape(topEnd = 18.dp), color = Panel,
        border = BorderStroke(1.dp, if (cleared) Mint else Line)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("專家陣列", color = Paper, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
            Text(if (replay == null) "batch‑17 · 事故追蹤" else "batch‑17 · 已重播",
                color = Muted, style = MaterialTheme.typography.labelMedium)

            Box(Modifier.fillMaxWidth().height(136.dp).background(foundry)) {
                MoeRoutes(volume0, volume1, cleared, Modifier.matchParentSize())
                Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    MoeSide("調度隊", "quest", false)
                    MoeSide(if (cleared) "已擊退" else "超時守衛", if (cleared) "subdued" else "monster", !cleared)
                }
                Text("${metrics.latencyUs()} µs  ·  " + when {
                    cleared -> "擊退成功"
                    replay == null -> "批次逾時"
                    else -> "尚未擊退"
                }, color = if (cleared) foundryAlly else foundryThreat,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(7.dp),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MoeNode("GPU0", "${metrics.rankAssignments()[0]} 路", rank0Accent,
                    kernelCited, Modifier.weight(1f), inspectGpu)
                MoeNode("GPU1", "${metrics.rankAssignments()[1]} 路", rank1Accent,
                    kernelCited, Modifier.weight(1f), inspectGpu)
            }
            MoeExpertSlots(metrics.expertAssignments(), inspectGpu)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MoeNode("路由", "${metrics.sampleSize()} token", Amber,
                    citationId == MoeCase.ROUTER_CLUE, Modifier.weight(1f)) { onInspect(MoeCase.ROUTER_CLUE) }
                MoeNode("跨卡", "${metrics.remoteRoutes()} 路", Amber,
                    citationId == MoeCase.LINK_CLUE, Modifier.weight(1f)) { onInspect(MoeCase.LINK_CLUE) }
                MoeNode("顯存", "${metrics.peakVramBytes() / (1024 * 1024)} MiB", Amber,
                    citationId == MoeCase.MEMORY_CLUE, Modifier.weight(1f)) { onInspect(MoeCase.MEMORY_CLUE) }
            }
        }
    }
}

@Composable
private fun MoeSide(name: String, badge: String, enemy: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Surface(shape = CutCornerShape(topEnd = 7.dp), color = Color(0xFFF1D7A6)) {
            PixelBadge(badge, Modifier.padding(4.dp).size(36.dp))
        }
        Text(name, color = if (enemy) foundryThreat else foundryText,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MoeExpertSlots(counts: List<Int>, inspect: () -> Unit) {
    val largest = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
    Text("常駐專家席", color = Paper, style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((expert, count) in counts.withIndex()) {
            val accent = if (count == largest) Coral else Mint
            Surface(onClick = inspect, modifier = Modifier.weight(1f).heightIn(min = 58.dp),
                shape = CutCornerShape(topEnd = 7.dp), color = PanelRaised,
                border = BorderStroke(1.dp, accent.copy(alpha = .6f))) {
                Column(Modifier.padding(horizontal = 5.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("E$expert", color = Paper, style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("$count 路", color = accent, style = MaterialTheme.typography.labelMedium)
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        drawRect(Line.copy(alpha = .42f))
                        drawRect(accent, size = Size(size.width * count / largest, size.height))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoeNode(label: String, value: String, accent: Color, cited: Boolean, modifier: Modifier, inspect: () -> Unit) {
    Surface(
        onClick = inspect,
        modifier = modifier.heightIn(min = 48.dp).semantics {
            role = Role.Button
            if (cited) stateDescription = "已引用"
        },
        shape = MaterialTheme.shapes.small,
        color = if (cited) PanelRaised else Panel,
        border = BorderStroke(1.dp, accent.copy(alpha = if (cited) 1f else 0.58f)),
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(value, color = Paper, style = MaterialTheme.typography.bodySmall)
            }
            Canvas(Modifier.size(8.dp, 12.dp)) {
                val middle = Offset(size.width * .75f, center.y)
                drawLine(accent, Offset(size.width * .22f, size.height * .2f), middle, 1.4.dp.toPx())
                drawLine(accent, middle, Offset(size.width * .22f, size.height * .8f), 1.4.dp.toPx())
            }
        }
    }
}

@Composable
private fun MoeRoutes(volume0: Float, volume1: Float, cleared: Boolean, modifier: Modifier) {
    val load0 by animateFloatAsState(volume0, tween(280), label = "GPU0 路徑占比")
    val load1 by animateFloatAsState(volume1, tween(280), label = "GPU1 路徑占比")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(foundry)
        for (lane in 1..4) {
            drawLine(foundryTrack, Offset(w * .10f, h * lane / 5), Offset(w * .90f, h * lane / 5), 1.dp.toPx())
        }
        val core = Offset(w * .50f, h * .24f)
        val port = 10.dp.toPx()
        drawCircle(foundryAlly.copy(alpha = .45f), port, core, style = Stroke(2.dp.toPx()))
        drawCircle(foundryAlly, 3.dp.toPx(), core)
        listOf(load0, load1).forEachIndexed { rank, share ->
            val x = w * if (rank == 0) .24f else .76f
            val y = h * .70f
            val accent = if (!cleared && share > .58f) foundryThreat else foundryAlly
            val road = Path().apply {
                moveTo(core.x, core.y)
                lineTo(core.x, h * .42f)
                lineTo(x, h * .52f)
                lineTo(x, y)
            }
            drawPath(road, foundryTrack, style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
            drawPath(road, accent, style = Stroke((1 + 6 * share).dp.toPx(), cap = StrokeCap.Round))
            drawRect(accent, Offset(x - 5.dp.toPx(), y - 5.dp.toPx()), Size(10.dp.toPx(), 10.dp.toPx()))
        }
    }
}

@Composable
internal fun MoeTraceSheet(clue: CaseLibrary.Clue, cited: Boolean, onDismiss: () -> Unit, onCite: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = true)) {
        Surface(color = Panel, shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Amber.copy(alpha = .52f))) {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("事故原始追蹤", color = Amber, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                MoeTraceBlock(clue)
                Button(onClick = onCite, modifier = Modifier.fillMaxWidth()) {
                    Text(if (cited) "保留此段引用" else "引用為推斷證據")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("關閉追蹤") }
            }
        }
    }
}

@Composable
internal fun MoeTraceBlock(clue: CaseLibrary.Clue) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${clue.source()} · ${clue.paragraph()}", color = Mint, style = MaterialTheme.typography.labelLarge)
        Text(clue.excerpt(), color = Paper, fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall)
    }
}
