package me.momonong.archduel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.MarketCase
import me.momonong.archduel.engine.MarketCase.Candle
import me.momonong.archduel.engine.MarketCase.Tape
import java.util.Locale
import kotlin.math.abs

internal val MarketGround = Color(0xFFF5E9D6)
internal val MarketPanel = Color(0xFFFFF9EE)
internal val MarketRaised = Color(0xFFF0DCB8)
internal val MarketLine = Color(0xFFAD8964)
internal val MarketPaper = Color(0xFF30231D)
internal val MarketMuted = Color(0xFF63504A)
internal val MarketAmber = Color(0xFF8D4A27)
internal val MarketUp = Color(0xFF176353)
internal val MarketDown = Color(0xFF9A3847)
private val portSea = Color(0xFF2A767E)
private val portSky = Color(0xFFF3D194)
private val portDock = Color(0xFF8B5036)
private val chartGround = Color(0xFF17353D)
private val chartGrid = Color(0xFF40616A)
private val chartUp = Color(0xFF8BE8C7)
private val chartDown = Color(0xFFFFABA3)
private val chartAmber = Color(0xFFFFCF93)
private val chartText = Color(0xFFF3E6D2)

@Composable
internal fun MarketTape(tape: Tape, citation: String, scout: (String) -> Unit, cite: (String) -> Unit) {
    val focus = tape.focus()
    val move = focus.dayMoveBp()
    Surface(shape = MaterialTheme.shapes.large, color = MarketPanel, modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MarketLine)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MarketHarbor(tape.settled())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BTCUSDT 現貨", color = MarketPaper, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(if (tape.settled()) "收盤回放" else "8 月 4 日截點", color = MarketAmber,
                    style = MaterialTheme.typography.labelMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(marketUsdt(focus.closeCents()), color = MarketPaper, style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                Text(marketSignedPercent(move), color = if (move < 0) MarketDown else MarketUp,
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 3.dp))
            }
            Text("點選 K 線偵察日期 · 價格 USDT · 量柱 BTC", color = MarketMuted,
                style = MaterialTheme.typography.labelMedium)
            CandleBoard(tape, scout)
            HorizontalDivider(color = MarketLine)
            ScoutedCandle(focus)
            if (tape.canCite()) {
                val cited = citation == focus.clueId()
                Button(onClick = { cite(focus.clueId()) }, enabled = !cited,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MarketAmber, contentColor = MarketGround,
                        disabledContainerColor = MarketRaised, disabledContentColor = MarketPaper)) {
                    Text(if (cited) "已引用此日" else "引用此日作為出手依據")
                }
            }
        }
    }
}

@Composable
private fun MarketHarbor(settled: Boolean) {
    Box(Modifier.fillMaxWidth().height(116.dp).background(portSky, MaterialTheme.shapes.small)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width / 112f
            val h = size.height / 40f
            fun block(x: Int, y: Int, width: Int, height: Int, color: Color) {
                drawRect(color, Offset(x * w, y * h), Size(width * w, height * h))
            }
            fun sail(x: Int, y: Int, width: Int, height: Int, color: Color) {
                drawPath(Path().apply {
                    moveTo(x * w, y * h)
                    lineTo((x + width) * w, (y + height) * h)
                    lineTo(x * w, (y + height) * h)
                    close()
                }, color)
            }
            block(0, 19, 112, 21, portSea)
            block(0, 19, 112, 2, Color(0xFF64A9AB))
            block(92, 6, 10, 15, Color(0xFFE78C64))
            block(90, 12, 14, 3, Color(0xFFAD533F))
            block(95, 9, 3, 4, portSky)
            block(72, 11, 15, 10, Color(0xFFE8A865))
            block(70, 16, 19, 3, portDock)
            listOf(54, 79, 99).forEachIndexed { index, x ->
                val y = 26 + index % 2 * 5
                block(x - 4, y, 10, 2, chartText)
                block(x, y - 8, 1, 8, portDock)
                sail(x + 1, y - 8, 5, 7, if (index == 1) Color(0xFFE78872) else chartText)
            }
            for (i in 0..5) block(53 + 9 * i, 24 + (i % 3) * 4, 4, 1, Color(0xFF79B8B8))
            block(0, 29, 47, 11, portDock)
            block(0, 29, 47, 2, Color(0xFFDEA775))
            for (i in 0..6) block(i * 7, 35, 5, 1, Color(0xFFC78359))
            for (i in 0..7) {
                block(3 * i, 24, 3, 4, if (i % 2 == 0) Color(0xFFAB4F45) else chartText)
            }
            block(2, 28, 2, 7, chartText)
            block(21, 28, 2, 7, chartText)
            block(28, 31, 7, 6, Color(0xFFEBC27C))
            block(36, 33, 6, 4, Color(0xFFB16A42))
        }
        Surface(color = MarketPanel, shape = MaterialTheme.shapes.small,
            modifier = Modifier.align(Alignment.TopStart).padding(9.dp)) {
            Column(Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                Text("交易港", color = MarketPaper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(if (settled) "結算櫃檯" else "入港偵察", color = MarketAmber,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CandleBoard(tape: Tape, scout: (String) -> Unit) {
    val rows = tape.rows()
    val highest = rows.maxOf { it.highCents() }
    val lowest = rows.minOf { it.lowCents() }
    val span = (highest - lowest).coerceAtLeast(1).toFloat()
    val volumeMax = rows.maxOf { it.volumeBtc() }
    Box(Modifier.fillMaxWidth().height(168.dp).background(chartGround, MaterialTheme.shapes.medium)) {
        Canvas(Modifier.fillMaxSize().padding(bottom = 29.dp)) {
            val step = size.width / rows.size
            val candleWidth = step * .32f
            val top = 12.dp.toPx()
            val base = size.height * .68f
            val volumeTop = size.height * .76f
            val volumeBase = size.height - 4.dp.toPx()
            val focusX = tape.focusIndex() * step
            fun priceY(cents: Int) = base - (cents - lowest) / span * (base - top)

            drawRect(chartAmber.copy(alpha = .12f), Offset(focusX, 0f), Size(step, size.height))
            for (line in 0..3) {
                val y = top + (base - top) * line / 3
                drawLine(chartGrid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            drawLine(chartGrid, Offset(0f, volumeTop), Offset(size.width, volumeTop), 1.dp.toPx())
            if (tape.settled()) {
                val cutoff = tape.knownCount() * step
                drawLine(chartAmber, Offset(cutoff, 0f), Offset(cutoff, volumeBase), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
            val selectedClose = priceY(tape.focus().closeCents())
            drawLine(chartAmber.copy(alpha = .64f), Offset(0f, selectedClose), Offset(size.width, selectedClose),
                1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())))
            val stroke = 1.5.dp.toPx()
            for ((index, row) in rows.withIndex()) {
                val x = step * (index + .5f)
                val open = priceY(row.openCents())
                val close = priceY(row.closeCents())
                val rising = row.closeCents() >= row.openCents()
                val color = if (rising) chartUp else chartDown
                val origin = Offset(x - candleWidth / 2, minOf(open, close))
                val body = Size(candleWidth, abs(open - close).coerceAtLeast(2.dp.toPx()))
                drawLine(color, Offset(x, priceY(row.highCents())), Offset(x, priceY(row.lowCents())), stroke)
                drawRect(color, origin, body)
                if (rising && body.height > stroke * 2 && body.width > stroke * 2) {
                    drawRect(chartGround, Offset(origin.x + stroke, origin.y + stroke),
                        Size(body.width - stroke * 2, body.height - stroke * 2))
                }
                val volumeHeight = (volumeBase - volumeTop) * (row.volumeBtc() / volumeMax).toFloat()
                drawRect(color.copy(alpha = if (index == tape.focusIndex()) .9f else .48f),
                    Offset(x - candleWidth / 2, volumeBase - volumeHeight), Size(candleWidth, volumeHeight))
            }
        }
        Row(Modifier.fillMaxSize()) {
            for ((index, row) in rows.withIndex()) {
                val focused = index == tape.focusIndex()
                Box(Modifier.weight(1f).fillMaxHeight()
                    .selectable(selected = focused, role = Role.Button, onClick = { scout(row.date()) })
                    .semantics { contentDescription = "偵察 ${row.date()}" },
                    contentAlignment = Alignment.BottomCenter) {
                    Text(row.date().substring(8), color = if (focused) chartAmber else chartText,
                        style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 7.dp))
                }
            }
        }
    }
    Text(if (tape.settled()) "08 月 · 虛線右側為下單後揭曉" else "08 月 · 空心收高／實心收低",
        color = MarketMuted, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun ScoutedCandle(candle: Candle) {
    val sell = candle.sellShareBp()
    val share by animateFloatAsState(sell / 10_000f, label = "主動賣出占比")
    Text("${candle.date()} UTC · 量價偵察", color = MarketAmber,
        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("開 ${marketUsdt(candle.openCents())}", color = MarketPaper, style = MaterialTheme.typography.bodyMedium)
            Text("低 ${marketUsdt(candle.lowCents())}", color = MarketMuted, style = MaterialTheme.typography.bodyMedium)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("收 ${marketUsdt(candle.closeCents())}", color = MarketPaper, style = MaterialTheme.typography.bodyMedium)
            Text("高 ${marketUsdt(candle.highCents())}", color = MarketMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Text("成交量 ${marketVolume(candle.volumeBtc())} BTC", color = MarketMuted,
        style = MaterialTheme.typography.bodyMedium)
    Text("主動賣出 ${marketPercent(sell)}", color = MarketPaper, style = MaterialTheme.typography.bodyMedium)
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        drawRect(MarketLine)
        drawRect(if (sell > 5_000) MarketDown else MarketUp, size = Size(size.width * share, size.height))
        val middle = size.width / 2
        drawLine(MarketPaper, Offset(middle, 0f), Offset(middle, size.height), 2.dp.toPx())
    }
}

@Composable
internal fun MarketEvidenceDetails(tape: Tape) {
    var opened by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { opened = !opened }, modifier = Modifier.fillMaxWidth()) {
        Text(if (opened) "收合逐日與來源" else "逐日 OHLCV 與來源")
    }
    if (!opened) return
    MarketLabel("Binance Vision · BTCUSDT 現貨 · ${MarketCase.ARCHIVE_LICENSE}",
        "原始 CSV 以 UTC 開盤時間定位。主動賣出占比 =（成交量 − 主動買入量）÷ 成交量。")
    for (row in tape.rows()) {
        MarketLabel("${row.date()} UTC",
            "開 ${marketUsdt(row.openCents())}｜高 ${marketUsdt(row.highCents())}｜低 ${marketUsdt(row.lowCents())}｜收 ${marketUsdt(row.closeCents())} USDT\n" +
                "成交量 ${marketVolume(row.volumeBtc())} BTC，主動買入 ${marketVolume(row.takerBuyBtc())} BTC。主動賣出占 ${marketPercent(row.sellShareBp())}。")
    }
    SelectionContainer {
        Text("來源 ${MarketCase.ARCHIVE}\nSHA-256 ${MarketCase.ARCHIVE_SHA256}\n" +
            "資料條款 ${MarketCase.DATA_TERMS}\n授權 ${MarketCase.DATA_LICENSE}",
            color = MarketMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun MarketLabel(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = MarketAmber, style = MaterialTheme.typography.titleSmall)
        Text(body, color = MarketPaper, style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun marketUsdt(cents: Int) = String.format(Locale.ROOT, "%,.2f", cents / 100.0)
internal fun marketPercent(bp: Int) = String.format(Locale.ROOT, "%.2f%%", bp / 100.0)
private fun marketSignedPercent(bp: Int) = if (bp > 0) "+${marketPercent(bp)}" else marketPercent(bp)
private fun marketVolume(volume: Double) = String.format(Locale.ROOT, "%,.5f", volume)
