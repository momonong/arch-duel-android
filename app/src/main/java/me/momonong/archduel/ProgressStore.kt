package me.momonong.archduel

import android.content.Context
import androidx.core.content.edit
import me.momonong.archduel.engine.Duel
import me.momonong.archduel.engine.Expedition

/** Store stable decisions and replay their original rules. The last report and its exact statistics are reproducible. */
internal object ProgressCodec {
    fun encode(s: PlaySession): String {
        val turns = s.duel.history.joinToString(";") { "${it.action().name},${it.allocation().name}" }
        return listOf(if (s.duel.legacy) "1" else "2", turns, s.action?.name ?: "-", s.allocation?.name ?: "-",
            if (s.reviewing) "review" else "pick").joinToString("|")
    }

    fun decode(raw: String): PlaySession? {
        if (raw.length > 512) return null
        val parts = raw.split('|')
        if (parts.size != 5 || parts[0] !in listOf("1", "2")) return null
        val turns = if (parts[1].isEmpty()) emptyList() else parts[1].split(';')
        val opening = Duel.start(parts[0] == "1")
        if (turns.size > opening.roundCount()) return null
        return try {
            var duel = opening
            for (turn in turns) {
                val pair = turn.split(',')
                if (pair.size != 2 || duel.outcome != Duel.Outcome.ACTIVE) return null
                duel = duel.settle(Duel.Action.valueOf(pair[0]), Duel.Allocation.valueOf(pair[1]))
            }
            val action = parts[2].takeUnless { it == "-" }?.let(Duel.Action::valueOf)
            val allocation = parts[3].takeUnless { it == "-" }?.let(Duel.Allocation::valueOf)
            when (parts[4]) {
                "pick" -> if (duel.outcome == Duel.Outcome.ACTIVE && (action == null || action in duel.actions(duel.stage())))
                    PlaySession(duel, action, allocation) else null
                "review" -> if (turns.isNotEmpty() && action == null && allocation == null)
                    PlaySession(duel, reviewing = true) else null
                else -> null
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

internal class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("archduel", Context.MODE_PRIVATE)
    fun hasDuelSave() = prefs.contains("progress")
    fun hasSavedProgress() = hasDuelSave() || prefs.contains("route_v1") || prefs.contains("in_expedition")
    fun load(): PlaySession? = prefs.getString("progress", null)?.let(ProgressCodec::decode)
        ?: if (prefs.contains("progress")) null else PlaySession()

    fun loadRoute(): Expedition? {
        val trail = prefs.getString("route_v1", "") ?: return null
        return try {
            Expedition.restore(trail)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    fun saveRoute(route: Expedition) = prefs.edit { putString("route_v1", route.trail) }
    fun inExpedition() = prefs.getBoolean("in_expedition", false)
    fun selectExpedition(selected: Boolean) = prefs.edit { putBoolean("in_expedition", selected) }

    fun save(session: PlaySession) {
        prefs.edit { putString("progress", ProgressCodec.encode(session)) }
    }
}
