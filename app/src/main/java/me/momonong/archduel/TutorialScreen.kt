package me.momonong.archduel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import me.momonong.archduel.engine.TutorialPractice
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val titles = listOf("找到你的戰場", "用線索判讀瓶頸", "改裝預設組隊", "算一筆交易", "選擇第一個任務")
private val briefs = listOf(
    "點地圖上的地區，看各自能玩什麼。再打開右上角齒輪，找到重播教學的位置。",
    "先看現象，再決定要引用哪條證據。你的推斷會決定這支小隊怎麼出戰。",
    "主線通關可解鎖預設組隊。用相同一批 token 測試一次改裝，比較延遲與命中。",
    "副本先教一個觀念，再讓你下決定。從收據核對滑價、手續費和扣除成本後的損益。",
    "教學練習已做完。選要去的關卡；以後隨時可從右上角設定重新播放。",
)

@Composable
internal fun TutorialScreen(split: PaneSplit?, book: TutorialBook, onExit: () -> Unit,
    openMain: () -> Unit, openMarket: () -> Unit) {
    val state = book.progress
    val frames = remember(state.step) { TutorialPractice.briefing(state.step) }
    val frame = (state.answers["frame.${state.step}"]?.toIntOrNull() ?: 0).coerceIn(0, frames.lastIndex.coerceAtLeast(0))
    val nav: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                if (state.step == 5) book.finish() else book.skip()
                onExit()
            }) { Text(if (state.step == 5) "完成教學" else "跳過教學") }
            Spacer(Modifier.weight(1f))
            if (state.step > 1) OutlinedButton(onClick = book::previous) { Text("上一步") }
            if (state.step < 5) Button(onClick = book::next, enabled = state.ready) { Text("下一步") }
        }
    }
    val intro: @Composable () -> Unit = {
        Text("遊玩教學  ${state.step} / 5", color = Mint, style = MaterialTheme.typography.labelLarge)
        Text(titles[state.step - 1], Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = Paper)
        Text(briefs[state.step - 1], style = MaterialTheme.typography.bodyMedium, color = Paper)
        if (frames.isNotEmpty() && (state.step != 4 || split != null || !TutorialPractice.marketLearned(state.answers))) {
            TutorialBriefing(state.step, frames, frame, book::readFrame)
        }
    }
    val exercise: @Composable () -> Unit = {
        when (state.step) {
            1 -> TutorialMap(state, book::visit)
            in 2..4 -> TutorialPracticePane(state.step, state.answers, frame == frames.lastIndex, book::act)
            5 -> {
                Button(onClick = { book.finish(); openMain() }, modifier = Modifier.fillMaxWidth()) {
                    Text("開始主線第一章")
                }
                OutlinedButton(onClick = { book.finish(); openMarket() }, modifier = Modifier.fillMaxWidth()) {
                    Text("進入賺錢副本")
                }
            }
        }
    }
    key(state.step) {
        if (split == null) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) { intro(); exercise() }
                HorizontalDivider(color = Line)
                nav()
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(split.left.dp).fillMaxHeight()) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) { intro() }
                    nav()
                }
                Spacer(Modifier.width(split.gap.dp))
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) { exercise() }
            }
        }
    }
}

@Composable
private fun TutorialMap(state: TutorialProgress, visit: (WorldRegion) -> Unit) {
    WorldDistrictArt(state.region, Modifier.fillMaxWidth().height(100.dp))
    WorldRegionSelector(state.region, visit)
    val (mode, detail) = when (state.region) {
        WorldRegion.CAMP -> "主線討伐" to "在森林營地接案。從資料找證據，打贏後就能解鎖組隊。"
        WorldRegion.MARKET -> "賺錢副本" to "到港口練一段行情。先學怎麼讀盤，再下單算損益。"
        WorldRegion.RUINS -> "其他／實驗" to "在遺跡前哨玩防守對戰或事件遠征，這裡有獨立進度。"
    }
    CaseBlock(mode, detail)
    val remaining = buildList {
        WorldRegion.entries.filterNot { it in state.visited }.forEach { add(it.label) }
        if (!state.settingsSeen) add("右上角設定")
    }
    Text(if (remaining.isEmpty()) "三個地區與設定都看過了，可以前往下一步。"
        else "接著點選：" + remaining.joinToString("、"), color = Mint, fontWeight = FontWeight.Bold)
}
