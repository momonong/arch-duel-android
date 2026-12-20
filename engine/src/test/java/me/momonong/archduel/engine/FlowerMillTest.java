package me.momonong.archduel.engine;

import org.junit.Test;
import static me.momonong.archduel.engine.FlowerMill.*;
import static org.junit.Assert.*;

public class FlowerMillTest {
    private FlowerMill trained() {
        FlowerMill mill = start();
        for (int i : new int[]{0, 1, 1, 0, 1, 0}) mill = mill.sort(i);
        assertEquals(Stage.EQUIP, mill.stage());
        return mill;
    }

    @Test public void aMissKeepsTheSameFlowerAndDoesNotTeachABadLabel() {
        FlowerMill m = start().sort(1);
        assertTrue(m.missed());
        assertEquals(0, m.sorted());
        assertEquals(1, restore(m.encode()).sort(0).sorted());
        assertEquals(Stage.SORT, m.fit(Lens.LENGTH).stage());
    }

    @Test public void aPerfectTrainingScoreMayFailAfterRepacking() {
        FlowerMill boxes = trained().fit(Lens.BOX);
        assertEquals(6, boxes.trainingHits());
        assertEquals(Stage.TRIAL, boxes.stage());
        assertEquals(2, boxes.ship().hits());
        assertFalse(boxes.ship().passed());
        FlowerMill repair = restore(boxes.ship().encode()).next().fit(Lens.LENGTH).ship();
        assertEquals(6, repair.hits());
        assertTrue(repair.passed());
        assertEquals(1, repair.failures());
    }

    @Test public void aStampMadeAfterSortingCannotLabelLiveGoods() {
        FlowerMill stamps = trained().fit(Lens.STAMP).ship();
        assertEquals(6, stamps.trainingHits());
        assertEquals(0, stamps.hits());
        for (int i = 0; i < 6; i++) assertEquals(-1, stamps.prediction(i));
        assertEquals(0, stamps.next().lot());
    }

    @Test public void theNewSupplierRequiresASecondIndependentChoice() {
        FlowerMill lot = trained().fit(Lens.LENGTH).ship().next();
        assertEquals(1, lot.lot());
        assertEquals(Stage.EQUIP, lot.stage());
        assertFalse(lot.fit(Lens.LENGTH).ship().passed());
        FlowerMill done = lot.fit(Lens.WEIGHT).ship();
        assertTrue(done.complete());
        assertEquals(done, restore(done.encode()));
        assertEquals(start(), restore("broken"));
    }
}
