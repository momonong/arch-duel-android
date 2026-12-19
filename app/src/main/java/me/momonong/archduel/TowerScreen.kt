package me.momonong.archduel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.momonong.archduel.engine.TowerTrial
import me.momonong.archduel.engine.TowerTrial.Room
import kotlin.random.Random

internal const val TRIAL = "tower.0.v1"
internal const val PASSED = "tower.0.passed"
internal val Room.title get() = when (this) {
    Room.CHESTS -> "守衛的鑰匙"
    Room.HALL -> "寶箱長廊"
    Room.RACE -> "四人的競速場"
    Room.PACK -> "旅人的背包"
    Room.INTERVIEW -> "守衛的英文面試"
    Room.CLEAR -> "取得冒險者徽章"
}

@Composable
internal fun TowerEntrance(book: CaseBook, enter: () -> Unit) {
    val trial = TowerTrial.restore(book[TRIAL])
    val count = me.momonong.archduel.engine.TowerProblem.values().count { book.log(it).stars() >= 2 }
    val caption = when {
        count > 0 -> "已突破 $count / 10　繼續挑戰"
        book[PASSED] == "yes" -> "1F 能量石　2F 記憶圖書館"
        trial.room() == Room.CLEAR -> "已通關　重玩或面試練習"
        book[TRIAL].isBlank() -> "從 0F 開始・不用寫程式"
        else -> "繼續　" + trial.room().title
    }
    Surface(enter, Modifier.fillMaxWidth(), color = TowerNight, shape = MaterialTheme.shapes.large) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TowerSky(Modifier.width(104.dp).height(70.dp), book[PASSED] == "yes")
            Column(Modifier.weight(1f).padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("演算法試煉塔  0–2F", color = Torch, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(caption, color = Panel, style = MaterialTheme.typography.bodyMedium)
            }
            Text("›", Modifier.padding(end = 14.dp), color = Torch, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
internal fun GroundFloor(split: PaneSplit?, book: CaseBook, exit: () -> Unit, ascend: () -> Unit) {
    val raw = book[TRIAL]
    val run = remember(raw) { TowerTrial.restore(raw) }
    val room = run.room()
    val haptics = LocalHapticFeedback.current
    val update: (TowerTrial) -> Unit = { next ->
        if (run != next && book[TRIAL] == raw) {
            if (next.room() == Room.CLEAR) book.putAll(TRIAL to next.save(), PASSED to "yes")
            else book.put(TRIAL, next.save())
            if (next.solved() && !run.solved()) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            else if (run.order() != next.order()) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val intro: @Composable () -> Unit = {
        val step = (room.ordinal + 1).coerceAtMost(5)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("0F  演算法試煉塔", color = Mint, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text((if (run.challenge()) "挑戰" else "劇情") + "  $step / 5", color = Muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { i ->
                Spacer(Modifier.weight(1f).height(5.dp).background(if (i < step) Mint else PanelRaised))
            }
        }
        Surface(shape = MaterialTheme.shapes.medium, color = TowerNight) {
            TowerSky(Modifier.fillMaxWidth().height(if (split != null) 136.dp else 94.dp), room == Room.CLEAR)
        }
        Text(room.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Text(when (room) {
            Room.CHESTS -> "守衛「五個寶箱裡藏著一把鑰匙。點一個箱子試試，每開一箱花 1 點體力。」"
            Room.HALL -> "這次有 ${run.hallSize()} 箱，鑰匙在最後一箱。讓守衛從左到右，一次開一箱。"
            Room.RACE -> "拖動滑桿增加資料量，看看誰的工作量長得最快。每個角色示範一種不同的任務。"
            Room.PACK -> "你只需要找到鑰匙。試背兩種背包，看看搜尋結束時，各自要多帶幾格記憶。"
            Room.INTERVIEW -> "從頭逐格找，最壞情況要花多少時間？\nWhat is the worst-case time complexity of linear search?"
            Room.CLEAR -> "你用 ${run.order().length} 點體力找到鑰匙，也走完了 ${run.hallSize()} 箱的最壞情況。"
        }, style = if (room == Room.INTERVIEW) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
    }
    val controls: @Composable () -> Unit = {
        when (room) {
            Room.CHESTS -> ChestRoom(run, update)
            Room.HALL -> HallRoom(run, update)
            Room.RACE -> RaceRoom(run, update)
            Room.PACK -> PackRoom(run, update)
            Room.INTERVIEW -> InterviewRoom(run, update)
            Room.CLEAR -> TrialReport(update, exit, ascend, run.challenge())
        }
        if (room != Room.CLEAR) {
            TextButton(exit, Modifier.heightIn(min = 48.dp)) { Text("暫停並回塔圖") }
        }
    }
    val play: @Composable (Modifier, Boolean) -> Unit = { modifier, withIntro ->
        Column(modifier) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (withIntro) intro()
                controls()
            }
            if (run.solved() && room != Room.CLEAR) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    TowerAction(when (room) {
                        Room.CHESTS -> "帶鑰匙進入長廊"
                        Room.HALL -> "進入競速場"
                        Room.RACE -> "領取背包"
                        Room.PACK -> "試答面試題"
                        else -> "領取冒險者徽章"
                    }) { update(run.next()) }
                }
            }
        }
    }
    key(room, run.challenge()) {
        if (split == null) play(Modifier.fillMaxSize(), true)
        else Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(split.left.dp).verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) { intro() }
            Spacer(Modifier.width(split.gap.dp))
            play(Modifier.weight(1f).fillMaxHeight(), false)
        }
    }
}

@Composable
internal fun TowerAction(label: String, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(label) }
}

@Composable
internal fun Lesson(title: String, text: String) {
    Surface(Modifier.fillMaxWidth(), color = Panel, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Mint, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun Answers(run: TowerTrial, options: List<Pair<String, String>>, hint: String,
    update: (TowerTrial) -> Unit) {
    val feedback = rememberFeedback()
    var wrong by rememberSaveable { mutableStateOf("") }
    if (wrong.isNotEmpty()) Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Coral)
    options.forEach { (value, label) ->
        OutlinedButton(onClick = {
            val checked = run.answer(value)
            if (checked.solved()) update(checked) else { feedback(false); wrong = value }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (wrong == value) Coral else Mint)) {
            Text(label)
        }
    }
}

@Composable
private fun InterviewRoom(run: TowerTrial, update: (TowerTrial) -> Unit) {
    if (run.solved()) {
        Lesson("答對了　O(n)", "The worst case is O(n) because we may have to check every item.")
        Text("你可以用自己的話再說一次。當鑰匙在最後一箱，最多就得檢查全部 n 箱。")
    } else {
        var translate by rememberSaveable { mutableStateOf(!run.challenge()) }
        if (translate) CaseBlock("中文提示", "線性搜尋最壞要花多少時間？想想長廊的寶箱數量如果加倍，最多要檢查幾箱。")
        else TextButton({ translate = true }) { Text("看中文提示") }
        Answers(run, listOf("O(1)", "O(log n)", "O(n)", "O(n²)").map { it to it },
            "這次沒有排序線索。如果有 100 箱，最後一箱才找到，守衛要檢查幾次？", update)
    }
}

@Composable
private fun TrialReport(update: (TowerTrial) -> Unit, exit: () -> Unit, ascend: () -> Unit, challenge: Boolean) {
    var seconds by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(seconds) {
        if (seconds > 0) {
            delay(1000)
            seconds--
        }
    }
    if (seconds == -1) {
        Lesson(if (challenge) "已通過變化挑戰" else "已完成引導", "你已練過線性搜尋、Big O、時間與額外空間。下一步是自己說清楚為什麼。")
        TowerAction("登上 1F・走失的信標", ascend)
        TextButton(exit) { Text("回試煉塔地圖") }
        OutlinedButton({ seconds = 45 }, Modifier.fillMaxWidth()) { Text("英文口說練習・45 秒") }
        OutlinedButton({ update(TowerTrial.challenge(Random.nextInt(5))) }, Modifier.fillMaxWidth()) {
            Text("隨機挑戰・換一批寶箱")
        }
        TextButton({ update(TowerTrial.story()) }) { Text("重玩劇情") }
    } else {
        Text("How would you find a key in unsorted chests? Explain your time and space costs.",
            style = MaterialTheme.typography.titleMedium)
        if (seconds > 0) {
            Text("剩餘 $seconds 秒", color = Mint, style = MaterialTheme.typography.headlineSmall)
            Text("請直接說出你的做法。練習只計時，說完可自行對照。")
            TowerAction("說完了，看參考回答") { seconds = 0 }
        } else {
            Lesson("對照三個重點", "I check the chests one by one. In the worst case I check all n chests, so it takes O(n) time. I only keep the current position, so I use O(1) extra space.")
            Text("你有提到逐箱檢查、最壞查完全部，以及只需記住當前位置嗎？")
            TowerAction("回到結算") { seconds = -1 }
        }
    }
}
