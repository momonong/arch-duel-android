package me.momonong.archduel

import org.junit.Assert.*
import org.junit.Test

class TutorialProgressTest {
    @Test fun mapAndSettingsMustBeExploredBeforeAdvancing() {
        val initial = TutorialProgress(status = TutorialStatus.ACTIVE)
        assertEquals(initial, initial.next())
        val explored = initial.visit(WorldRegion.MARKET).visit(WorldRegion.RUINS)
        assertFalse(explored.ready)
        val advanced = explored.copy(settingsSeen = true).next()
        assertEquals(2, advanced.step)
        assertEquals(explored.visited, advanced.previous().visited)
        assertTrue(advanced.previous().ready)
    }

    @Test fun navigationRespectsStatusAndBounds() {
        val last = TutorialProgress(status = TutorialStatus.ACTIVE, step = 5)
        assertEquals(last, last.next())
        assertEquals(4, last.previous().step)
        val skipped = last.copy(status = TutorialStatus.SKIPPED)
        assertEquals(skipped, skipped.previous())
        val first = TutorialProgress(status = TutorialStatus.ACTIVE)
        assertEquals(first, first.previous())
    }
}
