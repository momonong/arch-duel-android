package me.momonong.archduel

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.map
import me.momonong.archduel.engine.Expedition
import me.momonong.archduel.engine.Mission

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.DKGRAY),
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.DKGRAY))
        val fold = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this).map { layout ->
            layout.displayFeatures.filterIsInstance<FoldingFeature>()
                .firstOrNull { it.orientation == FoldingFeature.Orientation.VERTICAL }?.bounds
        }
        val progress = ProgressStore(this)
        val book = CaseBook(this)
        val tutorial = TutorialBook(this)
        val drill = DrillBook(this)
        if (shouldAutoStartTutorial(tutorial.active || drill.active, tutorial.seenBefore || drill.seen, book.hasSavedEntries() || progress.hasSavedProgress())) {
            drill.enter()
        }
        val restored = progress.load() ?: PlaySession().also {
            Toast.makeText(this, "存檔無法讀取，已開啟新局。", Toast.LENGTH_LONG).show()
        }
        val restoredRoute = progress.loadRoute() ?: Expedition.start().also {
            Toast.makeText(this, "遠征路線受損，已回到基地。", Toast.LENGTH_LONG).show()
        }
        val legacyExpedition = progress.inExpedition()
        val hasLegacyDuel = progress.hasDuelSave()
        val updates: UpdateViewModel by viewModels()
        setContent {
            val hinge by fold.collectAsStateWithLifecycle(initialValue = null)
            var session by remember { mutableStateOf(restored) }
            var route by remember { mutableStateOf(restoredRoute) }
            val screenState = rememberSaveableStateHolder()
            val navigation = ChapterNavigation.restore(book["screen"], book["recentMode"], legacyExpedition, hasLegacyDuel)
            val open: (ChapterScreen) -> Unit = { destination ->
                val next = navigation.open(destination)
                if (destination.isWorld) book.put("world.last", destination.id)
                book.putAll("screen" to next.screen.id, "recentMode" to next.recent?.id.orEmpty())
                if (destination == ChapterScreen.DUEL || destination == ChapterScreen.EXPEDITION) {
                    progress.selectExpedition(destination == ChapterScreen.EXPEDITION)
                }
            }
            val legacy = book[STUDY_ROUTE] == LEGACY
            val home = { book.put(STUDY_ROUTE, "") }
            BackHandler(enabled = legacy || book[STUDY_ROUTE].isNotEmpty()) {
                when {
                    !legacy -> home()
                    drill.active -> drill.leave()
                    !tutorial.active && navigation.screen == ChapterScreen.LOBBY -> home()
                    !tutorial.active -> open(ChapterScreen.LOBBY)
                    tutorial.step > 1 -> tutorial.previous()
                    else -> tutorial.skip()
                }
            }
            val vibration = book["settings.vibration"] != "off"
            val deviceHaptics = LocalHapticFeedback.current
            val haptics = if (vibration) deviceHaptics else SilentHaptics
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                ArchDuelTheme {
                    GameFrame(hinge, modeControl = {
                        if (legacy && !drill.active && !tutorial.active && navigation.screen != ChapterScreen.LOBBY && !navigation.screen.isWorld) {
                            TextButton(onClick = { open(ChapterScreen.LOBBY) }) { Text("章節") }
                        } else if (book[STUDY_ROUTE].isNotEmpty()) {
                            TextButton(onClick = home) { Text("課程") }
                        }
                    }, updateControl = {
                        UpdateControl(updates, vibration,
                            setVibration = { book.put("settings.vibration", if (it) "on" else "off") },
                            sounds = book["settings.worldSounds"] == "on",
                            setSounds = { book.put("settings.worldSounds", if (it) "on" else "off") },
                            highlightSettings = legacy && !drill.active && tutorial.active && tutorial.step == 1 && !tutorial.progress.settingsSeen,
                            onSettingsOpened = { if (legacy && !drill.active) tutorial.markSettingsSeen() },
                            startDrill = { book.put(STUDY_ROUTE, LEGACY); drill.enter() },
                            replayTutorial = { book.put(STUDY_ROUTE, LEGACY); if (drill.active) drill.leave(); tutorial.start() })
                    }) { split ->
                        if (!legacy) {
                            StudyDesk(split, book)
                        } else if (drill.active) {
                            CampDrillScreen(split, drill, leave = drill::leave, finish = {
                                drill.leave()
                                if (tutorial.active) tutorial.skip()
                                if (navigation.screen != ChapterScreen.LOBBY) open(ChapterScreen.LOBBY)
                            }, enterMill = {
                                drill.leave()
                                if (tutorial.active) tutorial.skip()
                                open(ChapterScreen.MILL)
                            }, begin = {
                                drill.leave()
                                if (tutorial.active) tutorial.skip()
                                book.put("baseline.section", "samples")
                                open(ChapterScreen.BASELINE)
                            })
                        } else if (tutorial.active) {
                            TutorialScreen(split, tutorial, onExit = {},
                                openMain = { open(ChapterScreen.BASELINE) }, openMarket = { open(ChapterScreen.MARKET) })
                        } else screenState.SaveableStateProvider(navigation.screen.id) {
                            when (navigation.screen) {
                                ChapterScreen.MILL -> FlowerWorld(split, book, open)
                                ChapterScreen.FUND -> HarborWorld(split, book, open)
                                ChapterScreen.VAULT -> RuneWorld(split, book, open)
                                ChapterScreen.TOWER -> TowerScreen(split, book) { open(ChapterScreen.LOBBY) }
                                ChapterScreen.BASELINE -> DataChapter(split, book, { open(ChapterScreen.SPATIAL) }) { open(ChapterScreen.LOBBY) }
                                ChapterScreen.SPATIAL, ChapterScreen.KERNEL, ChapterScreen.SKIP, ChapterScreen.DETECTION,
                                ChapterScreen.OSCILLATION, ChapterScreen.INSTITUTION, ChapterScreen.VALUATION,
                                ChapterScreen.NEWS, ChapterScreen.BACKTEST, ChapterScreen.DRAWDOWN ->
                                    MissionScreen(split, book, requireNotNull(Mission.find(navigation.screen.id)), open)
                                ChapterScreen.MOE -> MoeChapter(split, book, { open(ChapterScreen.KV) }) { open(ChapterScreen.LOBBY) }
                                ChapterScreen.MARKET -> MarketChapter(split, book, { open(ChapterScreen.OSCILLATION) }) { open(ChapterScreen.LOBBY) }
                                ChapterScreen.KV, ChapterScreen.FRICTION -> FieldChapter(navigation.screen.id, split, book, { open(if (navigation.screen == ChapterScreen.KV) ChapterScreen.LOBBY else ChapterScreen.BACKTEST) }) {
                                    open(ChapterScreen.LOBBY)
                                }
                                ChapterScreen.EXPEDITION -> ExpeditionScreen(route, split) { next ->
                                    progress.saveRoute(next)
                                    route = next
                                }
                                ChapterScreen.DUEL -> BattleScreen(session, split) { next ->
                                    progress.save(next)
                                    session = next
                                }
                                ChapterScreen.LOBBY -> ChapterDirectory(split, book, navigation.recent,
                                    progress.hasDuelSave(), route.trail.isNotEmpty(), open, drill::enter)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun shouldAutoStartTutorial(active: Boolean, seenBefore: Boolean, hasProfile: Boolean): Boolean =
    !active && !seenBefore && !hasProfile

private object SilentHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

internal enum class ChapterScreen(val id: String, val title: String) {
    LOBBY("cases", "章節大廳"),
    MILL("flower-mill", "花房自動線"),
    FUND("port-fund", "港口五日市"),
    VAULT("rune-vault", "雙石地城"),
    TOWER("tower", "演算法試煉塔"),
    BASELINE("baseline", "資料、降維與 Baseline"),
    SPATIAL("spatial", "消失的刮痕"),
    KERNEL("kernel", "封條兩端"),
    SKIP("skip", "接回消失的邊"),
    DETECTION("detection", "一格兩張工單"),
    OSCILLATION("oscillation", "兩張超賣單"),
    INSTITUTION("institution", "誰在買進"),
    VALUATION("valuation", "營收創高之後"),
    NEWS("news-impact", "鐘響後的公告"),
    BACKTEST("backtest", "倒流的獲利"),
    DRAWDOWN("drawdown", "風暴前的峰值"),
    MOE("moe", "MoE 專家佇列"),
    KV("kv", "KV Cache 容量戰"),
    MARKET("market", "K 線賣壓"),
    FRICTION("friction", "換手成本戰"),
    DUEL("duel", "防守對戰"),
    EXPEDITION("expedition", "事件遠征");

    val isWorld get() = this == MILL || this == FUND || this == VAULT
    val isCampaign get() = this != LOBBY && this != TOWER && !isWorld

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }
    }
}

internal data class ChapterNavigation(val screen: ChapterScreen, val recent: ChapterScreen?) {
    fun open(destination: ChapterScreen) = ChapterNavigation(
        destination, destination.takeIf { it.isCampaign } ?: recent,
    )

    companion object {
        fun restore(screenId: String, recentId: String, inExpedition: Boolean, hasDuelSave: Boolean): ChapterNavigation {
            val legacy = when {
                inExpedition -> ChapterScreen.EXPEDITION
                hasDuelSave -> ChapterScreen.DUEL
                else -> null
            }
            val recent = ChapterScreen.fromId(recentId)?.takeIf { it.isCampaign } ?: legacy
            val screen = ChapterScreen.fromId(screenId) ?: recent ?: ChapterScreen.LOBBY
            return ChapterNavigation(screen, screen.takeIf { it.isCampaign } ?: recent)
        }
    }
}
