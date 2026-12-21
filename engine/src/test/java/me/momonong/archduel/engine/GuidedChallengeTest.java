package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;

public class GuidedChallengeTest {
    @Test public void auditCanBeCorrectWithGuidanceButOnlyTheNextFreshOrderCanEarnCredit() {
        MillAudit clean = MillAudit.restore("A,2,-,-1,0");
        assertEquals("A,2,-,-1,0", clean.encode());
        MillAudit a = MillAudit.restore(clean.help().flag(clean.wrongParcel()).encode());
        a = MillAudit.restore(a.fit(a.order()).submit().encode());
        assertTrue(a.assisted());
        assertTrue(a.correct());
        assertFalse(a.independent());
        assertFalse(a.next().assisted());
        assertTrue(clean.flag(clean.wrongParcel()).fit(clean.order()).submit().independent());
        assertSame(a, a.help());
    }

    @Test public void hintOnEitherLiftStepSurvivesReloadWithoutCountingAsWrongAnswer() {
        for (boolean pickup : new boolean[]{true, false}) {
            RuneVault r = RuneVault.start().newLift();
            if (!pickup) r = r.help();
            while (r.stage() == RuneVault.Stage.CARGO) {
                r = RuneVault.restore(r.ask(r.target() - r.current()).encode());
            }
            assertEquals(RuneVault.Stage.PICKUP, r.stage());
            if (pickup) r = r.help();
            r = RuneVault.restore(r.encode());
            r = RuneVault.restore(r.load(r.noted(r.target() - r.current())).encode());
            assertEquals(RuneVault.Stage.CLEAR, r.stage());
            assertEquals(0, r.mistakes());
            assertTrue(r.assisted());
            assertFalse(r.independent());
            assertFalse(r.newLift().assisted());
            assertSame(r, r.help());
        }
    }

    @Test public void oldRunsAndReadOnlyExplanationsStayUnchanged() {
        String save = "0,PAIR,-1,-1,0,0,0";
        assertEquals(save, RuneVault.restore(save).help().encode());
        assertEquals(save, RuneVault.restore(save + ",H").encode());
        PortFund p = PortFund.start(1);
        assertTrue(PortFund.restore(p.help().lock(1).next().encode()).assisted());
        PortFund closed = p.lock(1);
        assertSame(closed, closed.help());
        assertFalse(closed.next().assisted());
    }
}
