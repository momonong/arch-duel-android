package me.momonong.archduel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.MissionBrief

@Composable
internal fun BriefedMission(brief: MissionBrief, split: PaneSplit?, book: CaseBook, content: @Composable () -> Unit) {
    val key = "${brief.id}.brief"
    val stage = book[key]
    // A returning player with a v0.4 draft or receipt resumes at the existing encounter.
    if (stage == "ready" || (stage.isEmpty() && listOf("citation","decision","result","submission","scout","hypothesis","pick")
            .any { book["${brief.id}.$it"].isNotEmpty() })) { content(); return }
    val next = stage == "briefing"
    val visual: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().height(146.dp)) {
            WorldDistrictArt(if (brief.market) WorldRegion.MARKET else WorldRegion.CAMP, Modifier.matchParentSize())
            Surface(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp), color = Panel,
                shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Paper)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelBadge(if (brief.market) "raid" else "monster", Modifier.size(32.dp))
                    Text(if (brief.market) "副本教學" else "戰前分鏡", Modifier.padding(start = 6.dp),
                        color = Paper, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    val page: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(if (next) "02 / 02" else "01 / 02", color = Muted)
            Text(if (next) brief.question else brief.title, color = Paper, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium)
            Text(if (next) brief.briefing else brief.concept, color = Paper)
            Button(onClick = { book.put(key, if (next) "ready" else "briefing") }) {
                Text(if (!next) "下一幕" else if (brief.market) "進盤練習" else "進入戰場")
            }
        }
    }
    if (split == null) Column { visual(); page() } else Row {
        Box(Modifier.width(split.left.dp)) { visual() }; Spacer(Modifier.width(split.gap.dp)); Box(Modifier.weight(1f)) { page() }
    }
}
