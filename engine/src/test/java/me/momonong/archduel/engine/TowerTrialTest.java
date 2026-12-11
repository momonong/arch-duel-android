package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.TowerTrial.*;

public class TowerTrialTest {
    @Test public void findingTheKeySpendsEachPointOnceAndStopsTheSearch() {
        TowerTrial run = story();
        assertEquals(run, run.next());
        assertEquals(run, run.open(-1));
        assertEquals(run, run.open(5));
        run = run.open(0).open(1).open(1).open(2);
        assertEquals(2, run.energy());
        assertFalse(run.solved());
        run = run.open(3);
        assertTrue(run.solved());
        assertEquals(run, run.open(4));
        assertEquals("0123", run.order());
        assertEquals(Room.HALL, run.next().room());
        assertEquals(5, story().energy());
    }

    @Test public void demonstrateThenPredictCompareAndExplain() {
        var hall = story().open(3).next();
        assertEquals(hall, hall.answer("10"));
        assertEquals(hall, hall.next());
        var race = hall.answer("100").next();
        assertEquals(Room.RACE, race.room());
        assertFalse(race.answer("pairs").solved());
        race = race.resize(3);
        assertEquals(race, restore(race.save()));
        assertEquals(race, race.answer("linear"));
        var pack = race.answer("pairs").next();
        assertEquals(Room.PACK, pack.room());
        assertFalse(pack.tryBag(true).answer("cursor").solved());
        pack = pack.tryBag(false).tryBag(true);
        assertEquals(pack, restore(pack.save()));
        assertEquals(pack, pack.answer("log"));
        var quiz = pack.answer("cursor").next();
        assertEquals(Room.INTERVIEW, quiz.room());
        assertEquals(quiz, quiz.answer("O(1)"));
        var clear = quiz.answer("O(n)").next();
        assertEquals(Room.CLEAR, clear.room());
        assertEquals(clear, restore(clear.save()));
        assertEquals(clear, clear.next());
    }

    @Test public void directAnswerShowsCompleteHallAndMemoryScalesOnlyForCopies() {
        var hall = story().open(3).next();
        assertEquals(9, hall.visibleChecks(9));
        assertEquals(100, hall.answer("100").visibleChecks(0));
        assertEquals(100, hall.visibleChecks(101));
        var pack = hall.answer("100").next().resize(5).answer("pairs").next();
        assertEquals(1, pack.slots(false));
        assertEquals(1000000, pack.slots(true));
    }

    @Test public void growthUsesExactBoundsAndLongPairCounts() {
        assertEquals(1, counts(1).binary());
        assertEquals(0, counts(1).pairs());
        assertEquals(7, counts(100).binary());
        assertEquals(10, counts(1000).binary());
        assertEquals(499500L, counts(1000).pairs());
        assertEquals(499999500000L, counts(1000000).pairs());
        assertThrows(IllegalArgumentException.class, () -> counts(0));
    }

    @Test public void challengeAndDamagedSavesStayPlayable() {
        for (int key = 0; key < 5; key++) {
            var trial = challenge(key);
            for (int i = 0; i < 5; i++) trial = trial.open(i);
            assertEquals(4 - key, trial.energy());
            assertEquals(trial, restore(trial.save()));
            assertTrue(trial.next().answer(String.valueOf(trial.hallSize())).solved());
        }
        assertEquals(story(), restore(""));
        assertEquals(story(), restore("HALL|invalid"));
        assertEquals(story(), restore(story().save().replace("CHESTS", "UNKNOWN")));
    }
}
