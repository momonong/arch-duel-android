package me.momonong.archduel

import androidx.core.content.edit
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import me.momonong.archduel.engine.CaseLibrary

/** Separate namespace keeps chapter drafts, citations and notes independent of v0.1/v0.2 saves. */
internal class CaseBook(context: Context) {
    private val prefs = context.getSharedPreferences("casebook_v1", Context.MODE_PRIVATE)
    private val entries = mutableStateMapOf<String,String>().apply {
        for ((k,v) in prefs.all) if (v is String) put(k,v)
    }
    operator fun get(key: String) = entries[key].orEmpty()
    fun hasSavedEntries() = prefs.all.isNotEmpty()
    fun put(key: String, value: String) {
        if (entries[key] == value) return
        putAll(key to value)
    }
    fun putAll(vararg values: Pair<String,String>) {
        prefs.edit {
            for ((key, value) in values) {
                putString(key, value)
                entries[key] = value
            }
        }
    }
}

@Composable
internal fun CaseBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Amber, style = MaterialTheme.typography.titleSmall)
        Text(body, color = Paper, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun CaseChoice(label: String, selected: Boolean, click: () -> Unit) {
    val edge = if (selected) Mint else Line
    Surface(onClick = click, modifier = Modifier.fillMaxWidth().semantics { this.selected = selected }, shape = CutCornerShape(topEnd = 9.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, edge),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Panel) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (selected) "◆" else "◇", Modifier.clearAndSetSemantics { }, color = edge, style = MaterialTheme.typography.titleMedium)
            Text(label, color = Paper, style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
    }
}

@Composable
private fun ChapterPane(modifier: Modifier, scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.verticalScroll(scroll).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
internal fun CaseLayout(split: PaneSplit?, caseId: String, title: String, exit: () -> Unit,
    evidence: @Composable ColumnScope.() -> Unit, decisions: @Composable ColumnScope.() -> Unit) {
    key(caseId) {
        var commanding by rememberSaveable { mutableStateOf(false) }
        val scoutScroll = rememberScrollState()
        val commandScroll = rememberScrollState()
        val market = caseId == "market" || caseId == "friction"
        val accent = if (market) Amber else Mint
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(PanelRaised).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = exit) { Text(if (market) "‹ 副本" else "‹ 主線", color = accent) }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, color = Paper)
            }
            HorizontalDivider(color = Line)
            if (split == null) {
                // Each tab keeps its position while the player cross-checks a trace or folds the device.
                ChapterPane(Modifier.weight(1f).fillMaxWidth(), if (commanding) commandScroll else scoutScroll) {
                    if (commanding) decisions() else evidence()
                }
                HorizontalDivider(color = Line)
                Row(Modifier.fillMaxWidth().selectableGroup().background(Panel)) {
                    val labels = if (market) listOf("盤面偵察", "交易指令") else listOf("戰場偵察", "戰術指令")
                    labels.forEachIndexed { i, label ->
                        val selected = commanding == (i == 1)
                        Column(Modifier.weight(1f).selectable(selected, role = Role.Tab) { commanding = i == 1 },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.width(44.dp).height(3.dp).background(if (selected) accent else Panel))
                            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text(label, color = if (selected) accent else Muted,
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else Row(Modifier.fillMaxSize()) {
                ChapterPane(Modifier.width(split.left.dp).fillMaxHeight(), scoutScroll, evidence)
                Spacer(Modifier.width(split.gap.dp).fillMaxHeight().background(Ink))
                ChapterPane(Modifier.weight(1f).fillMaxHeight(), commandScroll, decisions)
            }
        }
    }
}

private val sourceChapters by lazy {
    val present = CaseLibrary.corpus().map { it.caseId() }.toSet()
    CaseLibrary.chapters().filter { chapter -> chapter.lessons().any { it.id() in present } }.map { chapter ->
        val name = if (chapter.track() == CaseLibrary.Track.SYSTEMS) "Ch.${chapter.id().removePrefix("ch")} ${chapter.title()}"
        else chapter.title()
        chapter.id() to name
    }
}

@Composable
private fun SourceFilter(label: String, options: List<Pair<String, String>>, value: String, change: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.first == value }?.second ?: "全部"
    Box {
        TextButton(onClick = { expanded = true }) {
            Text("$label · $selected ▾", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded, { expanded = false }) {
            for ((id, name) in options) {
                DropdownMenuItem(text = { Text(name) }, onClick = { change(id); expanded = false })
            }
        }
    }
}

@Composable
internal fun CaseLibraryAccess(book: CaseBook) {
    var opened by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { opened = true }) { Text("搜尋線索庫") }
    if (opened) CaseSourceDialog(null, null, book) { opened = false }
}

@Composable
internal fun CaseSources(caseId: String, book: CaseBook) {
    var opened by rememberSaveable(caseId) { mutableStateOf(false) }
    val citationId = book["$caseId.citation"]
    val citation = remember(caseId, citationId) {
        CaseLibrary.corpus().find { it.caseId() == caseId && it.id() == citationId }
    }
    OutlinedButton(onClick = { opened = true }, modifier = Modifier.fillMaxWidth()) {
        Text(if (citation == null) "查閱與引用線索" else "檢視引用 · ${citation.source()} ${citation.paragraph()}")
    }
    if (opened) CaseSourceDialog(caseId, citation, book) { opened = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaseSourceDialog(caseId: String?, citation: CaseLibrary.Clue?, book: CaseBook, close: () -> Unit) {
    var scope by rememberSaveable(caseId) { mutableStateOf(caseId.orEmpty()) }
    var topic by rememberSaveable(caseId) { mutableStateOf("") }
    var tag by rememberSaveable(caseId) { mutableStateOf("") }
    val queryKey = if (caseId == null) "library.search" else "$caseId.search"
    val query = book[queryKey]
    val scopeOptions = remember(caseId) {
        listOf("" to "全部章節") + listOfNotNull(caseId?.let { it to "本案" }) + sourceChapters
    }
    val corpus = remember(scope) { CaseLibrary.search(CaseLibrary.corpus(), scope, "", "", "") }
    val topics = remember(corpus) { listOf("" to "全部") + corpus.map { it.phenomenon() }.distinct().map { it to it } }
    val tags = remember(corpus) { listOf("" to "全部") + corpus.flatMap { it.tags() }.distinct().map { it to it } }
    val matches = remember(corpus, query, topic, tag) { CaseLibrary.search(corpus, "", query, topic, tag) }
    Dialog(onDismissRequest = close) {
        Surface(shape = MaterialTheme.shapes.large, color = Panel, modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("線索庫", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Paper)
                    TextButton(onClick = close) { Text("關閉") }
                }
                OutlinedTextField(query, { book.put(queryKey,it.take(120)) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("關鍵字、來源或原文") })
                FlowRow {
                    SourceFilter("章節", scopeOptions, scope) {
                        if (scope != it) { scope = it; topic = ""; tag = "" }
                    }
                    SourceFilter("主題", topics, topic) { topic = it }
                    SourceFilter("標籤", tags, tag) { tag = it }
                }
                Text("${matches.size} 段來源", color = Muted, style = MaterialTheme.typography.labelMedium)
                if (matches.isEmpty()) Text("找不到符合的段落，可換個詞或清除篩選。", color = Paper)
                LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(matches, key = { it.id() }) { clue ->
                        Surface(color = PanelRaised, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("${clue.source()} · ${clue.paragraph()}", color = Mint, style = MaterialTheme.typography.titleSmall)
                                Text(clue.excerpt(), color = Paper, style = MaterialTheme.typography.bodyMedium)
                                Text(clue.phenomenon() + "  /  " + clue.tags().joinToString("、"), color = Muted,
                                    style = MaterialTheme.typography.labelSmall)
                                if (caseId != null && clue.caseId() == caseId) {
                                    TextButton(onClick = { book.put("$caseId.citation", clue.id()); close() }) {
                                        Text(if (citation?.id() == clue.id()) "已引用此段" else "引用此段")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CaseNote(caseId: String, book: CaseBook, prompt: String) {
    Text(prompt, color = Amber, style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(book["$caseId.note"], { book.put("$caseId.note",it.take(2000)) }, Modifier.fillMaxWidth(),
        minLines = 2, maxLines = 6, label = { Text("我的改進筆記（自動儲存）") })
}
