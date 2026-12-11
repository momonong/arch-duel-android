package me.momonong.archduel

import me.momonong.archduel.engine.Duel.*
import org.junit.Assert.*
import org.junit.Test

class ProgressCodecTest {
    private fun roundTrip(s: PlaySession): PlaySession = requireNotNull(ProgressCodec.decode(ProgressCodec.encode(s)))

    @Test fun restoresPartialChoicesReviewAndFinalVerdict() {
        var game = PlaySession().copy(action = Action.CLEAN)
        assertEquals(Action.CLEAN, roundTrip(game).action)
        assertNull(roundTrip(game).allocation)
        for (action in listOf(Action.CLEAN, Action.BASELINE, Action.COMPRESS, Action.ADAPTER, Action.GUARD)) {
            val result = game.copy(action = action, allocation = Allocation.RESERVE).settle()
            val restored = roundTrip(result)
            assertTrue(restored.reviewing)
            assertEquals(result.duel.stats, restored.duel.stats)
            assertEquals(result.duel.history, restored.duel.history)
            if (result.duel.outcome != Outcome.ACTIVE) {
                assertEquals(Outcome.HELD, restored.duel.outcome)
                assertTrue(restored.advance().duel.history.isEmpty())
                return
            }
            game = roundTrip(restored.advance())
            assertFalse(game.reviewing)
            assertNull(game.action)
        }
        fail("A five-round match must finish")
    }

    @Test fun installedV1SaveFinishesOldRulesThenStartsV2() {
        val old = requireNotNull(ProgressCodec.decode("1|CLEAN,RESERVE;BASELINE,RESERVE;COMPRESS,RESERVE|GUARD|RESERVE|pick"))
        assertTrue(old.duel.legacy)
        val end = roundTrip(old.settle())
        assertEquals(Outcome.HELD, end.duel.outcome)
        assertEquals(4, end.duel.history.size)
        assertFalse(end.advance().duel.legacy)
        assertNull(ProgressCodec.decode("1||ADAPTER|-|pick"))
        assertNull(ProgressCodec.decode("2||FULL_TUNE|-|pick"))
    }

    @Test fun rejectsUnknownTruncatedAndImpossibleSnapshots() {
        listOf("", "2||||", "1|CLEAN,UNKNOWN|-|-|review", "1||-|-|review",
            "1|CLEAN,RESERVE|CLEAN|-|review", "1|NOPE,RESERVE|-|-|pick",
            "1|" + List(5) { "CLEAN,RESERVE" }.joinToString(";") + "|-|-|review")
            .forEach { assertNull(it, ProgressCodec.decode(it)) }
    }
}
