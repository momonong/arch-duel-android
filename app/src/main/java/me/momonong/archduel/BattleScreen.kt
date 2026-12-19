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

@Composable
internal fun BattleScreen(
    session: PlaySession, split: PaneSplit?, onChange: (PlaySession) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val game = session.duel
    val report = game.history.lastOrNull().takeIf { session.reviewing }
    val stage = report?.stage() ?: game.stage()
    val number = if (report == null) game.history.size + 1 else game.history.size
    val onPrimary = {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onChange(if (session.reviewing) session.advance() else session.settle())
    }
    // Start each new decision or report at its heading even when the previous page was scrolled.
    key(number, session.reviewing) {
        val mission: @Composable () -> Unit = {
            val defense = session.action?.let { game.forecast(stage, it) }
            Situation(stage, number, game.outcome, session.reviewing, game.roundCount(),
                report?.incoming() ?: defense?.incoming() ?: stage.pressure,
                report?.defended() ?: defense?.relief(), defense?.let {
                    "行動花費 ${it.actionCost()} 點。" + it.detail()
                })
        }
        val model: @Composable (Boolean) -> Unit = { wide ->
            if (report != null) Diagnosis("模型診斷", report.action().label, report.modelReason(), Mint)
            else ChoiceSection("模型行動", Mint, game.actions(stage), session.action, wide,
                label = { it.label }, hint = { it.hint }, detail = { "成本 ${game.forecast(stage, it).actionCost()}" }) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(session.copy(action = it))
            }
        }
        val funds: @Composable (Boolean) -> Unit = { wide ->
            if (report != null) Diagnosis("風控診斷", report.allocation().label, report.fundReason(), Amber)
            else ChoiceSection("風控配置", Amber, Duel.Allocation.values().asList(), session.allocation,
                wide, label = { it.label }, hint = { it.hint }) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(session.copy(allocation = it))
            }
        }
        if (split == null) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    mission()
                    model(false)
                    funds(false)
                    SystemMetrics(game.stats, report?.before())
                    FundMetrics(game, report?.before())
                }
                PrimaryAction(session, onPrimary)
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(split.left.dp).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    mission()
                    SystemMetrics(game.stats, report?.before())
                    model(true)
                }
                Spacer(Modifier.width(split.gap.dp))
                Column(Modifier.weight(1f).fillMaxHeight().padding(end = 20.dp)) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        FundMetrics(game, report?.before())
                        funds(true)
                    }
                    PrimaryAction(session, onPrimary, compact = false)
                }
            }
        }
    }
}

@Composable
private fun PrimaryAction(session: PlaySession, onClick: () -> Unit, compact: Boolean = true) {
    val selecting = !session.reviewing
    val finished = session.duel.outcome != Duel.Outcome.ACTIVE
    val buttonText = when {
        selecting -> "結算回合"
        finished -> "重開新局"
        else -> "下一回合"
    }
    Column {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(horizontal = if (compact) 16.dp else 0.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (selecting) Text(when {
                session.ready -> "已選好兩項"
                session.action == null && session.allocation == null -> "模型、風控各選一項"
                session.action == null -> "再選模型行動"
                else -> "再選風控配置"
            },
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Muted)
            Button(onClick, enabled = session.ready || session.reviewing,
                modifier = if (selecting) Modifier.widthIn(min = 142.dp).heightIn(min = 48.dp)
                else Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink,
                    disabledContainerColor = PanelRaised, disabledContentColor = Muted)) {
                Text(buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}
