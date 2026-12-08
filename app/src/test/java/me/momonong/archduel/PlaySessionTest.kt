package me.momonong.archduel

import me.momonong.archduel.engine.Duel
import org.junit.Assert.*
import org.junit.Test

class PlaySessionTest {
    @Test fun requiresBothChoicesAndCannotSettleTwice() {
        val start = PlaySession()
        assertSame(start, start.settle())
        val ready = start.copy(action = Duel.Action.CLEAN, allocation = Duel.Allocation.RESERVE)
        val review = ready.settle()
        assertTrue(review.reviewing)
        assertEquals(1, review.duel.history.size)
        assertSame(review, review.settle())
        val next = review.advance()
        assertNull(next.action)
        assertNull(next.allocation)
        assertFalse(next.reviewing)
        assertEquals(Duel.Stage.BLIND_TEST, next.duel.stage())
    }

    @Test fun compactCoverAndWideWindowUseAvailableSpaceAroundTheActualCrease() {
        assertNull(paneSplit(412f, 900f, null, null))
        assertNull(paneSplit(900f, 410f, null, null))
        assertEquals(PaneSplit(380f, 40f), paneSplit(800f, 800f, null, null))
        assertEquals(PaneSplit(320f, 64f), paneSplit(800f, 800f, 340f, 364f))
        assertEquals(PaneSplit(380f, 40f), paneSplit(800f, 800f, 0f, 0f))
    }
}
