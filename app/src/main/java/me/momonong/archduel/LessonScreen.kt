package me.momonong.archduel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.momonong.archduel.engine.Chapter
import me.momonong.archduel.engine.ChapterProgress
import me.momonong.archduel.engine.ChapterProgress.Mode
import me.momonong.archduel.engine.ModelLesson
import me.momonong.archduel.engine.PairLesson

@Composable
internal fun LessonScreen(split: PaneSplit?, run: ChapterProgress, change: (ChapterProgress) -> Unit, close: () -> Unit) {
    if (run.mode == Mode.COMPLETE) {
        Results(split, run, change, close)
        return
    }
    key(run.chapter, run.mode, run.lesson, run.credited, run.variant) {
        val step = run.step
        val exam = run.mode == Mode.EXAM
        val revealed = run.selection >= 0
        val scroll = rememberScrollState()
        val side = rememberScrollState()
        val scope = rememberCoroutineScope()
        var target by remember { mutableIntStateOf(0) }
        val required = when {
            run.chapter == Chapter.A1 && step.scene == ModelLesson.TRACE -> "先點圖上的「③ 輸入」，比對檢索結果。"
            run.needsPlan() -> "選好三個條件，按「鎖定計畫」。"
            run.chapter == Chapter.D1 && step.scene == PairLesson.PICK -> "先在圖上點兩個不同的位置試配。"
            else -> null
        }
        var tried by remember { mutableStateOf(false) }
        val ready = required == null || tried
        // Keep the same lab instance when a fold moves it into the other column.
        val diagram = remember {
            movableContentOf { current: ChapterProgress ->
                val step = current.step
                val revealed = current.selection >= 0
                Text("${current.chapter.name}   ${current.chapter.label}", color = Mint, fontWeight = FontWeight.Bold)
                Text(step.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(step.body, color = Paper, style = MaterialTheme.typography.bodyLarge)
                Surface(color = Panel, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Line)) {
                    Box(Modifier.fillMaxWidth().padding(6.dp)) {
                        when (current.chapter) {
                            Chapter.A1 -> ModelLab(step, revealed) { tried = it }
                            Chapter.I1 -> ReturnLab(step, revealed, current.plan) { days, price, amount ->
                                change(current.lockPlan(days, price, amount))
                            }
                            Chapter.D1 -> PairLab(step, revealed) { tried = it }
                        }
                    }
                }
            }
        }
        val panel = @Composable {
            Question(run, if (ready) null else required, change, Modifier.onGloballyPositioned {
                target = it.positionInParent().y.toInt()
            })
        }
        LaunchedEffect(revealed, run.hinted, split) {
            if (revealed || run.hinted) {
                withFrameNanos { }
                if (split == null) scroll.animateScrollTo(target) else side.scrollTo(0)
            }
        }
        val count = if (exam) run.chapter.questions else run.chapter.lessons
        val at = if (exam) run.credited else run.lesson
        val status = if (exam) "章末驗收" else "互動圖解"
        val title = @Composable {
            Column(Modifier.fillMaxWidth().background(Panel)) {
                Text("$status    ${at + 1} / $count", Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.titleSmall, color = Mint)
                LinearProgressIndicator(progress = { (at + if (revealed && !run.retry()) 1f else 0f) / count },
                    modifier = Modifier.fillMaxWidth(), color = Mint, trackColor = PanelRaised)
            }
        }
        val spacing = Arrangement.spacedBy(10.dp)
        Column(Modifier.fillMaxSize()) {
            if (split != null) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(split.left.dp)) {
                        title()
                        Column(Modifier.verticalScroll(scroll).padding(14.dp), verticalArrangement = spacing) { diagram(run) }
                    }
                    Spacer(Modifier.width(split.gap.dp))
                    Column(Modifier.weight(1f).verticalScroll(side).padding(12.dp)) { panel() }
                }
            } else {
                title()
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(12.dp), verticalArrangement = spacing) {
                    diagram(run)
                    panel()
                }
                if (scroll.maxValue > 0) {
                    val atQuestion = scroll.value > 0 && (scroll.value + 12 >= target || scroll.value == scroll.maxValue)
                    TextButton({
                        scope.launch { scroll.animateScrollTo(if (atQuestion || !ready && !revealed) 0 else target) }
                    }, Modifier.fillMaxWidth().background(Panel)) {
                        Text(when {
                            !ready && !revealed -> required.orEmpty()
                            atQuestion -> "↑  回看圖解"
                            revealed -> "↓  看解析與下一步"
                            else -> "↓  前往作答"
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(run: ChapterProgress, required: String?, change: (ChapterProgress) -> Unit, modifier: Modifier) {
    val step = run.step
    val haptic = LocalHapticFeedback.current
    val exam = run.mode == Mode.EXAM
    val revealed = run.selection >= 0
    Column(modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (exam && run.credited == 0 && !revealed) Text("獨立答對才計分。看過提示會換題再試。", color = Amber)
        Text(step.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (!revealed) {
            if (required != null) Text(required, color = Coral)
            if (run.needsPlan()) return@Column
            if (run.hinted) Text("提示　${step.hint}", color = Amber)
            step.choices.forEachIndexed { i, choice ->
                OutlinedButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    change(run.answer(i))
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = required == null,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                    Text("${'A' + i}    $choice", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (!run.hinted) TextButton({ change(run.hint()) }, Modifier.fillMaxWidth()) {
                Text(if (exam) "需要提示（這題改為練習）" else "給我提示")
            }
        } else {
            val success = run.correct()
            Text(when {
                !success -> "再試一次"
                run.hinted -> "提示後答對 · 已記為練習"
                exam -> "獨立答對"
                else -> "判斷正確"
            }, color = if (success) Mint else Coral, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (!success) Text("你的選擇　${step.choices[run.selection]}", color = Coral)
            Text("答案　${step.choices[step.correct]}", color = Mint, fontWeight = FontWeight.Bold)
            Text(step.explanation)
            if (exam && run.retry()) Text("這一步還沒計分。試著用新的資料自己判斷。", color = Amber)
            Button({ change(run.next(System.currentTimeMillis())) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Text(when {
                    run.retry() -> if (exam) "換題再試" else "再試這一步"
                    exam && run.credited + 1 == run.chapter.questions -> "查看本章成果"
                    exam -> "下一題"
                    run.lesson + 1 == run.chapter.lessons -> "進入章末驗收"
                    else -> "下一步"
                })
            }
        }
    }
}

@Composable
private fun Results(split: PaneSplit?, run: ChapterProgress, change: (ChapterProgress) -> Unit, close: () -> Unit) {
    val result = @Composable {
        Text("${run.chapter.name}    ${run.chapter.label}", color = Mint)
        Text("第一章驗收通過", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("獨立答對    ${run.credited} / ${run.chapter.questions}", color = Mint, style = MaterialTheme.typography.titleLarge)
        Text(if (run.studied) "已走完互動圖解" else "直接挑戰通過，可以回看圖解")
        if (run.practiced) Text("曾靠提示完成的練習另記，未計入獨立題數。")
        Text(if (run.retained) "相隔至少一天，再次通過驗收。" else "滿 24 小時後開始複查，整章一次答對就會另記。", color = Muted)
    }
    val review = @Composable {
        Text("關掉圖，試著講給別人聽", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(run.chapter.takeaway)
        Text("這段口述留給自己檢查，不會自動評分。", color = Muted)
        Button(close, Modifier.fillMaxWidth()) { Text("回到課程") }
        OutlinedButton({ change(run.challenge(System.currentTimeMillis())) }, Modifier.fillMaxWidth()) { Text("換題複查") }
        TextButton({ change(run.study()) }, Modifier.fillMaxWidth()) { Text("重看圖解") }
    }
    val gap = Arrangement.spacedBy(14.dp)
    if (split == null) Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = gap) {
        result()
        HorizontalDivider(color = Line)
        review()
    } else Row {
        Column(Modifier.width(split.left.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = gap) { result() }
        Spacer(Modifier.width(split.gap.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = gap) { review() }
    }
}
