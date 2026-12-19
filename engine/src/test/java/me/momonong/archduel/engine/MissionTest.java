package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.Mission.*;

public class MissionTest {
    @Test public void eachMissionRequiresIndependentEvidenceInferenceAndAction() {
        for (Mission m : values()) {
            int wins = 0;
            for (int e = 0; e < m.evidence.size(); e++)
                for (int d = 0; d < m.hypotheses.size(); d++)
                    for (int a = 0; a < m.actions.size(); a++)
                        if (m.passed(e,d,a)) wins++;
            assertEquals(m.id, 1, wins);
            assertEquals(2, CaseLibrary.search(CaseLibrary.corpus(), m.id, "", "", "").size());
            assertTrue(CaseLibrary.lesson(m.id).playable());
            assertFalse(m.passed(-1,-1,-1));
        }
    }
    @Test public void samplingAndStridesRespectBudgetAndDetection() {
        assertFalse(VisionReplay.probe(SPATIAL,1,5).lit());
        assertTrue(VisionReplay.probe(SPATIAL,2,5).lit());
        assertTrue(VisionReplay.play(SPATIAL, 2).metric().contains("64 B"));
        assertFalse(VisionReplay.play(SPATIAL, 3).pass());
        assertTrue(VisionReplay.play(KERNEL, 1).report().contains("[2, 0, 1, 0]"));
        assertTrue(VisionReplay.play(KERNEL, 2).metric().contains("28800"));
        assertTrue(VisionReplay.play(KERNEL, 2).pass());
        assertFalse(VisionReplay.play(KERNEL, 3).pass());
        assertTrue(VisionReplay.play(SKIP, 1).metric().contains("1.4641"));
        assertTrue(VisionReplay.play(SKIP, 2).metric().contains("0.0001"));
        assertFalse(VisionReplay.probe(SKIP,3,2).lit());
        for (int i = 0; i < 6; i++) assertEquals(i == 4, VisionReplay.play(DETECTION,i).pass());
        assertTrue(VisionReplay.play(DETECTION,4).report().contains("F33"));
    }
    @Test public void allEighteenBooksMatchLockedReplayInTenthsAndBasisPoints() {
        check(OSCILLATION, new int[]{280,-270,0}, new int[]{110,360,0}, 0);
        check(INSTITUTION, new int[]{165,15,100}, new int[]{435,185,300}, 1);
        check(VALUATION, new int[]{-150,-205,-105}, new int[]{250,355,155}, 2);
        check(NEWS, new int[]{-220,0,130}, new int[]{310,0,60}, 2);
        check(BACKTEST, new int[]{380,-240,0}, new int[]{92,267,0}, 1);
        check(DRAWDOWN, new int[]{140,600,1040}, new int[]{875,1058,1260}, 0);
        assertEquals(73400, HarborReplay.play(DRAWDOWN,0).cash());
        assertEquals(50, HarborReplay.play(DRAWDOWN,0).shares());
        assertEquals(25, HarborReplay.play(VALUATION,2).fee());
        assertEquals(200, HarborReplay.play(BACKTEST,1).slip());
        assertEquals(94900, (int) HarborReplay.play(DRAWDOWN,0).path().get(4));
    }
    private void check(Mission m, int[] net, int[] dd, int valid) {
        for (int i = 0; i < net.length; i++) {
            HarborReplay r = HarborReplay.play(m, i);
            assertEquals(m.id, 10 * net[i], r.net());
            assertEquals(m.id, dd[i], r.drawdownBp());
            assertEquals(m.id, i == valid, r.compliant());
            assertEquals(r.fee(), r.slip());
            assertTrue(r.cash() >= 0);
        }
    }
    @Test public void preDecisionCluesDoNotGiveAwayFutureFills() {
        for (Mission m : values()) {
            if (!m.market()) continue;
            assertFalse(m.evidence.toString().contains("D+1 開 "));
            for (int i = 0; i < m.actions.size(); i++) {
                var ledger = HarborReplay.play(m,i);
                assertFalse(m.evidence.contains(ledger.fills()));
                assertFalse(m.evidence.toString().contains(ledger.summary()));
            }
        }
    }
}
