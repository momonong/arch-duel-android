package me.momonong.archduel.engine;

import org.junit.Test;
import static me.momonong.archduel.engine.RuneVault.*;
import static org.junit.Assert.*;

public class RuneVaultTest {
    private RuneVault slate() {
        RuneVault first = start().pick(0).pick(2);
        assertEquals(Stage.RACE, first.stage());
        RuneVault dark = first.advance();
        assertEquals(Stage.DARK, dark.stage());
        assertEquals(150, dark.burned());
        return dark.advance();
    }

    @Test public void oneStoneCannotOpenBothLocks() {
        RuneVault one = start().pick(0);
        assertEquals(-1, one.pick(0).first());
        RuneVault miss = one.pick(1);
        assertEquals(Stage.PAIR, miss.stage());
        assertEquals(5, miss.sum());
        assertEquals(Stage.RACE, miss.pick(0).pick(2).stage());
    }

    @Test public void aWrongLookupDoesNotMoveTheCursorOrRecordTheCurrentValue() {
        RuneVault gate = slate();
        assertEquals(2, gate.current());
        RuneVault wrong = gate.ask(2);
        assertEquals(0, wrong.cursor());
        assertEquals(-1, wrong.noted(2));
        assertEquals(wrong, restore(wrong.encode()));
        RuneVault next = wrong.ask(8);
        assertEquals(0, next.noted(2));
        assertEquals(5, next.current());
        assertEquals(-1, next.noted(5));
        assertEquals(Stage.SLATE, next.ask(5).stage());
        assertEquals(1, next.ask(5).noted(5));
    }

    @Test public void aPairOfEqualValuesNeedsTwoPositionsEvenOnTheUnassistedBoard() {
        RuneVault first = slate().ask(8).ask(5).ask(9).ask(7);
        assertEquals(Stage.READY, first.stage());
        RuneVault boss = first.advance();
        assertEquals(Stage.OPEN, boss.stage());
        assertEquals(1, boss.first());
        assertEquals(99, boss.second());
        assertEquals(100, boss.burned());
        RuneVault trial = boss.advance().ask(4).ask(6);
        assertEquals(Stage.CARGO, trial.stage());
        assertEquals(-1, trial.second());
        RuneVault pickup = trial.ask(3).ask(7).ask(6);
        assertEquals(Stage.PICKUP, pickup.stage());
        assertEquals(1, pickup.noted(6));
        assertEquals(Stage.PICKUP, pickup.load(4).stage());
        assertEquals(1, pickup.load(4).mistakes());
        assertEquals(Stage.PICKUP, pickup.load(0).stage());
        assertEquals(pickup.load(0), restore(pickup.load(0).encode()));
        RuneVault done = pickup.load(4).load(1);
        assertEquals(Stage.CLEAR, done.stage());
        assertEquals(1, done.first());
        assertEquals(4, done.second());
        assertEquals(12, done.sum());
    }

    private String pair(RuneVault run) {
        int a = run.values()[run.first()], b = run.values()[run.second()];
        return Math.min(a,b) + ":" + Math.max(a,b);
    }

    @Test public void aFreshLiftNeedsAFirstTryAndKeepsTheRestoredMistake() {
        RuneVault old=restore("0,CLEAR,1,4,4,0,0");
        assertFalse(old.independent());
        RuneVault game=old.newLift();
        int wrong = game.target()-game.current()==1 ? 2 : 1;
        game=restore(game.ask(wrong).encode());
        assertEquals(1,game.mistakes());
        while (game.stage()==Stage.CARGO) game=game.ask(game.target()-game.current());
        game=game.load(game.noted(game.target()-game.current()));
        assertEquals(Stage.CLEAR,game.stage());
        assertFalse(game.independent());
        assertNotEquals(game.target(),game.newLift().target());
        assertEquals(0,game.newLift().mistakes());
    }

    private void assertUniquePair(RuneVault puzzle) {
        int matches = 0;
        int[] values = puzzle.values();
        for (int i = 0; i < values.length; i++) {
            int needed = puzzle.target() - values[i];
            assertTrue(needed >= 1 && needed <= 9);
            for (int j = 0; j < i; j++) if (values[j] == needed) matches++;
        }
        assertEquals(1, matches);
    }

    @Test public void everyReplayIsSolvableWithinBudgetAndRestoresMidway() {
        RuneVault game = start().replay();
        java.util.Set<Integer> targets = new java.util.HashSet<>();
        java.util.Set<String> gates = new java.util.HashSet<>(), bosses = new java.util.HashSet<>();
        for (int map = 0; map < 96; map++) {
            assertUniquePair(game);
            targets.add(game.target());
            int[] room = game.values();
            for (int i = 0; i < room.length; i++) for (int j = i+1; j < room.length; j++) {
                if (room[i] + room[j] == game.target()) game = game.pick(i).pick(j);
            }
            assertEquals(Stage.RACE, game.stage());
            gates.add(pair(game));
            game = game.advance();
            assertEquals(Stage.DARK, game.stage());
            assertUniquePair(game);
            game = game.advance();
            for (int i = 0; i < 4; i++) game = game.ask(game.target() - game.current());
            game = game.advance();
            assertEquals(Stage.OPEN, game.stage());
            assertTrue(game.first() < game.second());
            assertEquals(game.target(), game.sum());
            bosses.add(pair(game));
            assertTrue(game.burned() <= 150);
            game = game.advance();
            assertUniquePair(game);
            for (int i = 0; i < 8 && game.stage() == Stage.CARGO; i++) {
                assertEquals(game, restore(game.encode()));
                game = game.ask(game.target() - game.current());
            }
            assertEquals(Stage.PICKUP, game.stage());
            assertEquals(game, restore(game.encode()));
            game = game.load(game.noted(game.target() - game.current()));
            assertEquals(Stage.CLEAR, game.stage());
            assertEquals(game, restore(game.encode()));
            assertTrue(game.independent());
            game = game.replay();
        }
        assertTrue(targets.size() >= 4);
        assertTrue(gates.size() >= 10);
        assertTrue(bosses.size() >= 8);
        assertEquals(start(), restore("0,CARGO,999"));
        assertEquals(start(), restore("0,PICKUP,2,4,4,0,0"));
        assertEquals(start(), restore("1,PICKUP,-1,-1,2,0,0"));
    }
}
