package me.momonong.archduel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.DataCase
import me.momonong.archduel.engine.DataCase.Feature
import me.momonong.archduel.engine.DataCase.Hypothesis

private const val DATA_CASE = "baseline"

private val sampleGround = Color(0xFFF4E3C3)
private val sampleTrail = Color(0xFF96614A)

private enum class DataSection(val id: String) { SAMPLES("samples"), REDUCTION("reduction"), BASELINE("baseline") }

@Composable
private fun DataScore(title: String, trainCorrect: Int, trainTotal: Int, heldCorrect: Int, heldTotal: Int,
    accent: Color) {
    Surface(shape = MaterialTheme.shapes.medium, color = Panel,
        border = BorderStroke(1.dp, accent.copy(alpha = .5f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            DataScoreLine("訓練集", trainCorrect, trainTotal, accent)
            DataScoreLine("新批・保留集", heldCorrect, heldTotal, accent)
        }
    }
}

@Composable
private fun DataScoreLine(label: String, correct: Int, total: Int, accent: Color) {
    val fraction by animateFloatAsState(if (total > 0) correct.toFloat() / total else 0f, label = "命中率")
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Paper, style = MaterialTheme.typography.bodyMedium)
            Text("$correct / $total", color = accent, style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace)
        }
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            if (total > 0) {
                drawRect(Line)
                drawRect(accent, size = Size(size.width * fraction, size.height))
            }
        }
    }
}

private data class DataAttempt(val citation: String, val features: Set<Feature>, val hypothesis: Hypothesis) {
    fun encode() = "1|$citation|${features.joinToString(",") { it.name }}|${hypothesis.name}"

    companion object {
        fun decode(raw: String): DataAttempt? {
            val fields = raw.split('|')
            if (fields.size != 4 || fields[0] != "1") return null
            val selected = parseDataFeatures(fields[2])
            val inference = Hypothesis.entries.firstOrNull { it.name == fields[3] } ?: return null
            if (selected.isEmpty() || selected.size != fields[2].split(',').size ||
                DataCase.clues().none { it.id() == fields[1] }) return null
            return DataAttempt(fields[1], selected, inference)
        }
    }
}

private fun parseDataFeatures(raw: String): Set<Feature> {
    val stored = raw.split(',').toSet()
    return Feature.entries.filterTo(linkedSetOf()) { it.name in stored }
}

@Composable
internal fun DataChapter(split: PaneSplit?, book: CaseBook, advance: () -> Unit, exit: () -> Unit) {
    val section = when {
        book["baseline.samplesDone"] != "yes" -> DataSection.SAMPLES
        book["baseline.section"] == "baseline" && book["baseline.reductionDone"] != "yes" -> DataSection.REDUCTION
        else -> DataSection.entries.find { it.id == book["baseline.section"] } ?: DataSection.SAMPLES
    }
    val original = remember { DataCase.evaluate(DataCase.STARTER_FEATURES) }
    val selected = parseDataFeatures(book["baseline.features"])
    val hypothesis = Hypothesis.entries.find { it.name == book["baseline.hypothesis"] }
    val feedback = rememberFeedback()
    val previous = book["baseline.attempt"]
    val saved = remember(previous) { DataAttempt.decode(previous) }
    val verdict = remember(saved) { saved?.let { DataCase.assess(it.features, it.citation, it.hypothesis) } }
    val citation = book["baseline.citation"]
    val inspected = DataCase.supportsDiagnosis(citation)
    val samples = section == DataSection.SAMPLES
    val workshop = section == DataSection.REDUCTION
    val results = section == DataSection.BASELINE && saved != null && verdict != null
    var problem by rememberSaveable { mutableStateOf("") }
    fun go(target: DataSection) {
        book.put("baseline.section", target.id)
        problem = ""
    }
    val heading = when (section) {
        DataSection.SAMPLES -> "1.1　消失的準確率"
        DataSection.REDUCTION -> "1.2　只剩兩個插槽"
        DataSection.BASELINE -> "1.3　新批次盲測"
    }
    key(section, results) {
        QuestLayout(split, heading, exit, "AI", scene = {
            QuestVista(Vista.LENS, results && verdict.cleared(), Modifier.fillMaxWidth().height(92.dp),
                pulse = if (results) 1 else 0)
            when {
                samples -> {
                    DataScore("同一個辨識模型，換批花就失準", original.trainCorrect(), original.trainTotal(),
                        original.heldOutCorrect(), original.heldOutTotal(), Coral)
                    Text("舊模型只看流水號和人工複核碼。找出一個讓它在新批失準的原因。", fontWeight = FontWeight.Bold)
                    Lesson("出貨順序", "量花朵 → 模型貼標 → 人工確認 → 寫入複核碼")
                }
                workshop -> {
                    Text("出貨前只剩兩個插槽。選一或兩個當場量得到、互不重複的特徵。", fontWeight = FontWeight.Bold)
                    Lesson("新批已打亂順序", "流水號不再按物種分組。複核碼還沒填。花瓣寬 1.4 cm 和 14 mm 是同一次量測。")
                    DataParty(selected) { choice ->
                        book.put("baseline.features", (selected - choice).joinToString(",") { it.name })
                        problem = ""
                    }
                }
                results -> {
                    Text(if (verdict.cleared()) "第一章完成・取得特徵護欄" else "這次還沒解決問題",
                        color = if (verdict.cleared()) Mint else Coral, style = MaterialTheme.typography.titleLarge)
                    val current = verdict.evaluation()
                    DataScoreLine("新批・舊模型", original.heldOutCorrect(), original.heldOutTotal(), Amber)
                    DataScoreLine("新批・你的配置", current.heldOutCorrect(), current.heldOutTotal(), Mint)
                    Lesson(saved.features.joinToString("、") { it.label }, verdict.explanation())
                }
                else -> {
                    Text("新批 ${original.heldOutTotal()} 朵要答對至少 ${DataCase.REQUIRED_HELD_OUT_CORRECT} 朵，還要說明舊模型失準的原因。", fontWeight = FontWeight.Bold)
                    DataScore("舊模型・只看流水號與複核碼", original.trainCorrect(), original.trainTotal(),
                        original.heldOutCorrect(), original.heldOutTotal(), Amber)
                    Lesson("準備送進模型的欄位", selected.joinToString("、") { it.label }.ifEmpty { "請先回 1.2 選擇量測。" })
                }
            }
        }, play = {
            when {
                samples -> {
                    Text("點一份紀錄，看看它能解釋什麼", color = Mint, fontWeight = FontWeight.Bold)
                    listOf("baseline.camera" to "比對預覽畫面", DataCase.SCHEMA_CLUE to "查複核碼的寫入時間",
                        DataCase.SPLIT_CLUE to "查兩批的排列順序").forEach { (id, title) ->
                        CaseChoice(title, citation == id) {
                            book.put("baseline.citation", id)
                            feedback(DataCase.supportsDiagnosis(id))
                        }
                    }
                    when (citation) {
                        DataCase.SCHEMA_CLUE -> Lesson("抓到資料洩漏", "舊資料有人工答案，新資料貼標時還沒有。這一欄讓模型偷看了未來，必須移出輸入。")
                        DataCase.SPLIT_CLUE -> Lesson("抓到排序捷徑", "舊批按物種分組，新批已混排。模型背了編號順序。流水號只能拿來查紀錄。")
                        "baseline.camera" -> Lesson("換色盤也沒用", "模型從沒讀取像素。改查模型真正讀取的兩個欄位。")
                        else -> Text("只要找到一個原因就能繼續。", color = Muted)
                    }
                    SampleDrawer(book)
                }
                workshop -> {
                    Text("點一下裝上，再點一次卸下", color = Mint, fontWeight = FontWeight.Bold)
                    Feature.entries.forEach { feature ->
                        CaseChoice(feature.label, feature in selected) {
                            val choices = if (feature in selected) selected - feature else selected + feature
                            if (choices.size > DataCase.MAX_FEATURES && choices.size > selected.size) {
                                problem = "兩個插槽都滿了。先點已選的欄位卸下，再換一個。"
                                feedback(false)
                            } else {
                                book.put("baseline.features", choices.joinToString(",") { it.name })
                                problem = ""
                                feedback(false)
                            }
                        }
                    }
                    TextButton({ book.put("baseline.features", ""); problem = "" }) { Text("清空裝配") }
                }
                results -> {
                    Lesson(if (verdict.cleared()) "下一個驗證" else "可以怎麼修", verdict.followUp())
                    if (verdict.cleared()) {
                        Text("換資料來源前，先確認每個欄位在做決策時已經存在。反覆重試後，還要用全新資料再驗一次。")
                    }
                    val mistakes = verdict.evaluation().mistakes()
                    if (mistakes.isNotEmpty()) {
                        var reveal by rememberSaveable { mutableStateOf(false) }
                        TextButton({ reveal = !reveal }) { Text(if (reveal) "收起錯例" else "檢查 ${mistakes.size} 筆錯例") }
                        if (reveal) for (miss in mistakes) {
                            val row = miss.row()
                            CaseBlock(row.id() + "・" + saved.features.joinToString("、") { it.label + " " + (row.value(it) ?: "未填") },
                                "模型猜 ${miss.predicted().label}，實際為 ${row.label().label}")
                        }
                    }
                    TextButton({ book.put("baseline.attempt",""); go(DataSection.REDUCTION) }) { Text("改用其他量測") }
                    CaseNote(DATA_CASE, book, "下次上線前，你會先查哪個欄位？")
                    SampleDrawer(book)
                }
                else -> {
                    Text("為什麼舊模型失準？", fontWeight = FontWeight.Bold)
                    Hypothesis.entries.forEach { choice ->
                        CaseChoice(choice.label, hypothesis == choice) { book.put("baseline.hypothesis", choice.name); feedback(false) }
                    }
                    Text("舊批按物種排序，新批混排。複核碼在人工確認後才有。", color = Muted)
                }
            }
        }, footer = {
            if (problem.isNotBlank()) Text(problem, color = Coral, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                when {
                    workshop -> TextButton({ go(DataSection.SAMPLES) }) { Text("回 1.1") }
                    !samples && !results -> TextButton({ go(DataSection.REDUCTION) }) { Text("改欄位") }
                }
                val ready = when {
                    samples -> inspected
                    workshop -> selected.isNotEmpty()
                    results || !inspected || selected.isEmpty() -> true
                    else -> hypothesis != null
                }
                Button({
                    when {
                        samples -> {
                            book.putAll("baseline.samplesDone" to "yes", "baseline.ranBaseline" to "yes")
                            go(DataSection.REDUCTION)
                        }
                        workshop -> {
                            problem = DataCase.deploymentProblem(selected)
                            feedback(problem.isEmpty())
                            if (problem.isEmpty()) {
                                book.putAll("baseline.reductionDone" to "yes", "baseline.attempt" to "")
                                go(DataSection.BASELINE)
                            }
                        }
                        results -> when {
                            verdict.cleared() -> advance()
                            else -> {
                                book.put("baseline.attempt", "")
                                if (!DataCase.supportsDiagnosis(saved.citation)) go(DataSection.SAMPLES)
                                else if (saved.hypothesis == Hypothesis.PROXY_AND_LEAK) go(DataSection.REDUCTION)
                                else book.put("baseline.hypothesis", "")
                            }
                        }
                        !inspected -> go(DataSection.SAMPLES)
                        selected.isEmpty() -> go(DataSection.REDUCTION)
                        hypothesis != null -> {
                            val attempt = DataAttempt(citation, selected, hypothesis)
                            val report = DataCase.assess(selected, citation, hypothesis)
                            if (report.cleared()) book.putAll("baseline.attempt" to attempt.encode(), "baseline.cleared" to "yes",
                                "baseline.reward" to report.reward())
                            else book.put("baseline.attempt", attempt.encode())
                            feedback(report.cleared())
                        }
                    }
                }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = ready) {
                    Text(when {
                        samples && inspected -> "帶著線索去 1.2・選擇欄位"
                        samples -> if (citation.isBlank()) "先點一份紀錄" else "換一份與模型有關的紀錄"
                        workshop -> if (ready) "檢查 ${selected.size} 欄，通過後去 1.3" else "選一或兩個欄位"
                        results -> if (verdict.cleared()) "下一站・2.1 消失的刮痕" else "依提示修正"
                        !inspected -> "回 1.1 補查失準原因"
                        selected.isEmpty() -> "回 1.2 挑量測"
                        !ready -> "先選一個原因"
                        else -> "執行新批盲測"
                    })
                }
            }
        })
    }
}

@Composable
private fun SampleDrawer(book: CaseBook) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton({ open = !open }) { Text(if (open) "收起資料" else "選讀・樣本與模型細節") }
    if (!open) return
    val rows = DataCase.trainRows()
    val index = book["baseline.sample"].toIntOrNull()?.takeIf { it in rows.indices } ?: 0
    val row = rows[index]
    Lesson("訓練樣本 ${index + 1} / ${rows.size}・${row.id()}",
        "萼長 ${row.sepalLength()}、萼寬 ${row.sepalWidth()}、瓣長 ${row.petalLength()}、瓣寬 ${row.petalWidth()} cm。${row.label().label}，複核碼 ${row.reviewCode()}。")
    Row {
        TextButton({ book.put("baseline.sample", (index - 1).toString()) }, enabled = index > 0) { Text("上一筆") }
        TextButton({ book.put("baseline.sample", (index + 1).toString()) }, enabled = index < rows.lastIndex) { Text("下一筆") }
    }
    CaseBlock("分批", DataCase.SPLIT_DESCRIPTION)
    CaseBlock("判斷方式", DataCase.MODEL_NOTES)
    SelectionContainer { Text(DataCase.SOURCE_CREDIT + "\n" + DataCase.RAW_DATA_URL, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun DataParty(selected: Set<Feature>, release: ((Feature) -> Unit)? = null) {
    val equipped = selected.toList()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("出戰隊伍", color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(DataCase.MAX_FEATURES) { slot ->
                val feature = equipped.getOrNull(slot)
                val slotModifier = Modifier.weight(1f)
                val interactive = if (feature != null && release != null) {
                    slotModifier.clickable(role = Role.Button, onClickLabel = "卸下 ${feature.label}") { release(feature) }
                } else slotModifier
                Surface(interactive, shape = CutCornerShape(topEnd = 11.dp),
                    color = if (feature == null) Panel else sampleGround,
                    border = BorderStroke(1.dp, if (feature == null) Line else sampleTrail)) {
                    Row(Modifier.padding(7.dp).heightIn(min = 45.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelBadge(if (feature == null) "quest" else "module", Modifier.size(30.dp))
                        Column {
                            Text("特徵槽 ${slot + 1}", color = Paper, style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold)
                            Text(feature?.label ?: "未裝配", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        if (equipped.size > DataCase.MAX_FEATURES) {
            Text("另有 ${equipped.size - DataCase.MAX_FEATURES} 欄超出隊伍席位", color = Coral,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}
