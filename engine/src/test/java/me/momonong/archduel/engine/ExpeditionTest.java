package me.momonong.archduel.engine;

import org.junit.Test;
import static org.junit.Assert.*;
import static me.momonong.archduel.engine.Duel.Outcome;

public class ExpeditionTest {
    @Test public void stridesChooseDifferentCardsAndSprintCostsThree() {
        Expedition base = Expedition.start();
        assertEquals(Expedition.Tile.EXCHANGE.cash - 3, base.preview(2).cash());
        assertEquals(Expedition.Tile.DEPOT.cash, base.preview(1).cash());
        assertNotEquals(base.travel(1).duel.stats, base.travel(2).duel.stats);
        assertEquals(Expedition.Tile.CAMP, base.travel(1).preview(2).destination());
    }

    @Test public void everyRouteReplaysExactlyAndEndsAtPortOrOnFailure() {
        explore(Expedition.start());
        assertEquals(Outcome.HELD, Expedition.restore("11111").duel.outcome);
        assertThrows(IllegalArgumentException.class, () -> Expedition.restore("222"));
        assertThrows(IllegalStateException.class, () -> Expedition.restore("2211"));
    }
    private void explore(Expedition at) {
        Expedition replay = Expedition.restore(at.trail);
        assertEquals(at.duel.history, replay.duel.history);
        assertEquals(at.position, replay.position);
        if (at.duel.outcome != Outcome.ACTIVE) {
            if (at.duel.outcome == Outcome.HELD) assertEquals(Expedition.FINISH, at.position);
            return;
        }
        for (int steps=1; steps<=2 && at.position+steps<=Expedition.FINISH; steps++) explore(at.travel(steps));
    }
}
