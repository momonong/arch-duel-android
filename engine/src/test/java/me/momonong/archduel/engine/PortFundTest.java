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
        assertEquals(3, day.comparisonUnits());
        assertEquals(39, day.compare(day.comparisonUnits()).net());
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
        assertEquals(4, day.comparisonUnits());
        assertFalse(day.compare(day.comparisonUnits()).safe());
        assertEquals(-1, day.next().comparisonUnits());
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
        PortFund plan = restore("2,,0");
        for (int n : new int[]{2,2,3,0}) plan = plan.lock(n).next();
        assertFalse(plan.preview(3).safe());
        assertFalse(plan.lock(3).next().success());
        assertTrue(plan.preview(1).safe());
    }

    // Pre-0.11 orders must settle under exactly the route on which they were made.
    @Test public void upgradeRetainsTheOldRouteAndNeverAwardsAnIndependentResult() {
        PortFund old = restore("1,22,1");
        assertEquals(988, old.cash());
        assertEquals(10, old.receipt().downside());
        assertEquals(16, old.receipt().net());
        assertEquals(old, restore(old.encode()));
        assertFalse(old.challenge());
        assertTrue(old.changeWeek().challenge());
        assertEquals(45, restore("2,2230,0").downside());
    }

    private int[] planFor(PortFund game, int alternate) {
        if (!game.challenge()) return new int[]{2,2,3,0,3};
        int[] plan = new int[DAYS];
        int normal = 0;
        // These two policies only inspect the current day's open forecast.
        for (int i = 0; i < DAYS; i++) {
            if (game.downside() >= 50) plan[i] = 0;
            else if (game.downside() >= 30) plan[i] = 2 - alternate;
            else if (game.downside() <= 15) plan[i] = 4 + (normal++ == 0 ? alternate : 0);
            else plan[i] = normal++ < 2 ? 2 + alternate : 3 - alternate;
            game = game.lock(plan[i]).next();
        }
        return plan;
    }

    private PortFund play(PortFund game, int[] orders) {
        for (int n : orders) {
            PortFund close = game.lock(n);
            assertNotNull(close.receipt());
            assertTrue(close.receipt().after() >= close.receipt().quote().floor());
            assertEquals(close, restore(close.encode()));
            game = close.next();
        }
        assertTrue(game.done());
        return game;
    }

    @Test public void differentWeatherRequiresDifferentPositionsAndAllowsMultipleStrategies() {
        java.util.Set<Integer> storms = new java.util.HashSet<>();
        for (int route = 1; route <= 60; route++) {
            PortFund g = start(route);
            for (int n = 0; n <= MAX_UNITS; n++) {
                int[] fixed = new int[DAYS];
                java.util.Arrays.fill(fixed, n);
                assertFalse("constant order won route " + route, play(g, fixed).success());
            }
            assertFalse(java.util.Arrays.equals(planFor(g, 0), planFor(g, 1)));
            for (int alt = 0; alt < 2; alt++) {
                int[] plan = planFor(g, alt);
                PortFund f = play(g, plan);
                assertTrue("route "+route, f.independent());
                for (int d=0; d<DAYS; d++) if (plan[d]==0) storms.add(d);
            }
        }
        assertEquals(DAYS, storms.size());
    }

    @Test public void twoStormsCannotPushTheForecastBelowAZeroTicketPrice() {
        for (int week = 3; week <= 300; week += 3) {
            PortFund day = start(week);
            for (int i = 0; i < DAYS; i++) {
                assertTrue("week " + week + " day " + (i+1), day.downside() <= day.opening());
                day = day.lock(0).next();
            }
        }
    }

    @Test public void neitherAvoidingEveryWarningNorPlacingThreeOnCalmDaysAlwaysWorks() {
        boolean missedBySkipping = false, missedByThree = false;
        for (int route = 1; route <= 60; route++) {
            PortFund skip = start(route), three = start(route);
            for (int i = 0; i < DAYS; i++) {
                skip = skip.lock(skip.downside() >= 18 ? 0 : MAX_UNITS).next();
                three = three.lock(three.downside() >= 50 ? 0 : 3).next();
            }
            missedBySkipping |= !skip.success();
            missedByThree |= !three.success();
        }
        assertTrue(missedBySkipping);
        assertTrue(missedByThree);
    }

    @Test public void takingHelpEvenOnAnEarlierDayOrRepeatingIsPractice() {
        PortFund g = start(1);
        int[] plan = planFor(g, 1);
        PortFund done = play(restore(g.help().encode()), plan);
        assertTrue(done.success());
        assertFalse(done.independent());
        assertFalse(play(done.retry(), plan).independent());
        assertFalse(play(start(0), new int[]{2,2,3,0,3}).independent());
        assertEquals(3, start(0).maxSafeUnits());
        assertEquals(56, start(0).preview(6).shortfall());
    }

    @Test public void reserveAndParticipationBothMatterInEveryWeek() {
        for (int i = 0; i < WEEKS; i++) {
            PortFund idle = start(i), plan = start(i);
            int[] positions = planFor(plan, 0);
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
            assertTrue(plan.volume() >= QUOTA);
            assertEquals(0, plan.breaches());
        }
    }
}
