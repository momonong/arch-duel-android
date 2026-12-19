package me.momonong.archduel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.Duel
import me.momonong.archduel.engine.Expedition

@Composable
internal fun ExpeditionScreen(route: Expedition, split: PaneSplit?, change: (Expedition) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val report = route.duel.history.lastOrNull()
    val tile = Expedition.Tile.values()[route.position]
    val overview: @Composable () -> Unit = {
        Text("事件遠征", style = MaterialTheme.typography.headlineMedium, color = Paper, fontWeight = FontWeight.Bold)
        Text("供應線  ·  第 ${route.position} / ${Expedition.FINISH} 格", color = Mint)
        if (route.duel.outcome == Duel.Outcome.ACTIVE) {
            Text("點選路線就會出發。保住現金、避開超載，抵達終點。衝刺會跳過中間的事件。")
        }
        SupplyRoute(route.position)
        SystemMetrics(route.duel.stats, report?.before())
        FundMetrics(route.duel, report?.before())
    }
    val encounter: @Composable () -> Unit = {
        val heading = when (route.duel.outcome) {
            Duel.Outcome.HELD -> "補給交付成功"
            Duel.Outcome.OVERLOADED -> "遠征中斷・系統超載"
            Duel.Outcome.BANKRUPT -> "遠征中斷・現金用盡"
            else -> if (report == null) "選擇第一站" else "抵達${tile.title}"
        }
        Text(heading, style = MaterialTheme.typography.titleLarge, color = Amber, fontWeight = FontWeight.Bold)
        Text(tile.story, color = Paper)
        if (report != null) {
            val sprint = route.trail.last() == '2'
            Text("事件現金 ${signed(tile.cash)}  ·  壓力 ${signed(tile.pressure)}" +
                if (sprint) "  ·  衝刺路費 −3" else "", color = Amber)
            Text(report.modelReason(), color = Muted, style = MaterialTheme.typography.bodyMedium)
            Text(report.fundReason(), color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        if (route.duel.outcome == Duel.Outcome.ACTIVE) {
            for (steps in 1..minOf(2, Expedition.FINISH - route.position)) {
                val move = route.preview(steps)
                Surface(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    change(route.travel(steps))
                }, color = PanelRaised, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (steps == 1) "前進 1 格" else "衝刺 2 格", color = Mint, fontWeight = FontWeight.Bold)
                        Text(move.destination().title, style = MaterialTheme.typography.titleMedium, color = Paper)
                        Text(move.destination().story, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text("事件淨現金 ${signed(move.cash())}  ·  壓力 ${signed(move.pressure())}" +
                            if (steps == 2) "（含路費 3）" else "", color = Amber, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else Button(onClick = { change(Expedition.start()) }) { Text("再走一次") }
    }
    key(route.trail) {
        if (split == null) ScrollPane(Modifier.fillMaxSize()) { overview(); encounter() }
        else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) {
            ScrollPane(Modifier.width(split.left.dp).fillMaxHeight()) { overview() }
            Spacer(Modifier.width(split.gap.dp))
            ScrollPane(Modifier.weight(1f).fillMaxHeight()) { encounter() }
        }
    }
}

private fun signed(value: Int) = if (value > 0) "+$value" else value.toString()

@Composable
private fun ScrollPane(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}
