package me.momonong.archduel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.Chapter
import me.momonong.archduel.engine.ChapterProgress
import me.momonong.archduel.engine.ChapterProgress.Mode

internal const val STUDY_ROUTE = "study.route"
internal const val LEGACY = "game"
private val Chapter.bookmark get() = "study.1.$name"
internal val Chapter.label get() = when (this) {
    Chapter.A1 -> "AI 模型與系統"
    Chapter.I1 -> "投資與策略"
    Chapter.D1 -> "外商技術面試"
}
private val Chapter.title get() = when (this) {
    Chapter.A1 -> "文件怎麼變成答案？"
    Chapter.I1 -> "賣 55、買 54，賺更多？"
    Chapter.D1 -> "兩個 3，可以湊出 6 嗎？"
}
private val Chapter.objective get() = when (this) {
    Chapter.A1 -> "從查詢追到回答。轉動位置、遮住附錄，找出模型哪一步漏讀了例外。"
    Chapter.I1 -> "逐筆比對兩本模擬帳，先定買回規則，再看三天報價與扣費後的結果。"
    Chapter.D1 -> "點兩格、走過每種配對。換成一筆筆進來的資料，推導要記住什麼。"
}
internal val Chapter.takeaway get() = when (this) {
    Chapter.A1 -> "查到文件卻答錯，你會比對哪兩份紀錄？怎樣區分漏選、截斷與誤用？"
    Chapter.I1 -> "少付的價差足以補回配息和費用嗎？若永遠等不到低價，你打算怎麼做？"
    Chapter.D1 -> "用自己的話解釋為何要先查再寫。換成串流找重複值，請舉兩個邊界測試。"
}

@Composable
internal fun StudyDesk(split: PaneSplit?, book: CaseBook) {
    val route = book[STUDY_ROUTE]
    val active = Chapter.values().find { it.name == route }
    val close = { book.put(STUDY_ROUTE, "") }
    fun open(run: ChapterProgress) {
        book.putAll(STUDY_ROUTE to run.chapter.name, run.chapter.bookmark to run.save())
    }
    if (active != null) {
        val run = ChapterProgress.read(active, book[active.bookmark])
        if (run != null) {
            LessonScreen(split, run, ::open, close)
        } else {
            Column(Modifier.padding(18.dp)) {
                Text("這一章的進度無法讀取。其他章節仍會保留。")
                Button({ open(ChapterProgress.start(active)) }) { Text("重新開始這一章") }
                TextButton(close) { Text("回到課程") }
            }
        }
        return
    }
    val directory = @Composable { modifier: Modifier ->
        Column(modifier.verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("今天想弄懂什麼？", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            if (split == null) Text("選一章開始。跟著圖試一次，再獨立解新題。", color = Muted)
            for (chapter in Chapter.values()) {
                val saved = book[chapter.bookmark]
                val run = ChapterProgress.read(chapter, saved)
                Surface(color = Panel, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Line)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChapterArt(chapter)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text("${chapter.name}    ${chapter.label}", color = Mint, style = MaterialTheme.typography.labelLarge)
                                Text(chapter.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (split == null) Text(chapter.objective, style = MaterialTheme.typography.bodyMedium, color = Muted)
                        if (run != null && saved.isNotEmpty()) {
                            Text(buildString {
                                if (run.retained) append("隔日複查通過　") else if (run.passedAt > 0) append("已通過　")
                                if (run.mode == Mode.STUDY) append("圖解 ${run.lesson + 1} / ${chapter.lessons}　")
                                append("獨立答對 ${run.earned()} / ${chapter.questions}")
                            }, style = MaterialTheme.typography.labelLarge, color = Amber)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button({ book.put(STUDY_ROUTE, chapter.name) }, Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(when {
                                    run == null -> "查看進度"
                                    saved.isEmpty() -> "開始圖解"
                                    run.mode == Mode.COMPLETE -> "查看成果"
                                    run.selection >= 0 -> "繼續看解析"
                                    else -> "繼續學習"
                                })
                            }
                            if (run != null && run.canSwitch()) TextButton({
                                open(if (run.mode == Mode.STUDY) run.challenge(System.currentTimeMillis()) else run.study())
                            }, Modifier.weight(1f)) {
                                Text(when (run.mode) {
                                    Mode.EXAM, Mode.COMPLETE -> "回看圖解"
                                    else -> if (run.credited > 0) "繼續驗收" else "直接驗收"
                                })
                            }
                        }
                    }
                }
            }
            TextButton({ book.put(STUDY_ROUTE, LEGACY) }, Modifier.fillMaxWidth()) { Text("回到原版遊戲與存檔") }
        }
    }
    if (split == null) directory(Modifier.fillMaxSize()) else Row(Modifier.fillMaxSize()) {
        directory(Modifier.width(split.left.dp))
        Spacer(Modifier.width(split.gap.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("第一章  /  操作指南", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("每章都能單獨開始。左邊選主題，進入後對照右邊的問題操作圖解。")
            for (chapter in Chapter.values()) {
                Text("${chapter.name}    ${chapter.label}", color = Mint, fontWeight = FontWeight.Bold)
                Text(chapter.objective)
                Text("${chapter.lessons} 個示範與練習   ·   ${chapter.questions} 題驗收", color = Amber)
                HorizontalDivider(color = Line)
            }
            Text("看提示後答對只記練習。換題再獨立答對，就能接著往下。離開時自動記住這一題。", color = Muted)
        }
    }
}

// Small pixel diagrams share the palette and geometry of the original campaign.
@Composable
private fun ChapterArt(chapter: Chapter) {
    Canvas(Modifier.size(56.dp).background(Paper, MaterialTheme.shapes.medium)) {
        val grid = size.width / 16
        val gold = Color(0xFFFAC572)
        val jade = Color(0xFF8EE0BE)
        fun block(x: Int, y: Int, w: Int, h: Int, tint: Color) =
            drawRect(tint, Offset(x*grid, y*grid), Size(w*grid, h*grid))
        when (chapter) {
            Chapter.A1 -> {
                for (i in 0..2) for (j in 0..2) {
                    block(3+j*4, 3+i*4, 3, 3, if (j > i) Muted else if (i == j) gold else jade)
                }
            }
            Chapter.I1 -> {
                for (i in 0..2) for (j in 0..i+1) block(2+4*i, 12-j*3, 3, 2, if (i == 2) gold else jade)
            }
            Chapter.D1 -> {
                block(3, 4, 10, 1, gold)
                block(3, 4, 1, 3, gold)
                block(12, 4, 1, 3, gold)
                for (i in 0..3) block(2+3*i, 8, 2, 4, if (i == 0 || i == 3) jade else PanelRaised)
            }
        }
    }
}
