package me.momonong.archduel

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.momonong.archduel.engine.TutorialPractice

internal enum class TutorialStatus { NEW, ACTIVE, SKIPPED, FINISHED }

internal data class TutorialProgress(
    val status: TutorialStatus = TutorialStatus.NEW,
    val step: Int = 1,
    val region: WorldRegion = WorldRegion.CAMP,
    val visited: Set<WorldRegion> = setOf(WorldRegion.CAMP),
    val settingsSeen: Boolean = false,
    val answers: Map<String, String> = emptyMap(),
) {
    val ready: Boolean get() = when (step) {
        1 -> settingsSeen && visited.containsAll(WorldRegion.entries)
        in 2..4 -> TutorialPractice.ready(step, answers)
        else -> true
    }

    fun next() = if (status == TutorialStatus.ACTIVE && ready && step < 5) copy(step = step + 1) else this
    fun previous() = if (status == TutorialStatus.ACTIVE && step > 1) copy(step = step - 1) else this
    fun visit(choice: WorldRegion) = copy(region = choice, visited = visited + choice)
}

internal class TutorialBook(context: Context) {
    private val prefs = context.getSharedPreferences("tutorial_v1", Context.MODE_PRIVATE)
    private var state by mutableStateOf(TutorialProgress(
        status = TutorialStatus.entries.firstOrNull { it.name == prefs.getString("status", null) } ?: TutorialStatus.NEW,
        step = prefs.getInt("step", 1).coerceIn(1, 5),
        region = WorldRegion.entries.firstOrNull { it.name == prefs.getString("region", null) } ?: WorldRegion.CAMP,
        visited = WorldRegion.entries.filter { it.name in prefs.getStringSet("visited", setOf("CAMP")).orEmpty() }.toSet(),
        settingsSeen = prefs.getBoolean("settingsSeen", false),
        answers = prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith("answer.") && value is String) key.removePrefix("answer.") to value else null
        }.toMap(),
    ))
    val active get() = state.status == TutorialStatus.ACTIVE
    val seenBefore get() = state.status != TutorialStatus.NEW
    val step get() = state.step
    val progress get() = state

    private fun save(next: TutorialProgress) {
        if (state == next) return
        prefs.edit {
            putString("status", next.status.name)
            putInt("step", next.step)
            putString("region", next.region.name)
            putStringSet("visited", next.visited.map { it.name }.toSet())
            putBoolean("settingsSeen", next.settingsSeen)
            for (key in state.answers.keys - next.answers.keys) remove("answer.$key")
            next.answers.forEach { (key, value) ->
                if (state.answers[key] != value) putString("answer.$key", value)
            }
        }
        state = next
    }

    fun start() = save(TutorialProgress(status = TutorialStatus.ACTIVE))
    fun skip() = save(state.copy(status = TutorialStatus.SKIPPED))
    fun finish() { if (active && step == 5) save(state.copy(status = TutorialStatus.FINISHED)) }
    fun next() = save(state.next())
    fun previous() = save(state.previous())
    fun markSettingsSeen() { if (active && step == 1) save(state.copy(settingsSeen = true)) }
    fun visit(region: WorldRegion) = save(state.visit(region))
    fun readFrame(frame: Int) {
        if (active && frame in TutorialPractice.briefing(step).indices) {
            save(state.copy(answers = state.answers + ("frame.$step" to frame.toString())))
        }
    }
    fun act(key: String, value: String) {
        if (active && step in 2..4) save(state.copy(answers = TutorialPractice.apply(step, state.answers, key, value)))
    }
}
