package me.momonong.archduel

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import me.momonong.archduel.engine.CampDrill

internal class DrillBook(context: Context) {
    private val prefs = context.getSharedPreferences("camp_drill_v1", Context.MODE_PRIVATE)
    var step by mutableStateOf(CampDrill.values().firstOrNull { it.name == prefs.getString("step", null) } ?: CampDrill.ORDER)
        private set
    var active by mutableStateOf(prefs.getBoolean("active", false))
        private set
    val seen get() = prefs.contains("step")

    fun enter() {
        if (!active && step == CampDrill.REPORT) move(CampDrill.ORDER)
        active = true
        prefs.edit { putBoolean("active", true); putString("step", step.name) }
    }

    fun leave() {
        active = false
        prefs.edit { putBoolean("active", false) }
    }

    fun move(next: CampDrill) {
        if (next == step) return
        step = next
        prefs.edit { putString("step", next.name) }
    }
}

@Composable
internal fun CampDrillScreen(split: PaneSplit?, book: DrillBook, leave: () -> Unit, finish: () -> Unit, enterMill: () -> Unit, begin: () -> Unit) {
    val step = book.step
    val before = CampDrill.simulate(false)
    val after = CampDrill.simulate(true)
    var hint by rememberSaveable(step.name) { mutableStateOf("") }
    val scene: @Composable () -> Unit = {
        Text("第 0 關　營地出貨", color = Mint, style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(progress = { (step.ordinal + 1) / 4f }, modifier = Modifier.fillMaxWidth())
        Text("第 ${step.ordinal + 1} 步，共 4 步", color = Muted, style = MaterialTheme.typography.labelLarge)
        WorldDistrictArt(WorldRegion.CAMP, Modifier.fillMaxWidth().height(88.dp))
        Text(when (step) {
            CampDrill.ORDER -> "接下補給單"
            CampDrill.EVIDENCE -> "找出哪張桌在等"
            CampDrill.DISPATCH -> "讓車隊準時出發"
            CampDrill.REPORT -> "補給車準時出發了"
        }, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(when (step) {
            CampDrill.ORDER -> "車隊還有 ${CampDrill.DEADLINE} 拍就要出發。你有兩張工作桌，要裝完 ${CampDrill.CRATES} 箱補給。先接單，再查是哪裡塞住。"
            CampDrill.EVIDENCE -> "上一批等了 ${before.beats()} 拍。哪一份紀錄能告訴你，是兩桌都忙，還是只有一桌在做？"
            CampDrill.DISPATCH -> "兩桌可以同時開工，每桌每 2 拍裝好一箱。根據你引用的紀錄，試著改派這批貨。"
            CampDrill.REPORT -> "同樣是 ${CampDrill.CRATES} 箱，從 ${before.beats()} 拍縮短到 ${after.beats()} 拍。多用了一張原本閒置的桌子，最後一箱剛好趕上車。"
        })
    }
    val controls: @Composable () -> Unit = {
        if (hint.isNotEmpty()) Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Amber)
        when (step) {
            CampDrill.ORDER -> {
                CaseBlock("練習規則", "你可以試錯、離開或重玩。練習使用自己的存檔。")
                Button({ book.move(step.accept()) }, Modifier.fillMaxWidth()) { Text("接單，查看線索") }
            }
            CampDrill.EVIDENCE -> {
                CaseBlock("交貨單", "上一批共交了 ${CampDrill.CRATES} 箱。")
                BenchRecord("分桌紀錄", before)
                OutlinedButton({ book.move(step.cite(false)); hint = "總箱數看不出是哪桌在等。看看分桌紀錄裡的 0 箱，再選一次。" }, Modifier.fillMaxWidth()) { Text("引用交貨單") }
                Button({ book.move(step.cite(true)) }, Modifier.fillMaxWidth()) { Text("引用分桌紀錄") }
            }
            CampDrill.DISPATCH -> {
                BenchRecord("已引用的分桌紀錄", before)
                OutlinedButton({ book.move(step.dispatch(false)); hint = "實跑用了 ${before.beats()} 拍，錯過發車。甲桌還在裝貨時，乙桌是空的。試試把箱子分過去。" },
                    Modifier.fillMaxWidth()) { Text("全部交給甲桌") }
                Button({ book.move(step.dispatch(true)) }, Modifier.fillMaxWidth()) { Text("兩桌各派 ${after.left()} 箱") }
            }
            CampDrill.REPORT -> {
                BenchRecord("結算　${after.beats()} 拍完成", after)
                CaseBlock("花房來了急單", "車上有六朵花。先親手分兩箱，再讓小機器人接班。")
                Button(enterMill, Modifier.fillMaxWidth()) { Text("去花房教機器人") }
                OutlinedButton(begin, Modifier.fillMaxWidth()) { Text("開始 AI 1.1・消失的準確率") }
                Button(finish, Modifier.fillMaxWidth()) { Text("回章節大廳") }
                OutlinedButton({ book.move(CampDrill.ORDER) }, Modifier.fillMaxWidth()) { Text("再練一次") }
            }
        }
        if (step != CampDrill.REPORT) TextButton(leave) { Text("暫停練習") }
    }
    key(step) {
        val gap = Arrangement.spacedBy(10.dp)
        if (split == null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = gap) {
                scene()
                controls()
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(split.left.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = gap) { scene() }
                Spacer(Modifier.width(split.gap.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = gap) { controls() }
            }
        }
    }
}

@Composable
private fun BenchRecord(title: String, run: CampDrill.Run) {
    Surface(shape = MaterialTheme.shapes.medium, color = Panel) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Mint, style = MaterialTheme.typography.titleSmall)
            for ((label, crates) in listOf("甲桌" to run.left(), "乙桌" to run.right())) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, Modifier.weight(1f))
                    repeat(CampDrill.CRATES) { slot ->
                        Spacer(Modifier.size(15.dp).background(if (slot < crates) Amber else PanelRaised,
                            MaterialTheme.shapes.small))
                    }
                    Text("${crates} 箱", color = Paper)
                }
            }
        }
    }
}
