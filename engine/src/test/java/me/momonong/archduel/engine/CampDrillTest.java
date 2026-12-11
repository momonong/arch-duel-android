package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;

public class CampDrillTest {
    @Test public void practiceRequiresEvidenceAndAllowsRetry() {
        assertEquals(CampDrill.ORDER, CampDrill.ORDER.dispatch(true));
        var step = CampDrill.ORDER.accept();
        assertEquals(CampDrill.EVIDENCE, step.cite(false));
        assertEquals(CampDrill.EVIDENCE, step.dispatch(true));
        step = step.cite(true);
        assertEquals(CampDrill.DISPATCH, step.dispatch(false));
        assertEquals(CampDrill.REPORT, step.dispatch(true));
    }

    @Test public void timingIncludesBothParallelBenchesAndEveryCrate() {
        var before = CampDrill.simulate(false);
        var after = CampDrill.simulate(true);
        assertEquals(8, before.beats());
        assertEquals(4, after.beats());
        assertEquals(4, before.left() + before.right());
        assertEquals(4, after.left() + after.right());
        assertFalse(before.onTime());
        assertTrue(after.onTime());
    }
}
