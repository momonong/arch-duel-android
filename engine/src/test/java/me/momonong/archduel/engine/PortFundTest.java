package me.momonong.archduel.engine;

import org.junit.Test;
import static me.momonong.archduel.engine.PortFund.*;
import static org.junit.Assert.*;

public class PortFundTest {
    @Test public void aProfitableTradeCanBreakTheReserveBeforePricesAreRevealed() {
        PortFund start = start(0);
        assertNull(start.receipt());
        assertEquals(100, start.riskBudget());
        assertEquals(0, start.lock(0).next().lock(0).next().lock(0).next().lock(6).next().riskBudget());
        assertEquals(844, start.preview(6).floor());
        assertEquals(12, start.preview(6).fees());
        PortFund day = start.lock(6);
        assertFalse(day.receipt().safe());
        assertEquals(78, day.receipt().net());
        assertEquals(1078, day.cash());
        assertEquals(1, day.breaches());
        assertEquals(day, day.lock(0));
    }

    @Test public void alternativeTradeKeepsTheSamePricesAndNeverRewritesTheOrder() {
        PortFund day = start(0).lock(3);
        assertEquals(39, day.cash() - 1000);
        assertEquals(1000, day.compare(0).after());
        assertFalse(day.compare(6).safe());
        assertTrue(day.receipt().safe());
        assertEquals(3, day.receipt().units());
        PortFund loss = day.next().lock(2);
        assertTrue(loss.receipt().safe());
        assertEquals(1019, loss.cash());
        assertEquals(5, loss.volume());
        assertEquals(loss, restore(loss.encode()));
        assertEquals(1019, loss.next().preview(0).floor());
    }

    @Test public void theSameOpeningCanLeadToDifferentMarkets() {
        assertEquals(start(0).preview(3), start(1).preview(3));
        assertNotEquals(start(0).lock(3).cash(), start(1).lock(3).cash());
        assertEquals(start(0), start(0).lock(-1));
        assertEquals(start(0), start(0).lock(7));
        assertEquals(start(0), restore("0,999999,1"));
    }

    @Test public void repeatingTheFirstWeekPlanCanPutPayAtRiskInRoughWeather() {
        PortFund plan = start(2);
        for (int n : new int[]{2,2,3,0}) plan = plan.lock(n).next();
        assertFalse(plan.preview(3).safe());
        assertFalse(plan.lock(3).next().success());
        assertTrue(plan.preview(1).safe());
    }

    @Test public void reserveAndParticipationBothMatterInEveryWeek() {
        for (int i = 0; i < WEEKS; i++) {
            PortFund idle = start(i), plan = start(i);
            int[] positions = i == 2 ? new int[]{3,2,3,1,1} : new int[]{2,2,3,0,3};
            for (int n : positions) {
                idle = idle.lock(0).next();
                plan = plan.lock(n).next();
            }
            assertTrue(idle.done());
            assertFalse(idle.success());
            assertTrue(plan.done());
            assertTrue(plan.success());
            assertEquals(plan, plan.lock(1));
            assertEquals(plan, restore(plan.encode()));
            assertEquals(10, plan.volume());
            assertEquals(0, plan.breaches());
        }
    }
}
