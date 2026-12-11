package me.momonong.archduel

import me.momonong.archduel.engine.Duel

internal data class PlaySession(
    val duel: Duel = Duel.start(),
    val action: Duel.Action? = null,
    val allocation: Duel.Allocation? = null,
    val reviewing: Boolean = false,
) {
    val ready get() = !reviewing && action != null && allocation != null

    fun settle(): PlaySession {
        if (reviewing || action == null || allocation == null) return this
        return PlaySession(duel.settle(action, allocation), reviewing = true)
    }

    fun advance(): PlaySession = when {
        !reviewing -> this
        duel.outcome == Duel.Outcome.ACTIVE -> PlaySession(duel)
        else -> PlaySession()
    }
}

internal data class PaneSplit(val left: Float, val gap: Float)

/** Widths are in dp relative to the content window, including a margin on both sides of the hinge. */
internal fun paneSplit(width: Float, height: Float, hingeStart: Float?, hingeEnd: Float?): PaneSplit? {
    val margin = 20f
    if (hingeStart != null && hingeEnd != null && hingeStart >= 200f && width - hingeEnd >= 200f) {
        return PaneSplit(hingeStart - margin, hingeEnd - hingeStart + 2 * margin)
    }
    if (width < 600f || height < 480f) return null
    return PaneSplit(width / 2 - margin, 2 * margin)
}
