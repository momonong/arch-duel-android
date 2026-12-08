package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.Duel.*;

public class CampaignTest {
    private Duel toTraining() {
        return Duel.start().settle(Action.CLEAN, Allocation.RESERVE)
                .settle(Action.BASELINE, Allocation.RESERVE).settle(Action.COMPRESS, Allocation.RESERVE);
    }

    @Test public void cleaningReducesNextWavesErosionAndTradingChargesCash() {
        Duel cleaned = Duel.start().settle(Action.CLEAN, Allocation.RESERVE);
        Duel raw = Duel.start().settle(Action.GUARD, Allocation.RESERVE);
        assertEquals(4, cleaned.forecast(Stage.BLIND_TEST, Action.BASELINE).resilience()
                - raw.forecast(Stage.BLIND_TEST, Action.BASELINE).resilience());
        assertEquals(Duel.start(true).settle(Action.CLEAN, Allocation.RESERVE).stats.cash()-1, cleaned.stats.cash());
    }

    @Test public void bandwidthAndTrainingBudgetsChangeActualSettlement() {
        Duel second = Duel.start().settle(Action.CLEAN, Allocation.RESERVE).settle(Action.BASELINE, Allocation.RESERVE);
        assertEquals(6, second.forecast(Stage.BANDWIDTH, Action.BASELINE).incoming()
                - second.forecast(Stage.BANDWIDTH, Action.COMPRESS).incoming());
        Duel training = toTraining();
        Duel full = training.settle(Action.FULL_TUNE, Allocation.RESERVE);
        Duel adapter = training.settle(Action.ADAPTER, Allocation.RESERVE);
        assertEquals(8, full.stats.load() - adapter.stats.load());
        assertTrue(full.stats.cash() < adapter.stats.cash());
        assertTrue(full.stats.resilience() > adapter.stats.resilience());
        assertTrue(training.settle(Action.BASELINE, Allocation.RESERVE).stats.resilience() < training.stats.resilience());
        assertTrue(full.history.get(3).modelReason().contains("64/48"));
    }

    @Test public void campaignPathsRespectRiskLimitsAndReachAllThreeEndings() {
        int[] ends = new int[Outcome.values().length];
        audit(Duel.start(), ends);
        for (Outcome outcome : new Outcome[]{Outcome.HELD, Outcome.OVERLOADED, Outcome.BANKRUPT}) {
            assertTrue(ends[outcome.ordinal()] > 0);
        }
    }

    private void audit(Duel game, int[] ends) {
        if (game.outcome != Outcome.ACTIVE) {
            ends[game.outcome.ordinal()]++;
            if (game.outcome == Outcome.HELD) assertEquals(game.roundCount(), game.history.size());
            return;
        }
        for (Action action : game.actions(game.stage())) {
            for (Allocation allocation : Allocation.values()) {
                Duel next = game.settle(action, allocation);
                Stats s = next.stats;
                assertTrue(s.load() >= 0 && s.load() <= 100 && s.resilience() >= 0 && s.resilience() <= 100);
                assertTrue(s.cash() >= 0 && s.cash() <= s.equity());
                int peak = Math.max(game.stats.peakEquity(), s.equity());
                int drawdown = ((peak - s.equity()) * 10_000 + peak / 2) / peak;
                assertEquals(peak, s.peakEquity());
                assertEquals(Math.max(game.stats.maxDrawdownBp(), drawdown), s.maxDrawdownBp());
                audit(next, ends);
            }
        }
    }

    @Test public void retryBudgetTerminatesAndPaysForCheckpoint() {
        Duel d = toTraining().settle(Action.ADAPTER, Allocation.RESERVE);
        assertEquals(12,d.forecast(Stage.RETRY_STORM,Action.GUARD).actionCost());
        assertEquals(Action.CLEAN.cost+6,d.forecast(Stage.RETRY_STORM,Action.CLEAN).actionCost());
        Duel end = d.settle(Action.GUARD, Allocation.RESERVE);
        assertEquals(Outcome.HELD,end.outcome);
        assertTrue(end.stats.load() < d.settle(Action.CLEAN, Allocation.RESERVE).stats.load());
        assertEquals(5,end.history.size());
    }
}
