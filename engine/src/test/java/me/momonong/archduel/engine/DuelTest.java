package me.momonong.archduel.engine;

import org.junit.Test;
import java.util.EnumSet;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.Duel.*;

public class DuelTest {
    @Test public void matchedActionRelievesMorePressureAndPaysForItself() {
        Duel start = Duel.start(true);
        Duel clean = start.settle(Action.CLEAN, Allocation.RESERVE);
        Duel baseline = start.settle(Action.BASELINE, Allocation.RESERVE);
        assertEquals(0, start.history.size());
        assertEquals(Stage.DIRTY_INPUT, clean.history.get(0).stage());
        assertTrue(clean.stats.load() < baseline.stats.load());
        assertTrue(clean.stats.resilience() > start.stats.resilience());
        assertTrue(clean.history.get(0).modelReason().contains("缺值"));
        assertEquals(start.stats, clean.history.get(0).before());
        assertEquals(clean.stats, clean.history.get(0).after());
        assertEquals(Stage.BLIND_TEST, clean.stage());
    }

    @Test public void investingChangesLiquidityAndExposureSeparately() {
        Duel start = Duel.start(true);
        Duel reserve = start.settle(Action.CLEAN, Allocation.RESERVE);
        Duel momentum = start.settle(Action.CLEAN, Allocation.MOMENTUM);
        assertTrue(momentum.stats.cash() < reserve.stats.cash());
        assertTrue(momentum.stats.equity() > reserve.stats.equity());
        assertNotEquals(momentum.history.get(0).fundReason(), reserve.history.get(0).fundReason());
    }

    @Test public void everyPossibleGameEndsWithBoundedScoresAndHistoricalDrawdown() {
        assertEquals(4, Duel.start(true).actions(Stage.DIRTY_INPUT).size());
        assertEquals(4, Allocation.values().length);
        assertEquals(4, Duel.start(true).roundCount());
        EnumSet<Outcome> endings = EnumSet.noneOf(Outcome.class);
        walk(Duel.start(true), endings);
        assertEquals(EnumSet.of(Outcome.HELD, Outcome.BANKRUPT, Outcome.OVERLOADED), endings);
    }

    private static void walk(Duel game, EnumSet<Outcome> endings) {
        if (game.outcome != Outcome.ACTIVE) {
            endings.add(game.outcome);
            if (game.outcome == Outcome.HELD) assertEquals(4, game.history.size());
            assertThrows(IllegalStateException.class, () -> game.settle(Action.CLEAN, Allocation.RESERVE));
            return;
        }
        assertTrue(game.history.size() < 4);
        for (Action action : game.actions(game.stage())) {
            for (Allocation allocation : Allocation.values()) {
                Duel next = game.settle(action, allocation);
                Stats s = next.stats;
                assertTrue(s.load() >= 0 && s.load() <= 100);
                assertTrue(s.resilience() >= 0 && s.resilience() <= 100);
                assertTrue(s.cash() >= 0 && s.cash() <= s.equity());
                assertTrue(s.equity() >= 0 && s.equity() < 200);
                int peak = Math.max(game.stats.peakEquity(), s.equity());
                int drawdown = ((peak - s.equity()) * 10_000 + peak / 2) / peak;
                assertEquals(peak, s.peakEquity());
                assertEquals(Math.max(game.stats.maxDrawdownBp(), drawdown), s.maxDrawdownBp());
                assertTrue(s.maxDrawdownBp() >= 0 && s.maxDrawdownBp() <= 10_000);
                assertEquals(game.history.size() + 1, next.history.size());
                walk(next, endings);
            }
        }
    }
}
