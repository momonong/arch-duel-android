package me.momonong.archduel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.momonong.archduel.engine.Duel
import java.util.Locale

@Composable
internal fun Situation(
    stage: Duel.Stage,
    number: Int,
    outcome: Duel.Outcome,
    reviewing: Boolean,
    total: Int,
    incoming: Int,
    defended: Int?,
    preview: String?,
) {
    val finished = outcome != Duel.Outcome.ACTIVE
    val settled = reviewing || finished
    val title = when (outcome) {
        Duel.Outcome.HELD -> "撐過挑戰"
        Duel.Outcome.BANKRUPT -> "營運破產"
        Duel.Outcome.OVERLOADED -> "系統超載"
        Duel.Outcome.ACTIVE -> stage.title
    }
    val note = when (outcome) {
        Duel.Outcome.HELD -> "守過全部 $total 波，系統與資金都撐到了最後。"
        Duel.Outcome.BANKRUPT -> "可用現金歸零，已無法支付下一次營運。"
        Duel.Outcome.OVERLOADED -> "負載到達 100，系統已無法承接請求。"
        Duel.Outcome.ACTIVE -> stage.description
    }
    val phase = when {
        finished -> "對戰結束"
        reviewing -> "回合戰報"
        else -> stage.category
    }
    val accent = when (outcome) {
        Duel.Outcome.BANKRUPT, Duel.Outcome.OVERLOADED -> Coral
        Duel.Outcome.HELD -> Mint
        Duel.Outcome.ACTIVE -> if (reviewing) Mint else Amber
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
    ) {
        BoxWithConstraints(Modifier.padding(12.dp)) {
            val stackReadouts = maxWidth < (195 * LocalDensity.current.fontScale).dp
            val arenaHeight = if (maxWidth >= 410.dp) 112.dp else 82.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("第 $number / $total 波", Modifier.weight(1f), color = accent,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(phase, Modifier.weight(1f), color = Muted,
                        style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(total) { i ->
                        val stepColor = when {
                            i + 1 < number -> Mint
                            i + 1 == number -> accent
                            else -> Line
                        }
                        Spacer(Modifier.weight(1f).height(3.dp).background(stepColor, RoundedCornerShape(2.dp)))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, Modifier.semantics { heading() }, color = Paper,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(note, color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
                Arena(stage, incoming, defended, settled, Modifier.fillMaxWidth().height(arenaHeight))
                val defenseLabel = when {
                    settled -> "實際卸載"
                    defended != null -> "預計卸載"
                    else -> "模型防禦"
                }
                val defenseValue = defended?.let { "$it 點" } ?: "待選"
                if (stackReadouts) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WaveReadout("來襲壓力", "$incoming 點", Coral, Modifier.fillMaxWidth())
                        WaveReadout(defenseLabel, defenseValue, if (defended == null) Muted else Mint,
                            Modifier.fillMaxWidth())
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        WaveReadout("來襲壓力", "$incoming 點", Coral, Modifier.weight(1f))
                        WaveReadout(defenseLabel, defenseValue, if (defended == null) Muted else Mint,
                            Modifier.weight(1f))
                    }
                }
                if (!preview.isNullOrBlank()) {
                    HorizontalDivider(color = Line)
                    Text(preview, color = Paper, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun WaveReadout(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        Text(value, color = accent, style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Arena(stage: Duel.Stage, incoming: Int, defended: Int?, settled: Boolean, modifier: Modifier) {
    val covered = ((defended ?: 0).toFloat() / incoming.coerceAtLeast(1)).coerceIn(0f, 1f)
    val charge by animateFloatAsState(covered, animationSpec = tween(240), label = "Defense coverage")
    val impact = remember { Animatable(1f) }
    LaunchedEffect(stage, settled) {
        if (settled) {
            impact.snapTo(0f)
            impact.animateTo(1f, tween(420))
        }
    }
    val defenseColor = if (defended == null) Muted else Mint
    Canvas(modifier.clip(RoundedCornerShape(8.dp)).background(Ink)) {
        val unit = minOf(size.width / 285f, size.height / 94f)
        val enemy = Offset(size.width * 0.23f, center.y)
        val shield = Offset(size.width * 0.77f, center.y)
        val contact = shield - Offset(29 * unit, 0f)
        val track = Line.copy(alpha = 0.52f)
        // Traces run behind both sides of the arena.
        for (direction in listOf(-1, 1)) {
            val y = center.y + direction * 31 * unit
            drawLine(track, Offset(0f, y), Offset(size.width, y), unit)
            drawLine(track, Offset(center.x - 36 * unit, y), Offset(center.x - 19 * unit, center.y), unit)
            drawLine(track, Offset(center.x + 36 * unit, y), Offset(center.x + 19 * unit, center.y), unit)
        }
        drawLine(track, Offset(0f, center.y), Offset(size.width, center.y), unit)
        drawCircle(track, 34 * unit, enemy, style = Stroke(unit))
        drawCircle(track, 34 * unit, shield, style = Stroke(unit))

        val origin = enemy + Offset(30 * unit, 0f)
        drawLine(Coral.copy(alpha = 0.75f), origin, contact, 1.8f * unit)
        for (direction in listOf(-1, 1)) {
            val offset = Offset(0f, direction * 9 * unit)
            drawLine(Coral.copy(alpha = 0.32f), origin + offset, Offset(center.x, center.y) + offset, unit)
            drawLine(Coral.copy(alpha = 0.32f), Offset(center.x, center.y) + offset, contact, unit)
        }
        val arrow = Offset(center.x + 5 * unit, center.y)
        drawLine(Coral, arrow - Offset(6 * unit, 5 * unit), arrow, 1.6f * unit)
        drawLine(Coral, arrow - Offset(6 * unit, -5 * unit), arrow, 1.6f * unit)

        withTransform({
            translate(enemy.x, enemy.y)
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawThreat(stage)
        }
        withTransform({
            translate(shield.x, shield.y)
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawShield(defenseColor, charge)
        }
        if (settled && impact.value < 1f) {
            val pulse = impact.value
            val color = if (covered > 0f) Mint else Coral
            drawCircle(color.copy(alpha = (1f - pulse) * 0.8f), (3f + pulse * 19f) * unit,
                contact, style = Stroke(1.6f * unit))
        }
    }
}

private fun DrawScope.drawThreat(stage: Duel.Stage) {
    val fill = Coral.copy(alpha = 0.15f)
    val stroke = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (stage) {
        Duel.Stage.DIRTY_INPUT -> {
            val block = polygon(-21f, -11f, 0f, -22f, 21f, -11f, 21f, 12f, 0f, 23f, -21f, 12f)
            drawPath(block, fill)
            drawPath(block, Coral, style = stroke)
            drawLine(Coral, Offset(-21f, -11f), Offset.Zero, stroke.width)
            drawLine(Coral, Offset(21f, -11f), Offset.Zero, stroke.width)
            drawLine(Coral, Offset.Zero, Offset(0f, 23f), stroke.width)
            drawPath(polygon(-16f, 2f, -10f, -2f, -5f, 2f, -10f, 5f), Coral)
            drawPath(polygon(5f, 7f, 11f, 3f, 16f, 7f, 11f, 11f), Coral)
            drawRect(Coral.copy(alpha = 0.65f), Offset(-28f, -23f), Size(4f, 4f))
            drawRect(Coral.copy(alpha = 0.65f), Offset(24f, 18f), Size(4f, 4f))
        }
        Duel.Stage.BLIND_TEST -> {
            val eye = Path().apply {
                moveTo(-26f, 0f)
                quadraticTo(0f, -32f, 26f, 0f)
                quadraticTo(0f, 32f, -26f, 0f)
                close()
            }
            drawPath(eye, fill)
            drawPath(eye, Coral, style = stroke)
            drawCircle(Coral, 8f, Offset(6f, -2f), style = stroke)
            drawCircle(Coral, 3.5f, Offset(8f, -3f))
            drawLine(Coral.copy(alpha = 0.52f), Offset(-18f, 19f), Offset(18f, -19f), stroke.width)
            drawCircle(Coral.copy(alpha = 0.64f), 2.5f, Offset(-19f, -17f))
        }
        Duel.Stage.BANDWIDTH -> {
            val rack = polygon(-22f, -18f, 16f, -18f, 22f, -12f, 22f, 18f, -16f, 18f, -22f, 12f)
            drawPath(rack, fill)
            drawPath(rack, Coral, style = stroke)
            for (y in listOf(-9f, 0f, 9f)) {
                drawLine(Coral, Offset(-14f, y), Offset(6f, y), 3f, cap = StrokeCap.Round)
                drawCircle(Coral.copy(alpha = 0.66f), 2f, Offset(15f, y))
            }
            drawLine(Coral.copy(alpha = 0.6f), Offset(-27f, -8f), Offset(-27f, 8f), stroke.width)
        }
        Duel.Stage.RETRY_STORM -> {
            val orbit = Offset(-22f, -22f)
            drawCircle(fill, 21f, Offset.Zero)
            drawArc(Coral, -164f, 154f, false, orbit, Size(44f, 44f), style = stroke)
            drawArc(Coral, 16f, 154f, false, orbit, Size(44f, 44f), style = stroke)
            drawPath(polygon(18f, -8f, 27f, -9f, 22f, 1f), Coral)
            drawPath(polygon(-18f, 8f, -27f, 9f, -22f, -1f), Coral)
            drawPath(polygon(4f, -15f, -9f, 3f, -2f, 3f, -5f, 15f, 10f, -3f, 2f, -3f), Coral)
        }
        Duel.Stage.ADAPTATION -> {
            val core = polygon(0f, -13f, 13f, 0f, 0f, 13f, -13f, 0f)
            drawPath(core, fill)
            drawPath(core, Coral, style = stroke)
            drawCircle(Coral, 4f, Offset.Zero)
            for (x in listOf(-20f, 20f)) {
                drawLine(Coral.copy(alpha = 0.64f), Offset(x, -15f), Offset(x, 15f), stroke.width)
                drawLine(Coral.copy(alpha = 0.64f), Offset(x, -15f), Offset(0f, -10f), stroke.width)
                drawLine(Coral.copy(alpha = 0.64f), Offset(x, 15f), Offset(0f, 10f), stroke.width)
                drawPath(polygon(x, -20f, x + 5f, -15f, x, -10f, x - 5f, -15f), Coral)
                drawPath(polygon(x, 10f, x + 5f, 15f, x, 20f, x - 5f, 15f), Coral)
            }
        }
    }
}

private fun DrawScope.drawShield(color: Color, charge: Float) {
    val shell = Path().apply {
        moveTo(0f, -24f)
        lineTo(20f, -15f)
        lineTo(20f, -1f)
        quadraticTo(20f, 12f, 0f, 25f)
        quadraticTo(-20f, 12f, -20f, -1f)
        lineTo(-20f, -15f)
        close()
    }
    drawPath(shell, Ink)
    drawPath(shell, color.copy(alpha = 0.10f + charge * 0.27f))
    drawPath(shell, color, style = Stroke(1.8f, join = StrokeJoin.Round))
    val circuit = Path().apply {
        moveTo(-10f, 3f)
        lineTo(-5f, 3f)
        lineTo(0f, -8f)
        lineTo(4f, 9f)
        lineTo(8f, 3f)
        lineTo(11f, 3f)
    }
    drawPath(circuit, color, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawArc(color.copy(alpha = 0.29f), 112f, 136f, false, Offset(-29f, -29f), Size(58f, 58f),
        style = Stroke(2f, cap = StrokeCap.Round))
    if (charge > 0f) {
        drawArc(color, 112f, 136f * charge, false, Offset(-29f, -29f), Size(58f, 58f),
            style = Stroke(2.6f, cap = StrokeCap.Round))
    }
}

private fun polygon(vararg points: Float) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) {
        lineTo(points[i], points[i + 1])
    }
    close()
}

@Composable
internal fun SystemMetrics(s: Duel.Stats, before: Duel.Stats?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Gauge("系統負載", s.load(), before?.load(), Amber, Modifier.weight(1f))
        Gauge("模型穩健度", s.resilience(), before?.resilience(), Mint, Modifier.weight(1f))
    }
}

@Composable
private fun Gauge(label: String, value: Int, old: Int?, accent: Color, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = Panel) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = Muted, style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BigNumber(value.toString(), accent)
                if (old != null) Delta(value - old)
            }
            LinearProgressIndicator(progress = { value / 100f }, modifier = Modifier.fillMaxWidth().height(4.dp),
                color = accent, trackColor = Line, gapSize = 0.dp, drawStopIndicator = {})
        }
    }
}

@Composable
internal fun FundMetrics(game: Duel, before: Duel.Stats?) {
    val s = game.stats
    Surface(shape = MaterialTheme.shapes.medium, color = Panel) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("可用現金", color = Muted, style = MaterialTheme.typography.labelLarge)
                    BigNumber(s.cash().toString(), Paper)
                    if (before != null) Delta(s.cash() - before.cash())
                }
                Column(Modifier.weight(1f)) {
                    Text("組合淨值", color = Muted, style = MaterialTheme.typography.labelLarge)
                    BigNumber(s.equity().toString(), Paper)
                    if (before != null) Delta(s.equity() - before.equity())
                }
            }
            HorizontalDivider(color = Line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最大回撤", color = Muted, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(9.dp))
                Text(String.format(Locale.ROOT, "%.1f%%", s.maxDrawdownBp() / 100.0), color = Amber,
                    fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                if (game.history.isNotEmpty()) EquityLine(game)
            }
        }
    }
}

@Composable
private fun EquityLine(game: Duel) {
    val history = listOf(game.history.first().before().equity()) + game.history.map { it.after().equity() }
    Canvas(Modifier.size(60.dp, 21.dp)) {
        val low = history.min()
        val span = (history.max() - low).coerceAtLeast(1)
        val pts = history.mapIndexed { i, v ->
            Offset(2.dp.toPx() + i * (size.width - 4.dp.toPx()) / history.lastIndex,
                size.height - 3.dp.toPx() - (v - low) * (size.height - 6.dp.toPx()) / span)
        }
        val path = Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, Amber, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        drawCircle(Amber, 2.dp.toPx(), pts.last())
    }
}

@Composable
private fun BigNumber(value: String, color: Color) {
    Text(value, color = color, fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Delta(change: Int) {
    Text(if (change > 0) "+$change" else change.toString(), color = Muted,
        style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
}

@Composable
internal fun Diagnosis(heading: String, choice: String, reason: String, accent: Color) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(heading, Modifier.semantics { heading() }, color = accent, style = MaterialTheme.typography.labelLarge)
        Text(choice, color = Paper, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text(reason, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun <T> ChoiceSection(
    title: String, accent: Color, options: List<T>, selected: T?, wide: Boolean,
    label: (T) -> String, hint: (T) -> String, detail: ((T) -> String)? = null, onPick: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.semantics { heading() }, color = accent, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold)
        if (wide) {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                options.forEach { item ->
                    ChoiceRow(label(item), hint(item), detail?.invoke(item), selected == item, accent, { onPick(item) })
                }
            }
        } else {
            var open by remember { mutableStateOf(false) }
            var width by remember { mutableIntStateOf(0) }
            val density = LocalDensity.current
            Box {
                Surface(onClick = { open = true }, modifier = Modifier.fillMaxWidth().onSizeChanged { width = it.width },
                    shape = MaterialTheme.shapes.medium, color = Panel, border = BorderStroke(1.dp, if (selected == null) Line else accent)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 5.dp).heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(selected?.let(label) ?: "選擇$title", Modifier.weight(1f), color = Paper, fontWeight = FontWeight.Medium)
                        Canvas(Modifier.size(16.dp)) {
                            drawLine(accent, Offset(2.dp.toPx(), 6.dp.toPx()), Offset(8.dp.toPx(), 12.dp.toPx()), 2.dp.toPx())
                            drawLine(accent, Offset(8.dp.toPx(), 12.dp.toPx()), Offset(14.dp.toPx(), 6.dp.toPx()), 2.dp.toPx())
                        }
                    }
                }
                DropdownMenu(open, { open = false }, modifier = Modifier.width(with(density) { width.toDp() }),
                    containerColor = PanelRaised) {
                    options.forEach { item ->
                        DropdownMenuItem(text = {
                            Column {
                                Text(label(item), color = if (selected == item) accent else Paper, fontWeight = FontWeight.Medium)
                                Text(listOfNotNull(detail?.invoke(item), hint(item)).joinToString(" · "), color = Muted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }, onClick = { open = false; onPick(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, hint: String, cost: String?, checked: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Row(Modifier.fillMaxWidth().background(if (checked) PanelRaised else Panel, shape)
        .border(1.dp, if (checked) accent else Line, shape)
        .selectable(checked, role = Role.RadioButton, onClick = onClick).heightIn(min = 56.dp)
        .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RadioButton(checked, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = accent, unselectedColor = Muted))
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
            Text(listOfNotNull(cost, hint).joinToString(" · "), color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
