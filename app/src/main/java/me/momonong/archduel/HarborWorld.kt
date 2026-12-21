package me.momonong.archduel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.PortFund
import me.momonong.archduel.engine.PortFund.*

private fun signed(amount: Int) = if (amount > 0) "+$amount" else amount.toString()
private val port = WorldRegion.MARKET.tint

@Composable
internal fun HarborWorld(split: PaneSplit?, book: CaseBook, open: (ChapterScreen) -> Unit) {
    val world = ChapterScreen.FUND
    val saved = book.worldSave(world)
    val game = remember(saved) { PortFund.restore(saved) }
    val trade = game.receipt()
    val feedback = worldFeedback(book)
    val turn = Triple(game.week(), game.orders(), game.reviewing())
    var units by rememberSaveable(turn) { mutableIntStateOf(game.comparisonUnits()) }
    val selected = units.coerceIn(0, MAX_UNITS)
    val quote = game.preview(selected)
    val storm = game.downside() >= 18
    var calculator by rememberSaveable(turn) {
        mutableStateOf(game.week() == 0 && game.day() < 3 || game.challenge() && game.assisted())
    }
    val independent = game.challenge() && !game.assisted()
    val mode = when {
        !game.challenge() -> "練習"
        game.assisted() -> "輔助練習"
        else -> "獨立挑戰"
    }
    fun change(next: PortFund) {
        val settle = next.receipt()
        feedback(when {
            next.success() -> Cue.WIN
            next.done() || settle?.safe() == false -> Cue.MISS
            settle != null -> Cue.HIT
            else -> Cue.TAP
        })
        book.saveWorld(world, next.encode(), next.success(), next.independent())
    }
    key(turn) {
        QuestLayout(split, "港口五日市  ·  $mode ${game.week() + 1}", { open(ChapterScreen.LOBBY) }, "大廳", scene = {
            WorldScene(WorldRegion.MARKET, Modifier.fillMaxWidth().height(125.dp), game.success(),
                action = selected, crates = if (game.done()) 0 else trade?.units() ?: selected,
                storm = storm && !game.done(), motion = feedback.motion)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (game.done()) "本週結餘" else "第 ${game.day() + 1} / $DAYS 天　${if (trade == null) "開市" else "收盤"}",
                        color = Muted, style = MaterialTheme.typography.labelLarge)
                    Text("${game.cash()} 金", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("出貨 ${game.volume()} / $QUOTA 份", fontWeight = FontWeight.Bold)
                    Text("薪資底線 $RESERVE 金", color = if (game.breaches() > 0) Coral else port)
                }
            }
            if (game.orders().isNotEmpty()) BalanceChart(game)
            else Text("航運行託你買賣船票。五天累計交易至少 $QUOTA 份，每天下單時都要確保最壞情況還有 $RESERVE 金付薪。", color = Paper)
        }, play = {
            when {
                game.done() -> WeekReport(game)
                trade == null -> {
                    Dispatch(if (storm) "風浪警報　開盤 ${game.opening()} 金" else "港口快訊　開盤 ${game.opening()} 金",
                        "今天每份最多跌 ${game.downside()} 金。收盤自動賣出，每份買賣各收 1 金。選 0 份就休市。", port)
                    Text(if (calculator || game.challenge()) "今天投入幾份？" else "今天換你算，最多可以虧 ${game.riskBudget()} 金",
                        fontWeight = FontWeight.Bold)
                    OrderKeys(units) { units = it; feedback(Cue.TAP) }
                    if (units >= 0 && calculator) {
                        val risk = if (!quote.affordable()) "金幣不足" else if (quote.safe()) "薪水袋安全" else "可能動到薪水"
                        Text("$risk　最壞剩 ${quote.floor()} 金", fontWeight = FontWeight.Bold,
                            color = if (quote.safe()) Mint else Coral, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Text("${game.cash()} − $units × ${game.downside()} − ${quote.fees()} ＝ ${quote.floor()} 金",
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("本金 − 份數 × 最多跌幅 − 來回費　·　買入共 ${quote.debit()} 金",
                            color = Muted, style = MaterialTheme.typography.bodySmall)
                    } else if (!calculator) {
                        if (!game.challenge()) Text("每份可能虧掉的金額，記得把兩次手續費算進去。", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = {
                            if (independent) change(game.help())
                            calculator = true
                        }) { Text(if (independent) "看風險試算・本週改為練習" else "打開風險試算") }
                    }
                }
                else -> {
                    val caption = when {
                        !trade.safe() && trade.net() > 0 -> "賺到了，薪水卻曾經有危險"
                        !trade.safe() -> "下單時就超出了風險額度"
                        trade.units() == 0 -> "今天留在岸上，沒有費用"
                        trade.net() < 0 -> "這筆虧損仍守住了薪資"
                        else -> "這筆守住了薪資"
                    }
                    Dispatch("$caption　${signed(trade.net())} 金",
                        "開盤 ${trade.open()} → 收盤 ${trade.close()}，${trade.units()} 份扣掉 ${trade.quote().fees()} 金費用。下單時最壞會剩 ${trade.quote().floor()} 金。",
                        if (trade.safe()) Mint else Coral)
                    val ceiling = game.maxSafeUnits()
                    val shortage = trade.quote().shortfall()
                    val impact = when {
                        ceiling < 0 -> "開盤時就已低於底線。這筆最壞會少 $shortage 金薪水。"
                        shortage > 0 -> "最壞會少 $shortage 金薪水。當時最多能買 $ceiling 份，本週已超額。"
                        else -> "當時最多能買 $ceiling 份。你出貨 ${trade.units()} 份，保住了薪水。"
                    }
                    Text(impact, color = if (trade.safe()) Mint else Coral, fontWeight = FontWeight.Bold)
                    Text("同一天改買幾份？試算不改原單", color = port, fontWeight = FontWeight.Bold)
                    OrderKeys(units) { units = it; feedback(Cue.TAP) }
                    val other = game.compare(selected)
                    Text(if (other == null) "當時買不起這個部位。" else
                        "$selected 份　${signed(other.net())} 金　最壞剩 ${other.quote().floor()} 金　${if (other.safe()) "安全" else "超額"}",
                        color = if (other?.safe() == true) Mint else Coral, fontWeight = FontWeight.Bold)
                }
            }
        }, footer = {
            NextMove(game.guide(), port, independent && trade == null) { change(game.help()) }
            when {
                game.done() -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorldButton("重跑練習", Muted, Modifier.weight(1f)) { change(game.retry()) }
                    WorldButton("換週獨立挑戰", port, Modifier.weight(1f)) { change(game.changeWeek()) }
                }
                trade == null -> WorldButton(when {
                    units < 0 -> "先選今天的份數"
                    !quote.affordable() -> "減少份數再下單"
                    units == 0 -> "空手看收盤"
                    calculator && !quote.safe() -> "承擔超額風險・鎖單 $units 份"
                    else -> "鎖單 $units 份・看收盤"
                }, if (!calculator || quote.safe()) port else Coral, enabled = units >= 0 && quote.affordable()) {
                    change(game.lock(selected))
                }
                else -> WorldButton(if (game.orders().length == DAYS) "領取週報" else "保留原單・迎接明天", port) {
                    change(game.next())
                }
            }
            if (game.done()) TextButton({ open(ChapterScreen.MARKET) }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("接著玩 M1.1・K 線賣壓")
            }
        })
    }
}

@Composable
private fun OrderKeys(active: Int, select: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val span = if (maxWidth >= 360.dp) 7 else 4
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..MAX_UNITS).chunked(span).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.forEach { n ->
                        KeyPad(n.toString(), Modifier.weight(1f).semantics { contentDescription = "部位 $n 份" },
                            n == active, port) { select(n) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceChart(game: PortFund) {
    val balances = listOf(CAPITAL) + game.orders().indices.map { game.trade(it).after() }
    val hi = maxOf(CAPITAL + 15, balances.max() + 15)
    val lo = minOf(RESERVE - 20, balances.min() - 15)
    Canvas(Modifier.fillMaxWidth().height(57.dp).background(TowerNight, MaterialTheme.shapes.small)
        .semantics { contentDescription = "每日資金 " + balances.joinToString("、") }) {
        val step = (size.width - 22.dp.toPx()) / DAYS
        fun point(i: Int, v: Int) = Offset(11.dp.toPx() + i * step, size.height * (hi - v) / (hi - lo))
        drawLine(Color(0xFFE48473), point(0, RESERVE), point(DAYS, RESERVE), 1.dp.toPx())
        for ((i, value) in balances.withIndex()) {
            val now = point(i, value)
            if (i > 0) drawLine(Torch, point(i-1, balances[i-1]), now, 2.dp.toPx(), StrokeCap.Round)
            drawCircle(if (i == 0 || game.trade(i-1).safe()) Panel else Color(0xFFFF766E), 3.dp.toPx(), now)
        }
    }
}

@Composable
private fun WeekReport(game: PortFund) {
    val headline = when {
        game.independent() -> "✓ 獨立通過　守住了薪水"
        game.success() -> "★ 港口掌櫃　練習達成"
        game.breaches() > 0 -> "${game.breaches()} 天押上了薪水"
        else -> "少交了 ${QUOTA - game.volume()} 份船票"
    }
    val advice = when {
        game.breaches() > 0 -> "回看紅點。就算收盤上漲，接單時也得算進可能跌掉的錢和費用。"
        !game.success() -> "只留現金交不了貨。試著把份數分散到每份風險低的日子。"
        game.independent() -> "你依風險預算調整份數，交足船票也保住薪水。推薦接著玩 M1.1，判讀賣壓。"
        else -> "你學會了在下單前預留薪資。換週後試著不用提示或試算，在不同風浪下交足船票。"
    }
    Dispatch(headline, "本週淨額 ${signed(game.cash() - CAPITAL)} 金。$advice", if (game.success()) Mint else Coral)
    LedgerRow("日", "份數", "淨額", "最壞餘額", "薪水", Muted)
    game.orders().indices.forEach { i ->
        val t = game.trade(i)
        LedgerRow((i+1).toString(), t.units().toString(), signed(t.net()), t.quote().floor().toString(),
            if (t.safe()) "✓" else "超額", if (t.safe()) Paper else Coral)
    }
    Text("遊戲使用虛構市場與預設跌幅上限。", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun LedgerRow(day: String, units: String, net: String, floor: String, result: String, ink: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val style = MaterialTheme.typography.bodyMedium
        Text(day, Modifier.weight(.6f), color = ink, style = style)
        Text(units, Modifier.weight(.9f), color = ink, style = style)
        Text(net, Modifier.weight(1.1f), color = ink, style = style)
        Text(floor, Modifier.weight(1.6f), color = ink, style = style)
        Text(result, Modifier.weight(1f), color = ink, style = style)
    }
}
