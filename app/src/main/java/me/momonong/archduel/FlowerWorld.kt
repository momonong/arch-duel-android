package me.momonong.archduel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.FlowerMill
import me.momonong.archduel.engine.MillAudit
import me.momonong.archduel.engine.FlowerMill.Lens
import me.momonong.archduel.engine.FlowerMill.Stage

private fun Lens.label(honey: Boolean) = when (this) {
    Lens.BOX -> "箱子顏色"
    Lens.STAMP -> "驗收章"
    Lens.LENGTH -> if (honey) "瓶身高度" else "花瓣長度"
    Lens.WEIGHT -> if (honey) "蜂蜜淨重" else "整枝重量"
}

private fun FlowerMill.Item.readout(lens: Lens, honey: Boolean, live: Boolean): String {
    val high = reading(lens, live) == 1
    return when (lens) {
        Lens.BOX -> if (high) "藍" else "黃"
        Lens.STAMP -> if (live) "空白" else if (high) "B" else "A"
        Lens.LENGTH -> if (honey) (if (high) "高" else "矮") else if (high) "長" else "短"
        Lens.WEIGHT -> if (honey) (if (high) "240g" else "120g") else if (high) "重" else "輕"
    }
}

@Composable
internal fun FlowerWorld(split: PaneSplit?, book: CaseBook, open: (ChapterScreen) -> Unit) {
    val world = ChapterScreen.MILL
    val saved = book.worldSave(world)
    if (saved.startsWith("A,")) {
        AuditPlay(split, book, remember(saved) { MillAudit.restore(saved) }, open)
        return
    }
    val m = remember(saved) { FlowerMill.restore(saved) }
    val honey = m.lot() == 1
    val sort = m.stage() == Stage.SORT
    val report = m.stage() == Stage.REPORT
    val lens = m.lens()
    val feedback = worldFeedback(book)
    fun move(next: FlowerMill) {
        if (next == m && !next.missed()) return
        feedback(when {
            next.missed() || next.stage() == Stage.REPORT && !next.passed() -> Cue.MISS
            next.passed() -> Cue.WIN
            next.sorted() > m.sorted() -> Cue.HIT
            else -> Cue.TAP
        }, if (sort) m.example(m.sorted()) else null)
        book.saveWorld(world, next.encode(), next.complete())
    }
    val title = if (honey) "蜂蜜急件" else "清晨花束"
    val bad = if (report) (0 until FlowerMill.SIZE).firstOrNull { m.prediction(it) != m.arrival(it).label() } else null
    val other = if (report) m.comparison() else null
    val example = other?.let { alt -> (0 until FlowerMill.SIZE).firstOrNull { alt.prediction(it) != alt.arrival(it).label() } }
    var inspected by rememberSaveable(saved) { mutableIntStateOf(bad ?: example ?: 0) }
    val item = when {
        sort -> m.example(m.sorted())
        report -> m.arrival(inspected)
        else -> m.example(0)
    }
    key(honey, sort, report) {
        QuestLayout(split, "花房自動線  ·  $title", { open(ChapterScreen.LOBBY) }, "大廳", scene = {
            WorldScene(WorldRegion.CAMP, Modifier.fillMaxWidth().height(144.dp), m.passed(), m to inspected, item, honey, motion = feedback.motion)
            if (sort) {
                Text("訂單 01　分好六朵花，讓小銅接班", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(FlowerMill.SIZE) { i ->
                        val filled = i < m.sorted()
                        val mark = if (filled) (if (m.example(i).label() == 0) "A" else "B")
                                   else if (i == m.sorted()) "▼" else "·"
                        val seen = i <= m.sorted()
                        val example = m.example(i)
                        val ink = if (filled) Panel else Paper
                        Column(Modifier.weight(1f).background(if (filled) Mint else PanelRaised, MaterialTheme.shapes.small)
                            .padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (seen) example.readout(Lens.BOX, false, false) + "箱" else "·",
                                color = ink, style = MaterialTheme.typography.labelMedium)
                            Text(if (seen) example.readout(Lens.LENGTH, false, false) + "瓣" else "·",
                                color = ink, style = MaterialTheme.typography.labelMedium)
                            Text(mark, color = ink, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (report) {
                Text("舊貨  ${m.trainingHits()} / 6        新貨  ${m.hits()} / 6",
                    color = if (m.passed()) Mint else Coral, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black)
                Text("小銅用${lens.label(honey)}分貨　✓ 正確　× 錯箱　– 缺資料", style = MaterialTheme.typography.bodyMedium)
                ReadingStrip(m, true, inspected) { inspected = it; feedback(Cue.TAP) }
                val clue = if (honey) "瓶身${item.readout(Lens.LENGTH, true, true)}，淨重 ${item.readout(Lens.WEIGHT, true, true)}"
                    else "花瓣${item.readout(Lens.LENGTH, false, true)}，整枝${item.readout(Lens.WEIGHT, false, true)}"
                Text("第 ${inspected+1} 件　${item.readout(Lens.BOX, honey, true)}箱，$clue", fontWeight = FontWeight.Bold)
                if (other != null) {
                    val predicted = other.prediction(inspected)
                    val hit = predicted == item.label()
                    Text("對照線用${other.lens().label(honey)}　舊貨 ${other.trainingHits()}/6 → 新貨 ${other.hits()}/6",
                        fontWeight = FontWeight.Bold, color = if (other.passed()) Mint else Coral)
                    Text("這件對照線送到 ${bin(predicted)}，訂單要 ${bin(item.label())}。${if (hit) "相符。" else "送錯了！"}點上排換一件看看。",
                        style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text(if (honey) "訂單 02　分出隨身裝和家庭裝" else "第二車到貨！讓小銅自己分箱。", fontWeight = FontWeight.Bold)
                Text(if (honey) "舊瓶矮的裝 120g，高的裝 240g。今天換了瓶型，兩種淨重照舊。"
                    else "小銅會從你分好的六朵花學規則。它只能裝一個感測器，新貨要全部送對箱。")
            }
        }, play = {
            when {
                sort -> {
                    val petal = item.readout(Lens.LENGTH, false, false)
                    Dispatch("第 ${m.sorted() + 1} 朵　花瓣$petal　·　${item.readout(Lens.BOX, false, false)}箱",
                        if (m.missed()) "這朵被退回了。看花瓣伸出來的長度，箱子的顏色可以先忽略。"
                        else "花店要把短花瓣做成胸花，長花瓣做成捧花。點下方的箱子分貨。",
                        if (m.missed()) Coral else Mint)
                }
                !report -> {
                    Text("點一個感測器試裝", color = Mint, fontWeight = FontWeight.Bold)
                    val choices = if (honey) listOf(Lens.LENGTH, Lens.BOX, Lens.STAMP, Lens.WEIGHT)
                        else listOf(Lens.BOX, Lens.STAMP, Lens.LENGTH, Lens.WEIGHT)
                    choices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { sensor ->
                                KeyPad(sensor.label(honey), Modifier.weight(1f), lens == sensor, Mint) { move(m.fit(sensor)) }
                            }
                        }
                    }
                    if (lens != null) {
                        Text("舊貨試分  ${m.trainingHits()} / 6　·　上排讀值，下排正確箱號", style = MaterialTheme.typography.bodyMedium)
                        ReadingStrip(m, false)
                        Text(if (lens == Lens.STAMP) "流程　到貨 → 分箱 → 店員蓋章" else
                            "相同讀值的舊貨，哪個箱號最多，小銅就選那一箱。", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                m.passed() -> {
                    Dispatch(if (honey) "★ 花房技師　兩張訂單都完成了" else "全數送達！小銅可以獨立上班了",
                        if (honey) "瓶型會換，淨重仍決定規格。模型用來判斷的線索叫特徵。換批次時，要檢查這條線索還在不在、還準不準。"
                        else "小銅從你分好的花束學規則，這叫監督式學習。舊貨箱色剛好跟花瓣長短一致，換包裝後，只看箱色便會送錯。")
                    if (honey) {
                        Text("學會了辨認可靠的特徵。下一單試著攔下舊機器會送錯的貨。")
                        TextButton({ move(FlowerMill.start()) }) { Text("再接一輪訂單") }
                        TextButton({ book.openBaseline(open) }) { Text("進入 AI 1.1・消失的準確率") }
                    }
                }
                else -> {
                    val detail = when (lens) {
                        Lens.STAMP -> "店員要等分完箱才蓋章。拿事後的答案教機器，舊貨當然滿分，新貨卻讀不到。這叫資料洩漏。"
                        Lens.BOX -> "店員重新配了箱子。箱色跟規格只是碰巧一起出現，包裝一換就失準。"
                        Lens.LENGTH -> "高瓶也能只裝半瓶。現在高矮和容量對不上了，看看訂單上哪個數字沒變。"
                        else -> "花梗上的水也會加重。拿重量猜花瓣長短，同樣重的兩朵可能去不同箱。"
                    }
                    val predicted = m.prediction(inspected)
                    val correct = predicted == item.label()
                    val result = when {
                        predicted < 0 -> "停線！六件都沒有驗收章"
                        correct -> "這件分對了，送到 ${bin(predicted)} 箱"
                        else -> "讀到「${item.readout(lens, honey, true)}」　送往 ${bin(predicted)}，應到 ${bin(item.label())}"
                    }
                    Dispatch(result, if (correct) "看看打 × 的貨。同一個感測器在哪裡猜錯了？" else detail,
                        if (correct) Mint else Coral)
                }
            }
        }, footer = {
            NextMove(m.guide(), Mint)
            if (sort) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorldButton("A  短瓣・胸花", Mint, Modifier.weight(1f)) { move(m.sort(0)) }
                    WorldButton("B  長瓣・捧花", Amber, Modifier.weight(1f)) { move(m.sort(1)) }
                }
            } else if (!report) {
                WorldButton(if (lens == null) "先試裝一個感測器" else "啟動產線・送出新貨", Mint,
                    enabled = lens != null) { move(m.ship()) }
            } else if (!m.complete()) {
                WorldButton(if (m.passed()) "接下一單・蜂蜜急件" else "換感測器，重跑這批", Mint) { move(m.next()) }
            } else {
                WorldButton("獨立挑戰・新訂單", Mint) {
                    feedback(Cue.TAP)
                    book.saveWorld(world, MillAudit.restore(book[AUDIT_HISTORY]).next().encode(), false)
                }
            }
        })
    }
}

private const val AUDIT_HISTORY = "world.flower-mill.lastAudit"

private fun CaseBook.openBaseline(open: (ChapterScreen) -> Unit) {
    put("baseline.section", "samples")
    open(ChapterScreen.BASELINE)
}

private fun Lens.route() = when (this) {
    Lens.BOX -> "黃箱送 A，藍箱送 B"
    Lens.LENGTH -> "矮瓶送 A，高瓶送 B"
    Lens.WEIGHT -> "120g 送 A，240g 送 B"
    Lens.STAMP -> "分箱後才蓋章"
}

@Composable
private fun AuditPlay(split: PaneSplit?, book: CaseBook, audit: MillAudit, open: (ChapterScreen) -> Unit) {
    val world = ChapterScreen.MILL
    val feedback = worldFeedback(book)
    val sent = audit.submitted()
    val selected = audit.flagged()
    val old = audit.oldLens()
    val sensor = audit.lens()
    fun move(next: MillAudit) {
        if (next == audit) return
        feedback(when {
            next.correct() -> Cue.WIN
            next.submitted() -> Cue.MISS
            else -> Cue.TAP
        })
        book.saveWorld(world, next.encode(), false, next.independent())
    }
    key(audit.id(), sent) {
        QuestLayout(split, "花房驗貨  ·  訂單 ${audit.id()}", { open(ChapterScreen.LOBBY) }, "大廳", scene = {
            val item = audit.parcel(if (sent) audit.wrongParcel() else selected.coerceAtLeast(0))
            WorldScene(WorldRegion.CAMP, Modifier.fillMaxWidth().height(106.dp), audit.correct(), audit, item, true, motion = feedback.motion)
            Dispatch("客戶要求　${audit.order().route()}", "舊機器　${old.route()}。舊貨都能分對，這批換了包裝。")
            if (!sent) {
                Text("① 哪一件會被舊機器送錯？", fontWeight = FontWeight.Bold)
                repeat(MillAudit.SIZE) { i ->
                    val p = audit.parcel(i)
                    val desc = listOf(Lens.BOX, Lens.LENGTH, Lens.WEIGHT).map { p.readout(it, true, true) }
                    KeyPad("第 ${i+1} 件　${desc[0]}箱　${desc[1]}瓶　${desc[2]}", Modifier.fillMaxWidth(),
                        selected == i, Mint) { move(audit.flag(i)) }
                }
            } else {
                Text("箱號對照　舊機器 → 你的機器 ／ 訂單", color = Muted, fontWeight = FontWeight.Bold)
                repeat(MillAudit.SIZE) { i ->
                    val p = audit.parcel(i)
                    val chosen = p.reading(sensor, true)
                    Text("第 ${i+1} 件　${bin(p.reading(old, true))}　→　${bin(chosen)}　／　${bin(p.label())}" +
                        if (selected == i) "　你攔的貨" else "",
                        color = if (chosen == p.label()) Mint else Coral, fontWeight = FontWeight.Bold)
                }
            }
        }, play = {
            if (!sent) {
                Text("② 用哪個感測器把整批分對？", fontWeight = FontWeight.Bold)
                Lens.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { lens ->
                            KeyPad(lens.label(true), Modifier.weight(1f), sensor == lens, Mint) { move(audit.fit(lens)) }
                        }
                    }
                }
                Text(if (audit.assisted()) "提示練習中。換一批可以再挑戰獨立通過。" else "兩項都判斷正確就算獨立通過。送出前都能改。", color = Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                val wrong = audit.wrongParcel()
                val mismatch = audit.parcel(wrong)
                val clue = mismatch.readout(old, true, true)
                val actual = mismatch.readout(audit.order(), true, true)
                val reason = if (sensor == Lens.STAMP) "分箱後才有驗收章，產線停住了。" else
                    "用${sensor.label(true)}分對 ${audit.hits(sensor)} / ${MillAudit.SIZE} 件。"
                val result = if (selected == wrong) "攔對了" else "漏掉了"
                Dispatch(when {
                    audit.independent() -> "✓ 獨立通過　整批送達"
                    audit.correct() -> "✓ 提示練習完成　整批送達"
                    else -> "驗貨結果　換一批再試"
                },
                    "$result！第 ${wrong+1} 件的${old.label(true)}是「$clue」，舊機器送去 ${bin(mismatch.reading(old, true))}。" +
                        "客戶看${audit.order().label(true)}，這件是「$actual」，應送 ${bin(mismatch.label())}。\n$reason",
                    if (audit.correct()) Mint else Coral)
                if (audit.correct()) Text(if (audit.independent()) "你用新貨驗證了舊規則。推薦接著查 AI 1.1 的資料洩漏。" else "你找出了失準的線索。換一批試著自己驗貨。")
                TextButton({ book.openBaseline(open) }) { Text("進入 AI 1.1・消失的準確率") }
                TextButton({
                    book.putAll(AUDIT_HISTORY to audit.encode(), "world.${world.id}.run" to FlowerMill.start().encode())
                }) { Text("回花房重練分貨") }
            }
        }, footer = {
            NextMove(audit.guide(), Mint, independent = !audit.assisted()) { move(audit.help()) }
            if (sent) WorldButton("換一批・獨立挑戰", Mint) { move(audit.next()) }
            else WorldButton(when {
                selected < 0 -> "先點選要攔下的貨"
                sensor == null -> "再選感測器"
                else -> "攔下第 ${selected+1} 件・啟動產線"
            }, Mint, enabled = audit.ready()) { move(audit.submit()) }
        })
    }
}

private fun bin(label: Int) = when (label) { 0 -> "A"; 1 -> "B"; else -> "–" }

@Composable
private fun ReadingStrip(m: FlowerMill, live: Boolean, selected: Int = -1, examine: (Int) -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(FlowerMill.SIZE) { i ->
            val item = if (live) m.arrival(i) else m.example(i)
            val hit = live && item.label() == m.prediction(i)
            val tone = if (!live) PanelRaised else if (hit) Mint else Coral
            val text = if (live) Panel else Paper
            val cell = Modifier.weight(1f).background(tone, MaterialTheme.shapes.small)
            val interactive = if (live) cell.clickable(role = Role.Button) { examine(i) }
                .semantics { contentDescription = "檢查第 ${i+1} 件" } else cell
            Column(interactive.then(if (i == selected) Modifier.border(3.dp, Paper, MaterialTheme.shapes.small)
                else Modifier).heightIn(min = 50.dp).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(item.readout(m.lens(), m.lot() == 1, live), style = MaterialTheme.typography.labelMedium, color = text)
                Text(if (!live) bin(item.label()) else if (hit) "✓" else if (m.prediction(i) < 0) "–" else "×",
                    color = text, fontWeight = FontWeight.Bold)
            }
        }
    }
}
