package me.momonong.archduel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.LessonStep
import me.momonong.archduel.engine.ReturnLesson
import me.momonong.archduel.engine.ReturnLesson.Account
import me.momonong.archduel.engine.ReturnLesson.Market
import me.momonong.archduel.engine.ReturnLesson.Plan
import me.momonong.archduel.engine.ReturnLesson.money

@Composable
internal fun ReturnLab(step: LessonStep, revealed: Boolean, plan: Plan?, lock: (Int, Int, Int) -> Unit) {
    Surface(color = Ink, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step.scene == ReturnLesson.PLAN) {
                PlanSheet(Market(step.data), revealed, plan, lock)
            } else if (step.scene == ReturnLesson.RISK) {
                RiskReports(step.data)
            } else {
                val market = Market(step.data)
                val missed = step.scene == ReturnLesson.MISSED || step.scene == ReturnLesson.LIMIT
                var price by rememberSaveable { mutableIntStateOf(if (missed) 0 else market.bid) }
                Text("模擬 ETF  ·  每次 1,000 單位", color = Muted, style = MaterialTheme.typography.labelLarge)
                Text("同買 ${market.entry} 元  →  乙賣 ${market.sale} 元  →  甲領每單位 ${market.dividend} 元\n" +
                    (if (missed) "乙等到期" else "乙買回 ${market.bid} 元") + "  →  期末 ${market.exit} 元", color = Paper)
                if (revealed) {
                    Text("重算乙的買回價 · 題設為" + if (missed) "未成交" else "${market.bid} 元",
                        color = Amber, style = MaterialTheme.typography.labelLarge)
                    PickValue(market.prices().toList(), price,
                        { if (it == 0) "空手" else "$it 元" }) { price = it }
                }
                Books(market, price, revealed)
            }
        }
    }
}

@Composable
private fun RiskReports(data: IntArray) {
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf("淨賺", "期間", "虧損")
    PickValue(labels.indices.toList(), metric, { labels[it] }) { metric = it }
    Text(listOf("期末淨賺（元）", "投入期間（月）", "途中最多虧損（元）")[metric],
        color = Muted, style = MaterialTheme.typography.labelLarge)
    val (a, b) = when (metric) {
        0 -> data[0] to data[0]
        1 -> data[1] to data[2]
        else -> data[3] to data[4]
    }
    for ((label, value) in listOf("乙" to a, "丙" to b)) {
        val fraction by animateFloatAsState(value.toFloat() / maxOf(a, b), label = "相對長度")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = Paper, fontWeight = FontWeight.Bold)
            Box(Modifier.weight(1f).height(15.dp).background(Panel)) {
                Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(15.dp)
                    .background(if (label == "乙") Amber else Mint))
            }
            Text(money(value), color = Paper, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlanSheet(market: Market, revealed: Boolean, plan: Plan?, lock: (Int, Int, Int) -> Unit) {
    if (plan == null) {
        var days by rememberSaveable { mutableIntStateOf(0) }
        var ceiling by rememberSaveable { mutableIntStateOf(0) }
        var budget by rememberSaveable { mutableIntStateOf(0) }
        val limits = market.limits().toList()
        Text("最多等幾天？", color = Paper)
        PickValue(listOf(1, 2, 3), days, { "$it 天" }) { days = it }
        Text("每單位不超過多少？", color = Paper)
        PickValue(limits, ceiling, { "$it 元" }) { ceiling = it }
        Text("最多投入多少元？含買入費", color = Paper)
        PickValue(market.budgets().toList(), budget, { money(it) }) { budget = it }
        Button(onClick = { lock(days, ceiling, budget) }, enabled = days > 0 && ceiling > 0 && budget > 0,
            modifier = Modifier.fillMaxWidth()) { Text("鎖定計畫") }
        return
    }
    val limit = plan.limit
    val cap = plan.budget
    Text("已鎖定你的計畫", color = Mint, fontWeight = FontWeight.Bold)
    Text("等 ${plan.days} 天 · 最高 $limit 元 · 含費上限 ${money(cap)} 元", color = Paper)
    var trialDays by rememberSaveable { mutableIntStateOf(plan.days) }
    if (revealed) {
        Text("試改等待天數 · 原約定保留", color = Amber, style = MaterialTheme.typography.labelLarge)
        PickValue(listOf(1, 2, 3), trialDays, { "$it 天" }) { trialDays = it }
    } else Text("報價已揭曉。先看哪些天在期限內，再算買回費用。", color = Muted)
    val fill = if (revealed) market.fillDay(trialDays, limit, cap) else 0
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (day in 1..3) {
            val price = market.quote(day)
            val reason = when {
                !revealed -> "報價"
                day == fill -> "成交"
                fill != 0 && day > fill -> "已持有"
                day > trialDays -> "已到期"
                price > limit -> "超價"
                else -> "超預算"
            }
            Column(Modifier.weight(1f).background(if (day == fill) Mint else Panel,
                MaterialTheme.shapes.small).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val color = if (day == fill) Panel else Paper
                Text("第 $day 天", color = color, style = MaterialTheme.typography.labelMedium)
                Text("$price 元", color = color, fontWeight = FontWeight.Bold)
                Text(reason, color = color, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (revealed) Books(market, if (fill == 0) 0 else market.quote(fill), true)
}

@Composable
private fun PickValue(options: List<Int>, selected: Int, label: (Int) -> String, choose: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (value in options) {
            val active = selected == value
            Box(Modifier.weight(1f).sizeIn(minHeight = 48.dp)
                .background(if (active) Mint else Panel, MaterialTheme.shapes.small)
                .selectable(active, role = Role.RadioButton, onClick = { choose(value) }),
                contentAlignment = Alignment.Center) {
                Text(label(value), color = if (active) Panel else Paper,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Books(market: Market, price: Int, revealed: Boolean) {
    val end = ReturnLesson.END
    var stage by rememberSaveable(revealed) { mutableIntStateOf(if (revealed) end else 0) }
    val current = stage
    val left = market.account(false, stage, price)
    val right = market.account(true, stage, price)
    val settled = stage == end
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0..end) {
            Box(Modifier.weight(1f).height(5.dp).background(if (i <= stage) Mint else Line, MaterialTheme.shapes.small))
        }
    }
    Text(market.event(stage, price), color = Paper, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AccountSlip("甲 · 持有", left, Mint, settled, Modifier.weight(1f))
        AccountSlip("乙 · 換手", right, Amber, settled, Modifier.weight(1f))
    }
    if (settled) {
        Text(ReturnLesson.comparison(market.gap(price)), color = Mint, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium)
    } else if (!revealed && stage == 2) {
        Text("乙已換成現金。先預測，再看配息與結算。", color = Muted,
            style = MaterialTheme.typography.bodySmall)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { stage = (current - 1).coerceAtLeast(0) }, enabled = stage > 0, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(6.dp)) { Text("上一筆") }
        Button(onClick = { stage = if (settled) 0 else (current + 1).coerceAtMost(if (revealed) end else 2) },
            enabled = revealed || stage < 2, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(6.dp)) { Text(if (settled) "從頭對帳" else "下一筆") }
    }
}

@Composable
private fun AccountSlip(label: String, book: Account, color: Color, settled: Boolean, modifier: Modifier) {
    val units by animateFloatAsState(book.units().toFloat() / ReturnLesson.UNITS, label = "持有單位")
    Column(modifier.background(Panel, MaterialTheme.shapes.medium).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = color, fontWeight = FontWeight.Bold)
        Text("現金（元）", color = Muted, style = MaterialTheme.typography.labelMedium)
        Text(money(book.cash()), color = Paper, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(9.dp).background(Ink)) {
            Box(Modifier.fillMaxWidth(units.coerceIn(0f, 1f)).height(9.dp).background(color))
        }
        Text("${money(book.units())} 單位", color = Muted, style = MaterialTheme.typography.labelLarge)
        if (settled) {
            Text("價差 ${money(book.proceeds())}\n配息 +${money(book.income())}\n費用 −${book.fees()}",
                color = Paper, style = MaterialTheme.typography.bodySmall)
            Text("每筆費用\n${book.charges()}", color = Muted, style = MaterialTheme.typography.labelSmall)
            Text("淨賺 ${money(book.net())}", color = color, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
