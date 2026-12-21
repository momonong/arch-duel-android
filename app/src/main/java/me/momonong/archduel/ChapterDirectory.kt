package me.momonong.archduel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.momonong.archduel.engine.CaseLibrary
import me.momonong.archduel.engine.Mission

private data class Stage(val number: String, val screen: ChapterScreen, val focus: String,
    val lessonId: String = screen.id, val title: String = screen.title)

private data class StageProgress(val label: String, val available: Boolean = true)

private fun missionStage(mission: Mission) =
    Stage(mission.code, requireNotNull(ChapterScreen.fromId(mission.id)), mission.topic)

private val mainStages = listOf(
    Stage("1.1", ChapterScreen.BASELINE, "找出上線後失效的線索", "samples", CaseLibrary.lesson("samples").title()),
    Stage("1.2", ChapterScreen.BASELINE, "選出能用的量測", "reduction", CaseLibrary.lesson("reduction").title()),
    Stage("1.3", ChapterScreen.BASELINE, "讓新批至少命中 10 朵", "baseline", CaseLibrary.lesson("baseline").title()),
    missionStage(Mission.SPATIAL),
    missionStage(Mission.KERNEL),
    missionStage(Mission.SKIP),
    missionStage(Mission.DETECTION),
    Stage("4.1", ChapterScreen.MOE, "路由偏斜、專家佇列"),
    Stage("6.2", ChapterScreen.KV, "上下文長度、顯存容量"),
)
private val marketStages = listOf(
    Stage("M1.1", ChapterScreen.MARKET, "K 線、收盤賣壓"),
    missionStage(Mission.OSCILLATION),
    missionStage(Mission.INSTITUTION),
    missionStage(Mission.VALUATION),
    missionStage(Mission.NEWS),
    Stage("M3.1", ChapterScreen.FRICTION, "換手、滑價與交易成本"),
    missionStage(Mission.BACKTEST),
    missionStage(Mission.DRAWDOWN),
)
private val sideStages = listOf(
    Stage("1", ChapterScreen.DUEL, "模型與風控的回合攻防"),
    Stage("2", ChapterScreen.EXPEDITION, "路線選擇、節點事件"),
)
private val caseStages = (mainStages + marketStages).associateBy { it.lessonId }
private val mainChapters = CaseLibrary.chapters().filter { it.track() == CaseLibrary.Track.SYSTEMS }
private val marketChapters = CaseLibrary.chapters().filter { it.track() == CaseLibrary.Track.MARKET }

private val WorldRegion.accent: Color get() = if (this == WorldRegion.MARKET) Amber else Mint
private val WorldRegion.board: String get() = when (this) {
    WorldRegion.CAMP -> "AI・修復模型與系統"
    WorldRegion.MARKET -> "投資・練習決策與風控"
    WorldRegion.RUINS -> "DSA・推理與面試"
}
private val WorldRegion.badge: String get() = when (this) {
    WorldRegion.CAMP -> "quest"
    WorldRegion.MARKET -> "raid"
    WorldRegion.RUINS -> "module"
}

@Composable
internal fun ChapterDirectory(split: PaneSplit?, book: CaseBook, recent: ChapterScreen?,
    hasDuelSave: Boolean, hasRouteSave: Boolean, open: (ChapterScreen) -> Unit, startDrill: () -> Unit) {
    var showingMap by rememberSaveable { mutableStateOf(false) }
    val region = WorldRegion.entries.firstOrNull { it.world.id == book["world.last"] }
        ?: if (marketStages.any { it.screen == recent }) WorldRegion.MARKET else WorldRegion.CAMP
    var mainStop by rememberSaveable { mutableStateOf(mainChapters.first().id()) }
    var marketStop by rememberSaveable { mutableStateOf(marketChapters.first().id()) }
    val stagesScroll = rememberScrollState()
    val mapScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val selectRegion: (WorldRegion) -> Unit = { destination ->
        if (region != destination) {
            book.put("world.last", destination.world.id)
            scope.launch {
                stagesScroll.scrollTo(0)
                mapScroll.scrollTo(0)
            }
        }
    }
    val status: (Stage) -> StageProgress = { stage ->
        val screen = stage.screen
        when (stage.lessonId) {
            "samples" -> if (book["baseline.samplesDone"] == "yes") StageProgress("已完成") else StageProgress("可開始")
            "reduction" -> when {
                book["baseline.reductionDone"] == "yes" -> StageProgress("已完成")
                book["baseline.samplesDone"] != "yes" -> StageProgress("先完成 1.1", available = false)
                else -> StageProgress("可開始")
            }
            "baseline" -> when {
                book["baseline.cleared"] == "yes" -> StageProgress("已通關")
                book["baseline.reductionDone"] != "yes" -> StageProgress("先完成 1.2", available = false)
                else -> StageProgress("可開始")
            }
            else -> StageProgress(when {
                screen == ChapterScreen.DUEL && hasDuelSave -> "有存檔"
                screen == ChapterScreen.EXPEDITION && hasRouteSave -> "有存檔"
                screen == ChapterScreen.MARKET && book["market.decision"].isNotEmpty() -> "已結算"
                book["${screen.id}.cleared"] == "yes" -> "已通關"
                screen == ChapterScreen.MOE && book["moe.unlocked"] == "yes" -> "已解鎖模組"
                book["${screen.id}.citation"].isNotEmpty() -> "已引用"
                else -> "未開始"
            })
        }
    }
    val openStage: (Stage) -> Unit = { stage ->
        if (stage.screen == ChapterScreen.BASELINE) book.put("baseline.section", stage.lessonId)
        open(stage.screen)
    }
    val stages: @Composable (Modifier) -> Unit = { pane ->
        Column(pane.verticalScroll(stagesScroll).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LobbyHero(region, book, recent, selectRegion, open, startDrill)
            val availableStages = when (region) {
                WorldRegion.CAMP -> mainStages
                WorldRegion.MARKET -> marketStages
                WorldRegion.RUINS -> sideStages
            }
            DistrictHeader(region)
            if (region != WorldRegion.RUINS) {
                val completed = availableStages.count { status(it).label in listOf("已通關", "已完成", "已結算") }
                Text("本區進度　$completed / ${availableStages.size}", color = region.accent, fontWeight = FontWeight.Bold)
            }
            if (region == WorldRegion.RUINS) {
                TowerEntrance(book) { open(ChapterScreen.TOWER) }
                Text("0F 從找鑰匙開始。1F、2F 先解題，再用兩步指令教守衛怎麼做。", color = Muted)
                Text("額外玩法・獨立存檔", color = Muted, style = MaterialTheme.typography.labelLarge)
            }
            for (stage in availableStages) StageRow(stage, region.accent, status(stage), openStage)
        }
    }
    val map: @Composable (Modifier) -> Unit = { pane ->
        Column(pane.verticalScroll(mapScroll).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("章節地圖", Modifier.weight(1f).semantics { heading() }, color = Paper,
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                CaseLibraryAccess(book)
            }
            if (split == null) {
                WorldRegionSelector(region, selectRegion)
            }
            if (region == WorldRegion.RUINS) {
                TowerEntrance(book) { open(ChapterScreen.TOWER) }
                Text("額外玩法・獨立存檔", color = Muted)
                DistrictHeader(region)
                for (stage in sideStages) StageRow(stage, region.accent, status(stage), openStage)
            } else {
                ChapterAtlas(region, if (region == WorldRegion.CAMP) mainStop else marketStop,
                    select = { if (region == WorldRegion.CAMP) mainStop = it else marketStop = it },
                    status = status, open = openStage)
            }
        }
    }
    if (split == null) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!showingMap, { if (!showingMap) scope.launch { stagesScroll.animateScrollTo(0) }; showingMap = false }, { Text("選擇舞台") }, Modifier.weight(1f).heightIn(min = 48.dp))
                FilterChip(showingMap, { showingMap = true }, { Text("章節地圖") }, Modifier.weight(1f).heightIn(min = 48.dp))
            }
            val body = Modifier.weight(1f).fillMaxWidth()
            if (showingMap) map(body) else stages(body)
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            stages(Modifier.width(split.left.dp))
            Spacer(Modifier.width(split.gap.dp))
            map(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LobbyHero(region: WorldRegion, book: CaseBook, recent: ChapterScreen?, select: (WorldRegion) -> Unit,
    open: (ChapterScreen) -> Unit, startDrill: () -> Unit) {
    Surface(color = Panel, shape = CutCornerShape(topEnd = 18.dp, bottomStart = 12.dp),
        border = BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(108.dp)) {
                WorldScene(region, Modifier.matchParentSize(), trophy = book.won(region.world))
                Surface(Modifier.padding(10.dp).align(Alignment.TopStart),
                    color = Panel, shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp)) {
                    val medals = WorldRegion.entries.count { book.won(it.world) }
                    val solved = WorldRegion.entries.count { book.independent(it.world) }
                    Text("章節大廳   ★ $medals / 3   獨立 $solved / 3", Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        .semantics { heading() }, color = Paper, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorldRegionSelector(region, select)
                WorldPortal(region, book) { open(region.world) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val local = recent?.takeIf { item ->
                        when (region) {
                            WorldRegion.CAMP -> mainStages.any { it.screen == item }
                            WorldRegion.MARKET -> marketStages.any { it.screen == item }
                            WorldRegion.RUINS -> false
                        }
                    }
                    if (local != null) {
                        val accent = region.accent
                        Button(onClick = { open(local) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Panel)) {
                            Text("繼續 ${local.title}")
                        }
                    } else {
                        val first = when (region) {
                            WorldRegion.CAMP -> ChapterScreen.BASELINE
                            WorldRegion.MARKET -> ChapterScreen.MARKET
                            WorldRegion.RUINS -> ChapterScreen.TOWER
                        }
                        Button({ open(first) }, Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(when (region) {
                                WorldRegion.CAMP -> "開始 AI 任務"
                                WorldRegion.MARKET -> "開始投資任務"
                                WorldRegion.RUINS -> "進入試煉塔"
                            })
                        }
                    }
                    TextButton(onClick = startDrill, modifier = Modifier.heightIn(min = 48.dp)) { Text("第 0 關・新手帶跑") }
                }
            }
        }
    }
}

@Composable
private fun DistrictHeader(region: WorldRegion) {
    Surface(color = PanelRaised, modifier = Modifier.fillMaxWidth(),
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WorldDistrictArt(region, Modifier.width(78.dp).height(72.dp))
            Column(Modifier.weight(1f).padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(region.board, Modifier.semantics { heading() }, color = Paper,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(region.district, color = region.accent, style = MaterialTheme.typography.labelLarge)
            }
            PixelBadge(region.badge, Modifier.padding(end = 10.dp).size(25.dp))
        }
    }
}

@Composable
private fun StageRow(stage: Stage, accent: Color, progress: StageProgress, open: (Stage) -> Unit) {
    val completed = progress.label == "已通關" || progress.label == "已完成" || progress.label == "已結算"
    Surface(onClick = { open(stage) }, enabled = progress.available, color = Panel,
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp), border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Row(Modifier.heightIn(min = 54.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = if (completed) accent else PanelRaised, shape = CutCornerShape(topEnd = 4.dp)) {
                Text(stage.number, Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (completed) Panel else accent)
            }
            Column(Modifier.weight(1f)) {
                Text(stage.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = if (progress.available) Paper else Muted)
                Text(stage.focus, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Text(progress.label, Modifier.widthIn(max = 76.dp), style = MaterialTheme.typography.labelSmall,
                color = if (!progress.available || progress.label == "未開始") Muted else accent)
        }
    }
}

@Composable
private fun ChapterAtlas(region: WorldRegion, selected: String, select: (String) -> Unit,
    status: (Stage) -> StageProgress, open: (Stage) -> Unit) {
    val chapters = if (region == WorldRegion.CAMP) mainChapters else marketChapters
    val stops = remember(chapters) {
        chapters.mapIndexed { index, chapter ->
            val marker = if (chapter.track() == CaseLibrary.Track.SYSTEMS) "Ch.${index + 1}" else "市 ${index + 1}"
            AtlasStop(chapter.id(), marker, "$marker ${chapter.title()}", chapter.lessons().any { it.playable() })
        }
    }
    val index = stops.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val currentStop = stops[index]
    val detailAnchor = remember { BringIntoViewRequester() }
    var selections by remember { mutableIntStateOf(0) }
    LaunchedEffect(selections) {
        if (selections > 0) {
            withFrameNanos { }
            detailAnchor.bringIntoView()
        }
    }
    DistrictHeader(region)
    AtlasTrail(stops, currentStop.id, region.accent) {
        select(it)
        selections++
    }
    ChapterDetail(chapters[index], currentStop, region.accent, status, open, Modifier.bringIntoViewRequester(detailAnchor))
}

@Composable
private fun ChapterDetail(chapter: CaseLibrary.Chapter, stop: AtlasStop, accent: Color,
    status: (Stage) -> StageProgress, open: (Stage) -> Unit, modifier: Modifier = Modifier) {
    Surface(color = PanelRaised, modifier = Modifier.fillMaxWidth(),
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stop.title, Modifier.semantics { heading() }, color = Paper,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (stop.playable) "可遊玩" else "規劃中", color = if (stop.playable) accent else Muted,
                    style = MaterialTheme.typography.labelLarge)
            }
            for (lesson in chapter.lessons()) {
                val stage = caseStages[lesson.id()]
                if (lesson.playable() && stage != null) {
                    StageRow(stage, accent, status(stage), open)
                } else {
                    Text(if (stop.playable) "規劃中 · ${lesson.title()}" else lesson.title(),
                        Modifier.padding(horizontal = 4.dp), color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
