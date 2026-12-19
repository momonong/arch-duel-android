package me.momonong.archduel.engine;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.TowerProblem.*;

public class TowerMachineTest {
    @Test public void markEveryOccurrenceAndNeverAcceptOnlyTheRightCount() {
        var log = TowerLog.start();
        var input = REMOVE.roll(0);
        var marks = new java.util.ArrayList<Integer>();
        int other = -1;
        for (int i = 0; i < input.values().length; i++) {
            if (input.values()[i] == input.target()) marks.add(i);
            else other = i;
        }
        assertTrue(marks.size() > 1 && other >= 0);
        assertTrue(log.markRemoved(marks).predicted());
        marks.set(0, other);
        assertFalse(log.markRemoved(marks).predicted());
    }

    @Test public void retryRestoresTheBrokenStepOfTheSavedStrategy() {
        for (var p : TowerProblem.values()) {
            var plan = TowerPlan.forRoom(p);
            for (int slot = 0; slot < 2; slot++) {
                var choice = plan.choice(slot);
                assertFalse(choice.question().isBlank());
                assertEquals(3, java.util.Set.of(choice.at(0), choice.at(1), choice.at(2)).size());
                var failed = new TowerLog(0, 1, 0, false, true, 0, 0, false, false, false)
                    .choose(slot, 1).submit(p);
                assertTrue(failed.submitted());
                assertFalse(failed.cleared());
                var draft = TowerLog.restore(failed.save());
                int repair = TowerPlan.retrySlot(p, draft);
                assertEquals(slot, repair);
                assertTrue(draft.choose(repair, 0).submit(p).cleared());
            }
        }
    }

    @Test public void everyBrokenProgramHasAShortLegalCounterexample() {
        for (TowerProblem p : values()) {
            var puzzle = Counterexample.of(p);
            assertFalse(puzzle.test("").valid());
            assertFalse(puzzle.test("9999999").valid());
            boolean found = false;
            for (int n = 0; n < 1000 && !found; n++) {
                var attempt = puzzle.test(String.valueOf(n));
                if (attempt.valid() && attempt.broke()) {
                    found = true;
                    assertNotEquals(attempt.expected(), attempt.result().display());
                }
            }
            assertTrue(p.id, found);
        }
        assertFalse(Counterexample.of(PAIRS).test("333").valid());
        assertTrue(Counterexample.of(PAIRS).test("324").broke());
        assertFalse(Counterexample.of(TOP).test("12").valid());
        assertFalse(Counterexample.of(ANAGRAM).test("010").broke());
    }

    @Test public void everyRollAndTraceMatchesIndependentOracle() {
        for (TowerProblem p : values()) {
            for (int seed = 0; seed < 100; seed++) {
                var in = p.roll(seed);
                assertTrue(p.id + " " + seed, TowerMachine.judge(p, in, 0, 0).ok());
                if (p.boss()) {
                    int count = 0;
                    for (int i = 0; i < in.values().length; i++)
                        for (int j = i + 1; j < in.values().length; j++)
                            if (in.values()[i] + in.values()[j] == in.target()) count++;
                    assertEquals(1, count);
                }
            }
            for (int l = 0; l < 3; l++) for (int r = 0; r < 3; r++) {
                String[] lines = p.code(l, r);
                for (var input : p.checks()) {
                    int[] original = input.values().clone();
                    var run = TowerMachine.run(p, input, l, r);
                    int work = 0;
                    for (var frame : run.frames()) {
                        assertTrue(frame.line() > 0 && frame.line() <= lines.length);
                        assertTrue(frame.work() >= work);
                        work = frame.work();
                    }
                    assertArrayEquals(original, input.values());
                }
                // Reversing both the bucket index and traversal is a second valid program.
                boolean valid = l == 0 && r == 0 || p == TOP && l == 2 && r == 1;
                assertEquals(p.id + " " + l + "/" + r, valid, TowerMachine.judge(p, p.roll(0), l, r).ok());
            }
        }
    }
    @Test public void pairOrderingAndCounterexamples() {
        assertTrue(TowerMachine.predict(HASH, HASH.checks()[0], "[2, 1]"));
        assertFalse(TowerMachine.predict(HASH, HASH.checks()[0], "0,0"));
        assertTrue(TowerMachine.predict(TOP, TOP.checks()[1], "2，-5"));
        var bad = TowerMachine.judge(PAIRS, PAIRS.roll(0), 1, 0);
        assertFalse(bad.ok());
        assertEquals("[0, 0]", bad.run().value());
        assertEquals("[1, 2]", bad.expected());
        assertEquals("2，前段 [2, 9]", TowerMachine.run(REMOVE, REMOVE.checks()[0], 0, 0).display());
    }
    @Test public void replaySavesSkillsAndNeverAwardsUnaidedForHintsOrWrongAttempts() {
        for (TowerProblem p : values()) {
            var log = TowerLog.start();
            assertSame(log, log.submit(p));
            log = log.answer(p, "bad");
            assertEquals(1, log.misses());
            for (int seed = 0; seed < 3; seed++) {
                assertEquals(seed, log.seed());
                if (seed == 1) log = log.hint();
                log = log.answer(p, TowerMachine.run(p, p.roll(seed), 0, 0).value()).choose(0, 0).choose(1, 0);
                assertEquals(log, TowerLog.restore(log.save()));
                log = log.submit(p);
                assertEquals(2 + seed, log.stars());
                assertTrue(log.cleared());
                assertSame(log, log.submit(p));
                assertEquals(log, TowerLog.restore(log.save()));
                log = log.reroll();
                assertFalse(log.predicted());
                assertEquals(2 + seed, log.stars());
            }
        }
        assertEquals(TowerLog.start(), TowerLog.restore("0,0,0,true,true,999,1,true,true,false"));
    }
    @Test public void costGatesRequireDifferentStrategies() {
        assertEquals(49995000, TowerLog.measure(false, 10000, 100000, 10000).checks());
        for (var p : new TowerProblem[]{HASH, PAIRS}) {
            boolean hash = p == PAIRS;
            var log = TowerLog.start().answer(p, TowerMachine.expected(p, p.roll(0))).choose(0,0).choose(1,0).submit(p);
            assertFalse(log.seal(p, !hash).bonus());
            assertTrue(log.seal(p, hash).reroll().bonus());
        }
    }
}
